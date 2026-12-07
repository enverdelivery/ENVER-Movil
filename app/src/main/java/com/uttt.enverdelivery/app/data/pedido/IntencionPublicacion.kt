package com.uttt.enverdelivery.app.data.pedido

import com.uttt.enverdelivery.app.data.json.JsonLite
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID

/** Elección explícita. No existe una variante que acepte un ID, ruta o URL. */
internal sealed interface AdjuntoPublicacion {
    data object SinFoto : AdjuntoPublicacion
    class ConFoto(val foto: FotoPublicacion) : AdjuntoPublicacion
}

/** El texto UTF-8 se serializa una vez y no se vuelve a construir en el reenvío. */
internal class IntencionPublicacion private constructor(
    val clave: UUID,
    val cuerpo: String,
    val mediaId: UUID?
) {
    private val bytes = cuerpo.toByteArray(Charsets.UTF_8)
    val longitudPayload: Int get() = bytes.size
    val hashPayload: String by lazy {
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
    fun escribirEn(destino: OutputStream) = destino.write(bytes)

    companion object {
        // Solo OrdersRepository construye esto: el ID procede del PUT que acaba de
        // verificar MediaApi para el propio contexto, no del borrador ni de UI.
        fun congelar(pedido: PedidoSolicitante, mediaId: UUID?): IntencionPublicacion {
            val texto = listOf(
                "selectedCategory" to pedido.categoria,
                "orderTitle" to pedido.titulo,
                "specialInstructions" to pedido.detalles,
                "tarifa" to pedido.tarifa
            ) + listOfNotNull(
                pedido.ubicacionEntrega.trim().takeIf { it.isNotEmpty() }?.let { "locationDetail" to it },
                pedido.direccionCampus?.trim()?.takeIf { it.isNotEmpty() }?.let { "selectedAddressLabel" to it },
                "deliveryTime" to pedido.tiempoEntrega,
                mediaId?.let { "mediaId" to it.toString() }
            )
            val coords = UbicacionPedido.aPayload(pedido.latitud, pedido.longitud)
            val json = JsonLite.body(*texto.toTypedArray())
            val cuerpo = if (coords == null) json else
                json.dropLast(1) + ",\"selectedLat\":${coords.lat},\"selectedLng\":${coords.lng}}"
            return IntencionPublicacion(UUID.randomUUID(), cuerpo, mediaId)
        }

        fun uuid(raw: String?): UUID? = raw?.takeIf(FORMATO_UUID::matches)
            ?.let(UUID::fromString)?.takeUnless { it == UUID(0, 0) }

        private val FORMATO_UUID = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    }
}

/** Copia efímera de la captura local. No conserva URI, nombre original ni stream. */
class FotoPublicacion private constructor(val contentType: String, private val bytes: ByteArray) {
    val fileName: String get() = if (contentType == MIME_JPEG) "foto.jpg" else "foto.png"
    internal val longitud: Int get() = bytes.size
    internal fun escribirEn(destino: OutputStream) = destino.write(bytes)

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
        const val MIME_JPEG = "image/jpeg"
        const val MIME_PNG = "image/png"

        /** El llamador abre únicamente la captura local existente, fuera de Main. */
        fun leer(contentType: String?, abrir: () -> InputStream?): FotoPublicacion? {
            if (contentType != MIME_JPEG && contentType != MIME_PNG) return null
            val bytes = try {
                abrir()?.use { entrada ->
                    val salida = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (salida.size() <= MAX_BYTES) {
                        val n = entrada.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - salida.size()))
                        if (n < 0) break
                        if (n == 0) return null
                        salida.write(buffer, 0, n)
                    }
                    if (salida.size() !in 1..MAX_BYTES) return null
                    salida.toByteArray()
                } ?: return null
            } catch (_: IOException) {
                return null
            } catch (_: SecurityException) {
                return null
            }
            // Validación del contenedor, no decodificación de píxeles en esta capa.
            val formatoValido = when (contentType) {
                MIME_JPEG -> bytes.size >= 6 && bytes.coincide(0, JPEG_INICIO) &&
                    bytes.coincide(bytes.size - JPEG_FIN.size, JPEG_FIN)
                MIME_PNG -> bytes.size >= 45 && bytes.coincide(0, PNG_INICIO) &&
                    bytes.coincide(bytes.size - PNG_FIN.size, PNG_FIN)
                else -> false
            }
            return if (formatoValido) FotoPublicacion(contentType, bytes) else null
        }

        private fun ByteArray.coincide(offset: Int, marca: IntArray): Boolean =
            marca.indices.all { (this[offset + it].toInt() and 0xff) == marca[it] }

        private val JPEG_INICIO = intArrayOf(0xff, 0xd8, 0xff)
        private val JPEG_FIN = intArrayOf(0xff, 0xd9)
        private val PNG_INICIO = intArrayOf(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 13, 0x49, 0x48, 0x44, 0x52)
        private val PNG_FIN = intArrayOf(0, 0, 0, 0, 0x49, 0x45, 0x4e, 0x44, 0xae, 0x42, 0x60, 0x82)
    }
}
