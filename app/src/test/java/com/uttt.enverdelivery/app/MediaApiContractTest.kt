package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.MediaApi
import com.uttt.enverdelivery.app.data.remote.MediaApi.Resultado
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test

class MediaApiContractTest {
    @Test fun jpeg_y_png_contrato_binario_exacto() {
        for (mime in listOf(FotoPublicacion.MIME_JPEG, FotoPublicacion.MIME_PNG)) {
            Fixture().use { f ->
                val nombre = if (mime == FotoPublicacion.MIME_JPEG) "foto.jpg" else "foto.png"
                val bytes = imagenSintetica(mime)
                f.responder(201, reserva())
                f.responder(200, confirmacion)
                assertEquals(Resultado.Confirmada(UUID.fromString(ID)), f.ejecutar(mime, bytes))
                assertEquals(listOf("POST $PRESIGN", "PUT $SUBIDA"), f.lineas())
                val (post, put) = f.peticiones
                assertEquals("""{"fileName":"$nombre","contentType":"$mime"}""", post.bytes.toString(Charsets.UTF_8))
                assertEquals("application/json; charset=utf-8", post.header("Content-Type"))
                for (p in f.peticiones) assertEquals("Bearer $TOKEN", p.header("Authorization"))
                assertEquals(mime, put.header("Content-Type"))
                assertEquals(bytes.size.toString(), put.header("Content-Length"))
                assertNull(put.header("Content-Encoding"))
                assertNull(put.header("Transfer-Encoding"))
                assertArrayEquals(bytes, put.bytes)
            }
        }
    }

    @Test fun diagnostico_tecnico_distingue_reserva_subida_y_respuesta_invalida_sin_datos_sensibles() {
        Fixture().use { f ->
            f.responder(201, reserva().replace("\"uploadMethod\"", "\"extra\":\"x\",\"uploadMethod\""))
            assertEquals(Resultado.RespuestaInvalida, f.ejecutar())
            val d = requireNotNull(f.api.ultimoDiagnostico)
            assertTrue(d, "etapa=reserva http=201" in d && "campos_distintos_al_contrato" in d && "extra" in d)
            assertFalse(d.contains(TOKEN)); assertFalse(d.contains(ID)); assertFalse(d.contains("http://"))
        }
        Fixture().use { f ->
            f.responder(201, reserva()); f.responder(409, """{"code":"media_not_usable"}""")
            assertTrue(f.ejecutar() is Resultado.Fallo)
            val d = requireNotNull(f.api.ultimoDiagnostico)
            assertTrue(d, "etapa=subida http=409" in d && "media_not_usable" in d && "mime=image/jpeg" in d && "bytes=" in d)
        }
        Fixture().use { f ->
            f.responder(201, reserva()); f.responder(200, confirmacion)
            assertTrue(f.ejecutar() is Resultado.Confirmada)
            assertTrue(requireNotNull(f.api.ultimoDiagnostico).contains("motivo=ok"))
        }
        Fixture().use { f ->
            f.responder(503, """{"code":"temporarily_unavailable"}""")
            assertTrue(f.ejecutar() is Resultado.Fallo)
            assertTrue(requireNotNull(f.api.ultimoDiagnostico).contains("etapa=reserva http=503"))
        }
    }

    @Test fun diagnostico_de_503_en_la_subida_distingue_envelope_de_la_api_y_no_filtra_datos() {
        val diagnosticos = mutableListOf<String>()
        for (cuerpo in listOf("""{"code":"temporarily_unavailable"}""", "<html>Service Unavailable</html>")) {
            Fixture().use { f ->
                f.responder(201, reserva()); f.responder(503, cuerpo)
                val r = f.ejecutar()
                assertTrue(r is Resultado.Fallo)
                diagnosticos += requireNotNull(f.api.ultimoDiagnostico)
                val usuario = com.uttt.enverdelivery.app.data.remote.MensajesFoto.de(r)
                assertFalse(usuario, usuario.contains("503") || usuario.contains("HTTP", true))
            }
        }
        val (propio, ajeno) = diagnosticos
        assertTrue(propio, "op=PUT /api/v1/media/{id}/upload" in propio && "etapa=subida http=503" in propio &&
            "envelope_api=si code=temporarily_unavailable" in propio)
        assertTrue(ajeno, "envelope_api=no code=-" in ajeno)
        for (d in diagnosticos) {
            assertFalse(d.contains("Bearer")); assertFalse(d.contains(TOKEN)); assertFalse(d.contains(ID))
            assertFalse(d.contains("Service Unavailable")); assertFalse(d.contains("?"))
        }
    }

