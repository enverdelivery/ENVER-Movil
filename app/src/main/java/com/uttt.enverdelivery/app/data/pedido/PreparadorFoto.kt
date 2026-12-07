package com.uttt.enverdelivery.app.data.pedido

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Normaliza la captura a un JPEG limpio que cumpla el contrato de Media (1 byte–5 MiB, JPEG/PNG
 * exacto): aplica la orientación EXIF y reduce el lado mayor. Cada fallo se clasifica por etapa
 * ([Fallo.Etapa]) para no agrupar causas distintas bajo un mismo mensaje. El archivo original
 * nunca se modifica ni se borra aquí.
 *
 * Los registros llevan solo datos técnicos (etapa, tipo de excepción, tamaño, dimensiones): nunca
 * rutas, contenido de la imagen ni datos del usuario.
 */
object PreparadorFoto {
    const val LADO_MAX = 1600
    const val CALIDAD = 85
    /** Diagnóstico inyectable (la política de logs solo permite Log en AuthGraph). Sin datos personales. */
    @Volatile var diagnostico: (String) -> Unit = {}

    sealed interface Resultado {
        class Ok(val bytes: ByteArray) : Resultado
        class Fallo(val etapa: Etapa, val excepcion: String? = null, val detalle: String? = null) : Resultado {
            override fun toString() = "Fallo(etapa=$etapa, excepcion=$excepcion, detalle=$detalle)"
        }
    }

    enum class Etapa {
        SIN_ARCHIVO,       // la ruta es nula, no existe, no es archivo o no es la captura esperada
        ARCHIVO_VACIO,
        ILEGIBLE,          // no se pudo abrir/leer (permisos, almacenamiento)
        NO_ES_IMAGEN,      // los bytes no se pueden decodificar (corrupto o formato no compatible)
        MEMORIA,           // OutOfMemoryError al decodificar/transformar
        NORMALIZACION,     // fallo al rotar/escalar
        COMPRESION,        // fallo al escribir el JPEG
        DEMASIADO_GRANDE   // el JPEG final supera el máximo del contrato
    }

    /** Operaciones sobre píxeles. Es una costura para poder probar la orquestación sin Android. */
    interface Motor {
        /** Ancho y alto, o null si el archivo no es una imagen decodificable. */
        fun dimensiones(archivo: File): Pair<Int, Int>?
        /** Giro en grados (0/90/180/270) según EXIF; 0 si no hay o no se puede leer. */
        fun giroExif(archivo: File): Float
        /** Decodifica con [muestreo], aplica [giro], reduce el lado mayor a [LADO_MAX] y devuelve el JPEG; null si no decodifica. */
        fun renderizar(archivo: File, muestreo: Int, giro: Float): ByteArray?
    }

    /** Potencia de 2 más grande que mantiene el lado mayor >= [max]. Función pura. */
    fun muestreo(ancho: Int, alto: Int, max: Int = LADO_MAX): Int {
        if (ancho <= 0 || alto <= 0) return 1
        var m = 1
        while (maxOf(ancho, alto) / (m * 2) >= max) m *= 2
        return m
    }

    /** Lado mayor final (<= [max]) conservando proporción. Función pura. */
    fun escala(ancho: Int, alto: Int, max: Int = LADO_MAX): Float {
        val lado = maxOf(ancho, alto)
        return if (lado <= max) 1f else max.toFloat() / lado
    }

    /** Compatibilidad: null si falla (el motivo queda en el registro). */
    fun aJpeg(archivo: File?): ByteArray? = (preparar(archivo) as? Resultado.Ok)?.bytes

    fun preparar(archivo: File?, motor: Motor = MotorAndroid): Resultado =
        resolver(archivo, motor).also { r ->
            if (r is Resultado.Fallo) {
                runCatching {
                    diagnostico("preparación fallida: etapa=${r.etapa} excepcion=${r.excepcion} " +
                        "bytes=${archivo?.takeIf { it.isFile }?.length()} ${r.detalle.orEmpty()}")
                }
            }
        }

