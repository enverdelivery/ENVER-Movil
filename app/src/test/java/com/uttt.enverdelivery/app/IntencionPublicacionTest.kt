package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion.Companion.MAX_BYTES
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion.Companion.MIME_JPEG
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion.Companion.MIME_PNG
import com.uttt.enverdelivery.app.data.pedido.IntencionPublicacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.ResultadoPedido
import com.uttt.enverdelivery.app.ui.components.navigation.AccionPublicacion
import com.uttt.enverdelivery.app.ui.components.navigation.accionesPublicacion
import com.uttt.enverdelivery.app.ui.components.navigation.aPedido
import com.uttt.enverdelivery.app.ui.components.navigation.temporalDeCaptura
import com.uttt.enverdelivery.app.ui.screens.createorder.CreateOrderUiState
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.math.BigInteger
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IntencionPublicacionTest {
    @get:Rule val temporal = TemporaryFolder()

    @Test fun la_foto_es_opcional_y_un_fallo_permite_reintentar_o_continuar_sin_ella() {
        fun acciones(foto: Boolean, invalida: Boolean = false, r: ResultadoPedido? = null) =
            accionesPublicacion(foto, invalida, false, false, r, false)
        assertEquals(setOf(AccionPublicacion.SIN_FOTO), acciones(false))
        assertEquals(setOf(AccionPublicacion.CON_FOTO), acciones(true))
        val ambas = setOf(AccionPublicacion.CON_FOTO, AccionPublicacion.SIN_FOTO)
        assertEquals(ambas, acciones(true, invalida = true))
        assertEquals(ambas, acciones(true, r = ResultadoPedido.Rechazado("Revisa el adjunto")))
        assertEquals(setOf(AccionPublicacion.SIN_FOTO), acciones(false, r = ResultadoPedido.Rechazado("texto")))
    }

    @Test fun wizard_solo_habilita_la_recuperacion_que_autoriza_el_resultado() {
        val sinId = ResultadoPedido.Incierto(true, false, BigInteger.ZERO)
        val conId = ResultadoPedido.Incierto(false, true, BigInteger.ZERO)
        fun acciones(r: ResultadoPedido?, espera: Boolean = false, ocupado: Boolean = false, perdida: Boolean = false) =
            accionesPublicacion(true, false, ocupado, perdida, r, espera)
        assertEquals(setOf(AccionPublicacion.REENVIAR), acciones(sinId))
        assertEquals(setOf(AccionPublicacion.CONCILIAR), acciones(conId))
        assertTrue(acciones(sinId, espera = true).isEmpty())
        assertTrue(acciones(conId, espera = true).isEmpty())
        assertTrue(acciones(null, ocupado = true).isEmpty())
        assertTrue(acciones(sinId, ocupado = true).isEmpty())
        assertTrue(acciones(null, perdida = true).isEmpty())
        assertTrue(acciones(ResultadoPedido.Incierto(false, false, BigInteger.ZERO)).isEmpty())
        assertTrue(acciones(ResultadoPedido.Conflicto).isEmpty())
    }

    @Test fun wizard_congela_el_borrador_sin_incluir_ruta_de_foto_o_campos_solo_visuales() {
        val estado = CreateOrderUiState().apply {
            selectedCategory = "Papelería"
            orderTitle = "Lápiz"
            specialInstructions = "Grafito"
            tarifa = "25.00"
            locationDetail = "Biblioteca"
            selectedAddressLabel = "Campus"
            selectedLat = 18.5
            selectedLng = -98.0
            locationSearch = "Búsqueda"
            selectedHabitualPlace = "Otro lugar"
            deliveryTime = "Hoy más tarde"
            horaHoyMasTarde = "19:00"
            photoPath = "/cache/order_photos/pedido_20261205_010203.jpg"
        }
        val borrador = estado.aPedido("", null)
        estado.orderTitle = "Otro"
        estado.photoPath = null
        val cuerpo = IntencionPublicacion.congelar(borrador, null).cuerpo
        assertEquals("""{"selectedCategory":"Papelería","orderTitle":"Lápiz","specialInstructions":"Grafito","tarifa":"25.00","locationDetail":"Biblioteca","selectedAddressLabel":"Campus","deliveryTime":"Hoy más tarde","selectedLat":18.5,"selectedLng":-98.0}""", cuerpo)
    }

    @Test fun wizard_solo_abre_o_limpia_el_temporal_nominal_en_cache_propia() {
        val raiz = temporal.root.canonicalFile
        val directorio = temporal.newFolder("order_photos")
        val nombre = "pedido_20261205_010203.jpg"
        val foto = directorio.resolve(nombre).apply { writeBytes(imagenSintetica(MIME_JPEG)) }
        val ajena = temporal.newFile(nombre)
        val otra = directorio.resolve("README.jpg").apply { createNewFile() }
        assertEquals(foto.canonicalFile, temporalDeCaptura(raiz, foto.canonicalPath))
        assertNull(temporalDeCaptura(raiz, ajena.absolutePath))
        assertNull(temporalDeCaptura(raiz, otra.absolutePath))
        assertNull(temporalDeCaptura(raiz, directorio.resolve("../$nombre").absolutePath))
        assertNull(temporalDeCaptura(raiz, directorio.resolve("pedido_20261205_040506.jpg").absolutePath))
    }

    @Test fun intencion_inmutable_hash_de_bytes_utf8_y_clave_separada_del_payload() {
        val borrador = PedidoSolicitante("", "", "Papelería", "Lápiz", tarifa = "25.00",
            ubicacionEntrega = " Biblioteca ", tiempoEntrega = "Ahora", latitud = 0.0, longitud = 0.0)
        val i = IntencionPublicacion.congelar(borrador, null)
        val duplicado = IntencionPublicacion.congelar(borrador.copy(ubicacionEntrega = "Biblioteca"), null)
        val distinto = IntencionPublicacion.congelar(borrador.copy(titulo = "Cuaderno"), null)
        val literal = """{"selectedCategory":"Papelería","orderTitle":"Lápiz","specialInstructions":"","tarifa":"25.00","locationDetail":"Biblioteca","deliveryTime":"Ahora"}"""
        val bytes = literal.toByteArray(Charsets.UTF_8)
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertArrayEquals(bytes, ByteArrayOutputStream().apply(i::escribirEn).toByteArray())
        assertEquals(bytes.size, i.longitudPayload)
        assertTrue(i.hashPayload == hash && i.hashPayload == duplicado.hashPayload)
        assertTrue(i.hashPayload != distinto.hashPayload && i.clave != duplicado.clave)
        assertFalse(i.toString().contains(i.clave.toString()))
    }

    @Test fun valida_mime_exacto_y_formato_de_la_captura() {
        val jpeg = imagenSintetica(MIME_JPEG)
        val png = imagenSintetica(MIME_PNG)
        for (mime in listOf(null, "image/webp", "image/JPEG", "$MIME_JPEG; charset=utf-8")) {
            assertNull(FotoPublicacion.leer(mime) { error("No debe abrir la foto") })
        }
        assertNull(FotoPublicacion.leer(MIME_JPEG) { png.inputStream() })
        assertNull(FotoPublicacion.leer(MIME_PNG) { jpeg.inputStream() })
        assertNull(FotoPublicacion.leer(MIME_JPEG) { jpeg.copyOf(jpeg.size - 1).inputStream() })
        assertNull(FotoPublicacion.leer(MIME_PNG) { png.copyOf(png.size - 1).inputStream() })
        assertEquals("foto.jpg", FotoPublicacion.leer(MIME_JPEG) { jpeg.inputStream() }?.fileName)
        assertEquals("foto.png", FotoPublicacion.leer(MIME_PNG) { png.inputStream() }?.fileName)
    }

    @Test fun limites_0_y_1_no_son_una_imagen_pero_5_mib_si_puede_serlo() {
        for (n in listOf(0, 1)) {
            val entrada = Medida(ByteArray(n) { 0xff.toByte() })
            assertNull(FotoPublicacion.leer(MIME_JPEG) { entrada })
            assertEquals(n, entrada.leidos)
            assertTrue(entrada.cerrada)
        }
        val entrada = Medida(jpegConLongitud(MAX_BYTES))
        assertEquals(MAX_BYTES, FotoPublicacion.leer(MIME_JPEG) { entrada }?.longitud)
        assertEquals(MAX_BYTES, entrada.leidos)
        assertTrue(entrada.cerrada)
    }

    @Test fun sobredimensionada_no_lee_mas_del_byte_extra_y_cierra() {
        for (n in listOf(MAX_BYTES + 1, MAX_BYTES + 100)) {
            val entrada = Medida(jpegConLongitud(n))
            assertNull(FotoPublicacion.leer(MIME_JPEG) { entrada })
            assertEquals(MAX_BYTES + 1, entrada.leidos)
            assertTrue(entrada.cerrada)
        }
    }

    @Test fun instantanea_no_conserva_fuente_mutable_ni_la_reabre() {
        val bytes = imagenSintetica(MIME_JPEG)
        val original = bytes.copyOf()
        val fuente = Medida(bytes)
        val foto = requireNotNull(FotoPublicacion.leer(MIME_JPEG) { fuente })
        bytes.fill(0)
        assertTrue(fuente.cerrada)
        assertArrayEquals(original, ByteArrayOutputStream().apply { foto.escribirEn(this) }.toByteArray())
    }

    @Test fun ausencia_fallo_y_cancelacion_de_lectura() {
        assertNull(FotoPublicacion.leer(MIME_JPEG) { null })
        assertNull(FotoPublicacion.leer(MIME_JPEG) { throw SecurityException() })
        val fallida = object : Medida(byteArrayOf()) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException()
        }
        assertNull(FotoPublicacion.leer(MIME_JPEG) { fallida })
        assertTrue(fallida.cerrada)
        val cancelada = object : Medida(byteArrayOf()) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = throw CancellationException()
        }
        assertThrows(CancellationException::class.java) { FotoPublicacion.leer(MIME_JPEG) { cancelada } }
        assertTrue(cancelada.cerrada)
    }

    private open class Medida(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var leidos = 0
        var cerrada = false
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also {
            if (it > 0) leidos += it
        }
        override fun close() { cerrada = true }
    }

    // Añade segmentos COM JPEG legítimos entre SOI y el resto del archivo.
    private fun jpegConLongitud(n: Int): ByteArray {
        val jpeg = imagenSintetica(MIME_JPEG)
        val salida = ByteArray(n)
        jpeg.copyInto(salida, endIndex = 2)
        var i = 2
        var relleno = n - jpeg.size
        while (relleno > 0) {
            val tramo = if (relleno > 60_000) 59_996 else relleno
            check(tramo >= 4)
            salida[i] = 0xff.toByte()
            salida[i + 1] = 0xfe.toByte()
            salida[i + 2] = ((tramo - 2) shr 8).toByte()
            salida[i + 3] = (tramo - 2).toByte()
            i += tramo
            relleno -= tramo
        }
        jpeg.copyInto(salida, destinationOffset = i, startIndex = 2)
        return salida
    }
}