    @Test fun presign_rechaza_status_y_dto_no_contractuales() = Fixture().use { f ->
        val casos = listOf(
            200 to reserva(), 202 to reserva(),
            201 to reserva().replace("300", "299"), 201 to reserva().replace("300", "300.0"),
            201 to reserva().replace("300", "\"300\""), 201 to reserva().replace("PUT", "POST"),
            201 to reserva().replace("null", "\"\""), 201 to reserva().replace("\"imageUrl\":null,", ""),
            201 to reserva().replace(ID, "00000000-0000-0000-0000-000000000000"),
            201 to reserva().replace(ID, "1-0-0-0-1"),
            201 to reserva().dropLast(1), 201 to reserva().plus("{}"),
            201 to reserva().replace("\"expiresIn\":300", "\"expiresIn\":300,\"expiresIn\":300"),
            201 to """{"nested":${reserva()}}"""
        )
        for ((status, body) in casos) {
            f.responder(status, body)
            assertEquals("status=$status dto=$body", Resultado.RespuestaInvalida, f.ejecutar())
        }
        assertEquals(List(casos.size) { "POST $PRESIGN" }, f.lineas())
    }

    @Test fun nunca_envia_put_a_ruta_desviada_u_otro_origen_incluso_otro_puerto() = Fixture().use { f ->
        Fixture().use { otro ->
            val rutas = listOf(
                "${otro.origen}$SUBIDA", "${f.origen}$SUBIDA", "//127.0.0.1:${otro.puerto}$SUBIDA",
                "http://usuario@127.0.0.1:${otro.puerto}$SUBIDA", "$SUBIDA?", "$SUBIDA#x",
                SUBIDA.replace("/media/", "/media/./"), SUBIDA.replace("/media/", "/media/x/../"),
                SUBIDA.replace("/upload", "/%75pload"), SUBIDA.replace("/upload", "\\upload"),
                "/api/v1$SUBIDA", SUBIDA.replace(ID, OTRO_ID)
            )
            for (ruta in rutas) {
                f.responder(201, reserva(ruta.replace("\\", "\\\\")))
                assertEquals(Resultado.RespuestaInvalida, f.ejecutar())
            }
            assertEquals(List(rutas.size) { "POST $PRESIGN" }, f.lineas())
            assertTrue(otro.peticiones.isEmpty())
        }
    }

    @Test fun redirects_en_reserva_y_put_no_se_siguen() = Fixture().use { f ->
        Fixture().use { otro ->
            for (destino in listOf("$PRESIGN/desvio", "${otro.origen}$SUBIDA")) {
                f.responder(307, "", destino)
                assertEquals(307, (f.ejecutar() as Resultado.Fallo).problema.httpStatus)
                f.responder(201, reserva())
                f.responder(308, "", destino)
                assertEquals(308, (f.ejecutar() as Resultado.Fallo).problema.httpStatus)
            }
            assertEquals(List(2) { listOf("POST $PRESIGN", "POST $PRESIGN", "PUT $SUBIDA") }.flatten(), f.lineas())
            assertTrue(otro.peticiones.isEmpty())
        }
    }

