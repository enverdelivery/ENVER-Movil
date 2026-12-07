package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.pedido.ImportadorFoto
import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto
import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa
import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Resultado
import com.uttt.enverdelivery.app.data.remote.MensajesFoto
import com.uttt.enverdelivery.app.ui.components.navigation.temporalDeCaptura
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * La decodificación real (BitmapFactory) no existe en la JVM: aquí se prueba la orquestación y la
 * clasificación de fallos con un motor falso, y la resolución de rutas con archivos reales. La
 * conversión de píxeles queda para el dispositivo.
 */
class PreparadorFotoTest {
    @get:Rule val tmp = TemporaryFolder()

    private val jpegValido = imagenSintetica(FotoPublicacion.MIME_JPEG)
    private fun archivo(bytes: ByteArray = byteArrayOf(1, 2, 3)) = tmp.newFile().apply { writeBytes(bytes) }

    private class Falso(
        val dim: Pair<Int, Int>? = 4000 to 3000,
        val giro: () -> Float = { 90f },
        val render: (Int, Float) -> ByteArray? = { _, _ -> byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0, 0xff.toByte(), 0xd9.toByte()) },
        val dimExc: Throwable? = null
    ) : PreparadorFoto.Motor {
        var plan: Pair<Int, Float>? = null
        override fun dimensiones(archivo: File): Pair<Int, Int>? { dimExc?.let { throw it }; return dim }
        override fun giroExif(archivo: File) = giro()
        override fun renderizar(archivo: File, muestreo: Int, giro: Float): ByteArray? {
            plan = muestreo to giro; return render(muestreo, giro)
        }
    }

    private fun etapa(r: Resultado) = (r as Resultado.Fallo).etapa

    @Test fun camino_feliz_planifica_muestreo_giro_y_escala_y_produce_un_jpeg_valido() {
        val m = Falso(render = { _, _ -> jpegValido })
        val r = PreparadorFoto.preparar(archivo(), m) as Resultado.Ok
        assertEquals(2 to 90f, m.plan)
        assertNotNull(FotoPublicacion.leer(FotoPublicacion.MIME_JPEG) { r.bytes.inputStream() })
    }

    @Test fun archivo_nulo_inexistente_directorio_o_vacio() {
        assertEquals(Etapa.SIN_ARCHIVO, etapa(PreparadorFoto.preparar(null, Falso())))
        assertEquals(Etapa.SIN_ARCHIVO, etapa(PreparadorFoto.preparar(File(tmp.root, "no-existe.jpg"), Falso())))
        assertEquals(Etapa.SIN_ARCHIVO, etapa(PreparadorFoto.preparar(tmp.root, Falso())))
        assertEquals(Etapa.ARCHIVO_VACIO, etapa(PreparadorFoto.preparar(archivo(ByteArray(0)), Falso())))
    }

    @Test fun imagen_corrupta_o_formato_no_compatible_no_es_imagen() {
        assertEquals(Etapa.NO_ES_IMAGEN, etapa(PreparadorFoto.preparar(archivo(), Falso(dim = null))))
        assertEquals(Etapa.NO_ES_IMAGEN, etapa(PreparadorFoto.preparar(archivo(), Falso(dim = 0 to 0))))
        assertEquals(Etapa.NO_ES_IMAGEN, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> null }))))
        assertEquals(Etapa.NO_ES_IMAGEN, etapa(PreparadorFoto.preparar(archivo(), Falso(dimExc = IllegalStateException("x")))))
    }

    @Test fun imagen_gigante_se_submuestrea_y_un_agotamiento_de_memoria_se_clasifica() {
        val gigante = Falso(dim = 12000 to 9000, render = { _, _ -> jpegValido })
        assertTrue(PreparadorFoto.preparar(archivo(), gigante) is Resultado.Ok)
        assertEquals(4, gigante.plan!!.first) // 12000/4 = 3000 >= 1600; /8 = 1500 < 1600
        assertEquals(Etapa.MEMORIA, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> throw OutOfMemoryError() }))))
        assertEquals(Etapa.MEMORIA, etapa(PreparadorFoto.preparar(archivo(), Falso(dimExc = OutOfMemoryError()))))
    }

    @Test fun fallo_en_normalizacion_o_compresion_o_resultado_enorme() {
        assertEquals(Etapa.NORMALIZACION, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> throw IllegalArgumentException("matrix") }))))
        assertEquals(Etapa.COMPRESION, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> throw IOException("compress") }))))
        assertEquals(Etapa.COMPRESION, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> ByteArray(0) }))))
        assertEquals(Etapa.DEMASIADO_GRANDE, etapa(PreparadorFoto.preparar(archivo(), Falso(render = { _, _ -> ByteArray(FotoPublicacion.MAX_BYTES + 1) }))))
    }

    @Test fun exif_ilegible_no_impide_preparar_y_el_original_no_se_toca() {
        val original = archivo(byteArrayOf(9, 9, 9))
        val r = PreparadorFoto.preparar(original, Falso(giro = { throw IOException("exif") }, render = { _, g -> assertEquals(0f, g); jpegValido }))
        assertTrue(r is Resultado.Ok)
        assertArrayEquals(byteArrayOf(9, 9, 9), original.readBytes())
    }

    @Test fun cada_etapa_tiene_un_mensaje_distinto_del_de_red_o_moderacion() {
        for (e in Etapa.values()) {
            val msg = MensajesFoto.dePreparacion(e)
            assertTrue(e.name, "publica sin foto" in msg || "publicar sin foto" in msg)
            assertNotEquals(MensajesFoto.REINTENTAR, msg); assertNotEquals(MensajesFoto.RECHAZADA, msg)
        }
        assertNotEquals(MensajesFoto.dePreparacion(Etapa.NO_ES_IMAGEN), MensajesFoto.dePreparacion(Etapa.ILEGIBLE))
        assertNotEquals(MensajesFoto.dePreparacion(Etapa.MEMORIA), MensajesFoto.dePreparacion(Etapa.NO_ES_IMAGEN))
    }

    // ---- Importador de galería (URI de contenido → temporal propio)
    private fun destino() = File(tmp.root, "order_photos/pedido_20261206_101010.jpg")

    @Test fun galeria_copia_el_contenido_y_no_toca_el_origen() {
        val r = ImportadorFoto.copiar({ jpegValido.inputStream() }, destino())
        assertArrayEquals(jpegValido, (r as ImportadorFoto.Resultado.Ok).archivo.readBytes())
    }

    @Test fun galeria_con_stream_nulo_sin_permiso_o_error_de_lectura_no_deja_temporal() {
        val d = destino()
        for (abrir in listOf<() -> InputStream?>({ null }, { throw SecurityException("sin acceso") },
            { throw IOException("cerrado") })) {
            val r = ImportadorFoto.copiar(abrir, d) as ImportadorFoto.Resultado.Error
            assertEquals(ImportadorFoto.Fallo.INACCESIBLE, r.fallo)
            assertFalse(d.exists())
        }
        val roto = object : InputStream() { override fun read(): Int = throw IOException("se perdió") }
        assertTrue(ImportadorFoto.copiar({ roto }, d) is ImportadorFoto.Resultado.Error)
        assertFalse(d.exists())
    }

    @Test fun galeria_vacia_o_enorme_se_rechaza_y_limpia() {
        val d = destino()
        assertEquals(ImportadorFoto.Fallo.VACIA, (ImportadorFoto.copiar({ ByteArray(0).inputStream() }, d) as ImportadorFoto.Resultado.Error).fallo)
        assertFalse(d.exists())
        assertEquals(ImportadorFoto.Fallo.DEMASIADO_GRANDE,
            (ImportadorFoto.copiar({ ByteArray(100).inputStream() }, d, maxBytes = 50) as ImportadorFoto.Resultado.Error).fallo)
        assertFalse(d.exists())
    }

    @Test fun galeria_no_puede_escribir_el_temporal() {
        val bloqueo = tmp.newFile("order_photos_es_archivo") // el «directorio» es un archivo
        val r = ImportadorFoto.copiar({ jpegValido.inputStream() }, File(bloqueo, "pedido_20261206_101010.jpg"))
        assertTrue(r is ImportadorFoto.Resultado.Error)
    }

    // ---- Resolución de la captura (causa raíz: cacheDir ≠ su forma canónica en Android)
    @Test fun la_captura_se_acepta_aunque_cacheDir_sea_un_enlace_simbolico_como_en_android() {
        val real = tmp.newFolder("data_real")
        val enlace = File(tmp.root, "user_0")
        enlazar(enlace, real)
        // Android entrega cacheDir con la ruta del enlace (/data/user/0/...) y File.absolutePath la conserva.
        val cache = File(enlace, "cache").also { it.mkdirs() }
        val dir = File(cache, "order_photos").also { it.mkdirs() }
        val foto = File(dir, "pedido_20261206_101010.jpg").apply { writeBytes(jpegValido) }
        assertNotEquals(foto.absolutePath, foto.canonicalPath)
        // Demostración de la causa raíz: la comparación anterior (ruta tal cual vs raíz canónica) era falsa.
        val comparacionAnterior = foto.absoluteFile == File(File(cache.canonicalFile, "order_photos"), foto.name)
        assertFalse("la regla anterior rechazaba la captura legítima", comparacionAnterior)
        val resuelto = temporalDeCaptura(cache, foto.absolutePath)
        assertNotNull("la captura legítima no se debe rechazar", resuelto)
        assertEquals(foto.canonicalFile, resuelto!!.canonicalFile)
    }

    /** Enlace simbólico; en Windows sin privilegio se usa una unión de directorio (mklink /J). */
    private fun enlazar(enlace: File, destino: File) {
        try { Files.createSymbolicLink(enlace.toPath(), destino.toPath()); return } catch (_: Exception) { }
        if (System.getProperty("os.name").orEmpty().startsWith("Windows")) {
            runCatching {
                ProcessBuilder("cmd", "/c", "mklink", "/J", enlace.absolutePath, destino.absolutePath)
                    .redirectErrorStream(true).start().also { it.inputStream.readBytes() }.waitFor()
            }
        }
        assumeTrue("no se pudo crear un enlace de directorio en esta plataforma", enlace.exists() && enlace.canonicalPath != enlace.absolutePath)
    }

    @Test fun la_captura_sigue_rechazando_rutas_ajenas_o_con_traversal_y_enlaces_que_escapan() {
        val cache = tmp.newFolder("cache")
        val dir = File(cache, "order_photos").also { it.mkdirs() }
        val ajena = File(tmp.root, "pedido_20261206_101010.jpg").apply { writeBytes(jpegValido) }
        assertNull(temporalDeCaptura(cache, ajena.absolutePath))
        assertNull(temporalDeCaptura(cache, File(dir, "../../pedido_20261206_101010.jpg").path))
        val enlace = File(dir, "pedido_20261206_111111.jpg")
        try { Files.createSymbolicLink(enlace.toPath(), ajena.toPath()) } catch (_: Exception) { return }
        assertNull(temporalDeCaptura(cache, enlace.absolutePath))
        assertNull(temporalDeCaptura(cache, null))
    }
}