    private fun resolver(archivo: File?, motor: Motor): Resultado {
        if (archivo == null) return Resultado.Fallo(Etapa.SIN_ARCHIVO, detalle = "ruta nula")
        val tamano = try {
            if (!archivo.isFile) return Resultado.Fallo(Etapa.SIN_ARCHIVO, detalle = "no es archivo")
            archivo.length()
        } catch (e: SecurityException) {
            return Resultado.Fallo(Etapa.ILEGIBLE, e.javaClass.simpleName)
        }
        if (tamano == 0L) return Resultado.Fallo(Etapa.ARCHIVO_VACIO)

        val dims = try {
            motor.dimensiones(archivo)
        } catch (e: OutOfMemoryError) {
            return Resultado.Fallo(Etapa.MEMORIA, e.javaClass.simpleName)
        } catch (e: SecurityException) {
            return Resultado.Fallo(Etapa.ILEGIBLE, e.javaClass.simpleName)
        } catch (e: Exception) {
            return Resultado.Fallo(Etapa.NO_ES_IMAGEN, e.javaClass.simpleName)
        }
        val (ancho, alto) = dims ?: return Resultado.Fallo(Etapa.NO_ES_IMAGEN, detalle = "dimensiones no disponibles")
        if (ancho <= 0 || alto <= 0) return Resultado.Fallo(Etapa.NO_ES_IMAGEN, detalle = "dimensiones ${ancho}x$alto")

        val giro = try { motor.giroExif(archivo) } catch (_: Exception) { 0f } // EXIF ilegible: sin giro
        val bytes = try {
            motor.renderizar(archivo, muestreo(ancho, alto), giro)
                ?: return Resultado.Fallo(Etapa.NO_ES_IMAGEN, detalle = "decodificación nula ${ancho}x$alto")
        } catch (e: OutOfMemoryError) {
            return Resultado.Fallo(Etapa.MEMORIA, e.javaClass.simpleName, "${ancho}x$alto")
        } catch (e: IllegalArgumentException) {
            return Resultado.Fallo(Etapa.NORMALIZACION, e.javaClass.simpleName, "${ancho}x$alto")
        } catch (e: java.io.IOException) {
            return Resultado.Fallo(Etapa.COMPRESION, e.javaClass.simpleName)
        } catch (e: Exception) {
            return Resultado.Fallo(Etapa.NORMALIZACION, e.javaClass.simpleName, "${ancho}x$alto")
        }
        if (bytes.isEmpty()) return Resultado.Fallo(Etapa.COMPRESION, detalle = "salida vacía")
        if (bytes.size > FotoPublicacion.MAX_BYTES) {
            return Resultado.Fallo(Etapa.DEMASIADO_GRANDE, detalle = "bytes=${bytes.size}")
        }
        return Resultado.Ok(bytes)
    }

    private object MotorAndroid : Motor {
        override fun dimensiones(archivo: File): Pair<Int, Int>? {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(archivo.absolutePath, limites)
            return if (limites.outWidth > 0 && limites.outHeight > 0) limites.outWidth to limites.outHeight else null
        }

        override fun giroExif(archivo: File): Float =
            when (ExifInterface(archivo.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

        override fun renderizar(archivo: File, muestreo: Int, giro: Float): ByteArray? {
            val opciones = BitmapFactory.Options().apply { inSampleSize = muestreo }
            val bmp = BitmapFactory.decodeFile(archivo.absolutePath, opciones) ?: return null
            // La escala se calcula sobre el bitmap ya submuestreado.
            val k = escala(bmp.width, bmp.height)
            val m = Matrix().apply { if (giro != 0f) postRotate(giro); if (k < 1f) postScale(k, k) }
            val listo = if (giro == 0f && k >= 1f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            return try {
                ByteArrayOutputStream().use { out ->
                    // Un PNG con transparencia se aplana sobre blanco al convertirse a JPEG.
                    val plano = if (listo.hasAlpha()) aplanar(listo) else listo
                    if (!plano.compress(Bitmap.CompressFormat.JPEG, CALIDAD, out)) {
                        throw java.io.IOException("compress devolvió false")
                    }
                    out.toByteArray()
                }
            } finally {
                if (listo !== bmp) bmp.recycle()
            }
        }

        private fun aplanar(origen: Bitmap): Bitmap {
            val destino = Bitmap.createBitmap(origen.width, origen.height, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(destino).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(origen, 0f, 0f, null) }
            return destino
        }
    }
}