    @Test fun put_solo_confirma_un_200_completo_del_mismo_uuid() = Fixture().use { f ->
        val casos = listOf(201 to confirmacion, 200 to "", 200 to "{}", 200 to confirmacion.replace(ID, OTRO_ID),
            200 to confirmacion.dropLast(1), 200 to """{"mediaId":"$ID","mediaId":"$OTRO_ID"}""")
        for ((status, body) in casos) {
            f.responder(201, reserva())
            f.responder(status, body)
            assertEquals(Resultado.RespuestaInvalida, f.ejecutar())
        }
        f.responder(201, reserva())
        f.responder(200, confirmacion, faltantes = 5)
        assertEquals(TipoProblema.RED, (f.ejecutar() as Resultado.Fallo).problema.tipo)
        assertEquals(List(casos.size + 1) { listOf("POST $PRESIGN", "PUT $SUBIDA") }.flatten(), f.lineas())
    }

    @Test fun errores_de_subida_no_adjuntan_ni_reintentan_ni_buscan_por_get() = Fixture().use { f ->
        val casos = mapOf(403 to TipoProblema.DENEGADO, 404 to TipoProblema.NO_ENCONTRADO,
            409 to TipoProblema.CONFLICTO, 413 to TipoProblema.VALIDACION, 415 to TipoProblema.VALIDACION)
        for ((status, tipo) in casos) {
            f.responder(201, reserva())
            f.responder(status, if (status == 409) """{"code":"media_not_usable"}""" else "{}")
            val problema = (f.ejecutar() as Resultado.Fallo).problema
            assertEquals(status, problema.httpStatus)
            assertEquals(tipo, problema.tipo)
            assertEquals(ConflictoHttp.MEDIA.takeIf { status == 409 }, problema.conflicto)
            assertTrue(f.sesiones.haySesion())
        }
        assertEquals(List(casos.size) { listOf("POST $PRESIGN", "PUT $SUBIDA") }.flatten(), f.lineas())
    }

    @Test fun reserva_vencida_bloquea_put_y_respuesta_fuera_del_plazo_no_confirma() = Fixture().use { f ->
        f.responder(201, reserva()) { f.reloj.set(300_000_000_000) }
        assertEquals(Resultado.ReservaVencida, f.ejecutar())
        f.responder(201, reserva()) { f.reloj.set(599_999_999_999) }
        f.responder(200, confirmacion) { f.reloj.set(600_000_000_000) }
        assertEquals(Resultado.ReservaVencida, f.ejecutar())
        assertEquals(listOf("POST $PRESIGN", "POST $PRESIGN", "PUT $SUBIDA"), f.lineas())
    }

    @Test fun contexto_cerrado_o_sin_vigencia_no_despacha_y_relogin_cancela_put() = Fixture().use { f ->
        val original = requireNotNull(f.sesiones.capturarOperacion())
        f.sesiones.cerrarSesionLocal()
        assertEquals(Resultado.SesionNoVigente, f.ejecutar(contexto = original))
        assertTrue(f.peticiones.isEmpty())
        f.sesiones.guardarSesion(TOKEN, 900)
        f.responder(201, reserva()) { f.sesiones.guardarSesion(TOKEN, 900) }
        assertEquals(Resultado.SesionNoVigente, f.ejecutar())
        assertEquals(listOf("POST $PRESIGN"), f.lineas())
    }

    @Test fun respuesta_tardia_nunca_confirma_ni_borra_el_relogin_con_mismo_bearer() = Fixture().use { f ->
        for (status in listOf(200, 401)) {
            f.responder(201, reserva())
            f.responder(status, confirmacion) { f.sesiones.guardarSesion(TOKEN, 900) }
            assertEquals(Resultado.SesionNoVigente, f.ejecutar())
            assertTrue(f.sesiones.haySesion())
        }
        assertEquals(listOf("POST $PRESIGN", "PUT $SUBIDA", "POST $PRESIGN", "PUT $SUBIDA"), f.lineas())
    }

    @Test fun http_401_vigente_cierra_en_cualquiera_de_las_dos_fases() {
        for (enPut in listOf(false, true)) Fixture().use { f ->
            if (enPut) f.responder(201, reserva())
            f.responder(401, "{}")
            assertEquals(Resultado.SesionRechazada, f.ejecutar())
            assertFalse(f.sesiones.haySesion())
            assertEquals(if (enPut) 2 else 1, f.peticiones.size)
        }
    }

    private class Fixture : AutoCloseable {
        val sesiones = SessionManager(Memoria()) { 0 }.apply { guardarSesion(TOKEN, 900) }
        val reloj = AtomicLong(0)
        val peticiones = CopyOnWriteArrayList<Peticion>()
        private val respuestas = LinkedBlockingQueue<Respuesta>()
        private val sinFixture = AtomicInteger()
        private val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).also { server ->
            server.createContext("/") { x ->
                try {
                    peticiones += Peticion("${x.requestMethod} ${x.requestURI}", x.requestHeaders.toMap(), x.requestBody.use { it.readBytes() })
                    val respuesta = respuestas.poll()
                    if (respuesta == null) {
                        sinFixture.incrementAndGet()
                        x.sendResponseHeaders(500, -1)
                    } else {
                        respuesta.antes()
                        val bytes = respuesta.cuerpo.toByteArray()
                        respuesta.location?.let { x.responseHeaders.set("Location", it) }
                        if (respuesta.faltantes > 0) x.responseHeaders.set("Connection", "close")
                        x.sendResponseHeaders(respuesta.status, if (bytes.isEmpty()) -1 else bytes.size.toLong() + respuesta.faltantes)
                        if (bytes.isNotEmpty()) x.responseBody.write(bytes)
                    }
                } finally {
                    x.close()
                }
            }
            server.start()
        }
        val puerto get() = servidor.address.port
        val origen get() = "http://127.0.0.1:$puerto"
        val api = MediaApi(EnverHttp(origen, true, 2_000, reloj::get, {}), sesiones, reloj::get)

        fun responder(status: Int, cuerpo: String, location: String? = null, faltantes: Int = 0, antes: () -> Unit = {}) {
            respuestas += Respuesta(status, cuerpo, location, faltantes, antes)
        }

        fun ejecutar(mime: String = FotoPublicacion.MIME_JPEG, bytes: ByteArray = imagenSintetica(mime),
                     contexto: SessionManager.ContextoOperacion = requireNotNull(sesiones.capturarOperacion())) =
            api.reservarYSubir(contexto, requireNotNull(FotoPublicacion.leer(mime) { bytes.inputStream() }))

        fun lineas() = peticiones.map { it.linea }
        override fun close() {
            servidor.stop(0)
            assertEquals(0, sinFixture.get())
            assertTrue(respuestas.isEmpty())
        }
    }

    private class Peticion(val linea: String, val headers: Map<String, List<String>>, val bytes: ByteArray) {
        fun header(nombre: String) = headers.entries.firstOrNull { it.key.equals(nombre, true) }?.value?.singleOrNull()
    }

    private class Respuesta(val status: Int, val cuerpo: String, val location: String?, val faltantes: Int, val antes: () -> Unit)

    private class Memoria : TokenStorage {
        private var sesion: Session? = null
        override fun save(session: Session) { sesion = session }
        override fun load() = sesion
        override fun clearSession() { sesion = null }
        override fun clear() = clearSession()
        override fun saveIdentity(fullName: String, email: String, id: String) = error("No escribe identidad")
        override fun loadIdentity(): Identidad? = null
        override fun clearIdentity() = Unit
    }

    private companion object {
        const val TOKEN = "fixture-media-bearer"
        const val ID = "8d9043fa-a540-4426-9a25-3d30f69cb708"
        const val OTRO_ID = "8d9043fa-a540-4426-9a25-3d30f69cb709"
        const val PRESIGN = "/api/v1/media/presign"
        const val SUBIDA = "/api/v1/media/$ID/upload"
        const val confirmacion = """{"mediaId":"$ID"}"""
        fun reserva(ruta: String = SUBIDA) =
            """{"mediaId":"$ID","expiresIn":300,"imageUrl":null,"uploadMethod":"PUT","uploadUrl":"$ruta"}"""
    }
}

internal fun imagenSintetica(mime: String): ByteArray = ByteArrayOutputStream().use { out ->
    check(ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), mime.substringAfter('/'), out))
    out.toByteArray()
}
