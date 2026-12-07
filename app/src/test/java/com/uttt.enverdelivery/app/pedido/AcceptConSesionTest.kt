package com.uttt.enverdelivery.app.pedido

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAccept
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AcceptConSesionTest {
    @Test fun get_true_y_post_200_con_el_mismo_bearer_y_cero_bytes() = conFixture {
        responder(200, TRUE)
        responder(200, detalle())
        assertEquals(EtapaPedido.ACEPTADO, (operar() as ResultadoAccept.Confirmado).pedido.etapa)
        assertWire("GET $STATUS", "POST $ACCEPT")
    }

    @Test fun false_error_o_true_no_contractual_no_reutilizan_true_previo() = conFixture {
        responder(200, TRUE)
        assertEquals(true, (operar(null) as ResultadoAccept.Elegibilidad).habilitada)
        for ((http, json) in listOf(200 to FALSE, 503 to "<html>", 200 to """{"rescuerEnabled":"true"}""",
            201 to TRUE, 200 to "$TRUE basura", 200 to """{"rescuerEnabled":false,"rescuerEnabled":true}""")) {
            responder(http, json)
            val r = operar() as ResultadoAccept.Elegibilidad
            assertEquals(if (json == FALSE) false else null, r.habilitada)
        }
        assertWire(*Array(7) { "GET $STATUS" })
    }

    @Test fun verificacion_independiente_es_get_aunque_confirme_true() = conFixture {
        responder(200, TRUE)
        assertEquals(true, (operar(null) as ResultadoAccept.Elegibilidad).habilitada)
        assertWire("GET $STATUS")
    }

    @Test fun cambio_de_pedido_actor_o_etapa_durante_get_aborta_post() = conFixture {
        data class Vista(val pedido: String, val actor: String, val etapa: EtapaPedido)
        val original = Vista(ID, PERFIL, EtapaPedido.PUBLICADO)
        for (nueva in listOf(original.copy(pedido = OTRO), original.copy(actor = OTRO),
            original.copy(etapa = EtapaPedido.ACEPTADO))) {
            val vista = AtomicReference(original)
            responder(200, TRUE) { vista.set(nueva) }
            assertEquals(ResultadoAccept.Descartado, operar { vista.get() == original })
        }
        assertWire(*Array(3) { "GET $STATUS" })
    }

    @Test fun cambio_de_cuenta_o_relogin_con_el_mismo_token_aborta_post() {
        for (nuevo in listOf(TOKEN, "otro-fixture")) conFixture {
            responder(200, TRUE) { sesiones.guardarSesion(nuevo, 600) }
            assertEquals(ResultadoAccept.Descartado, operar())
            assertEquals(nuevo, sesiones.tokenActual())
            assertWire("GET $STATUS")
        }
    }

    @Test fun restaurar_sesion_requiere_perfil_autenticado_y_veta_titular_conocido() = conFixture {
        sesiones.guardarSesion(TOKEN, 600)
        responder(200, """{"id":"$PERFIL"}""")
        assertTrue(operar(pedido.copy(idUsuario = PERFIL)) is ResultadoAccept.NoConfirmado)
        assertWire("GET /api/v1/users/me")
    }

    @Test fun firma_heredada_y_pedido_no_publicado_no_despachan() = conFixture {
        assertTrue(repo.aceptar(ID, PERFIL) is ResultadoRecepcion.Error)
        assertEquals(ResultadoAccept.Descartado, operar(pedido.copy(etapa = EtapaPedido.CANCELADO)))
        assertWire()
    }

    @Test fun post_403_no_cierra_sesion_no_relee_y_no_filtra_detail() = conFixture {
        responder(200, TRUE)
        responder(403, """{"code":"forbidden","detail":"detalle privado sintético"}""")
        val r = operar() as ResultadoAccept.NoConfirmado
        assertEquals("Tu cuenta no está habilitada para esta acción.", r.mensaje)
        assertEquals(TOKEN, sesiones.tokenActual())
        assertWire("GET $STATUS", "POST $ACCEPT")
    }

    @Test fun post_401_tardio_no_cierra_sesion_nueva() = conFixture {
        responder(200, TRUE)
        responder(401, "") { sesiones.guardarSesion("nuevo-fixture", 600) }
        assertEquals(ResultadoAccept.Descartado, operar())
        assertEquals("nuevo-fixture", sesiones.tokenActual())
        assertWire("GET $STATUS", "POST $ACCEPT")
    }

    @Test fun get_401_vigente_limpia_sesion_y_no_despacha_post() = conFixture {
        responder(401, "")
        assertEquals(ResultadoAccept.SesionRechazada, operar())
        assertNull(sesiones.tokenActual())
        assertWire("GET $STATUS")
    }

    @Test fun conflicto_relee_una_vez_mismo_id_sin_confirmar_aunque_figure_aceptado() = conFixture {
        responder(200, TRUE)
        responder(409, """{"code":"order_state_conflict","detail":"privado"}""")
        responder(200, detalle())
        val r = operar() as ResultadoAccept.NoConfirmado
        assertEquals(EtapaPedido.ACEPTADO, r.lectura?.etapa)
        assertFalse(r.mensaje.contains("privado"))
        assertWire("GET $STATUS", "POST $ACCEPT", "GET $DETALLE")
    }

    @Test fun conflicto_desconocido_y_relectura_fallida_no_inventan_exito_ni_reintentan() = conFixture {
        responder(200, TRUE)
        responder(409, """{"code":"desconocido","status":200,"detail":"privado"}""")
        responder(404, "")
        val r = operar() as ResultadoAccept.NoConfirmado
        assertNull(r.lectura)
        assertEquals("No pudimos completar la acción. Verifica el estado actual.", r.mensaje)
        assertTrue(r.bloquearEscritura)
        assertTrue((operar() as ResultadoAccept.NoConfirmado).bloquearEscritura)
        assertWire("GET $STATUS", "POST $ACCEPT", "GET $DETALLE")
    }

    @Test fun salir_con_post_en_vuelo_deja_solo_relectura_al_reabrir() = conFixture {
        val visible = AtomicBoolean(true)
        responder(200, TRUE)
        responder(409, "") { visible.set(false) }
        assertEquals(ResultadoAccept.Descartado, operar { visible.get() })
        assertWire("GET $STATUS", "POST $ACCEPT")

        responder(200, detalle(estado = "Publicado"))
        assertTrue(operar() is ResultadoAccept.NoConfirmado)
        assertWire("GET $STATUS", "POST $ACCEPT", "GET $DETALLE")
    }

    @Test fun post_cuerpo_id_estado_o_http_invalidos_releen_sin_confirmar() = conFixture {
        for ((http, body) in listOf(200 to "{", 200 to "${detalle()} x", 200 to detalle(OTRO),
            200 to detalle(estado = "Publicado"), 200 to """{"id":"$ID","status":"Aceptado"}""",
            201 to detalle(), 503 to "")) {
            responder(200, TRUE)
            responder(http, body)
            responder(200, detalle(estado = "Publicado"))
            assertTrue(operar() is ResultadoAccept.NoConfirmado)
        }
        assertWire(*List(7) { listOf("GET $STATUS", "POST $ACCEPT", "GET $DETALLE") }.flatten().toTypedArray())
    }

    @Test fun perder_la_competencia_da_mensaje_claro_y_no_permite_reintentar_la_aceptacion() = conFixture {
        responder(200, TRUE)
        responder(409, """{"code":"order_state_conflict","detail":"privado"}""")
        responder(404, "")
        val r = operar() as ResultadoAccept.NoConfirmado
        assertEquals(com.uttt.enverdelivery.app.data.remote.MENSAJE_PEDIDO_NO_DISPONIBLE, r.mensaje)
        assertTrue(r.mensaje.contains("otro repartidor"))
        assertTrue(r.bloquearEscritura)
        // Segundo toque: no hay otro POST.
        assertTrue((operar() as ResultadoAccept.NoConfirmado).bloquearEscritura)
        assertWire("GET $STATUS", "POST $ACCEPT", "GET $DETALLE")
    }

    @Test fun conflicto_con_pedido_cancelado_lo_dice_y_no_lo_muestra_como_disponible() = conFixture {
        responder(200, TRUE)
        responder(409, """{"code":"order_state_conflict"}""")
        responder(200, detalle(estado = "Cancelado"))
        val r = operar() as ResultadoAccept.NoConfirmado
        assertEquals("Este pedido fue cancelado por el solicitante y ya no está disponible.", r.mensaje)
        assertEquals(EtapaPedido.CANCELADO, r.lectura?.etapa)
    }

    private fun conFixture(prueba: suspend Fixture.() -> Unit) {
        Fixture().use { runBlocking { it.prueba() } }
    }

    private class Fixture : AutoCloseable {
        val pedido = PedidoSolicitante(ID, "", "Papelería", "Cuaderno", tarifa = "25.00", esDemo = false)
        val sesiones = SessionManager(Memoria())
        val requests = CopyOnWriteArrayList<Request>()
        val respuestas = LinkedBlockingQueue<Respuesta>()
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val repo: ApiPedidoSolicitanteRepository

        init {
            sesiones.guardarSesion(TOKEN, 600)
            checkNotNull(sesiones.vincularPerfilAutenticado(checkNotNull(sesiones.capturarOperacion()), PERFIL))
            server.createContext("/") { exchange ->
                try {
                    requests.add(Request("${exchange.requestMethod} ${exchange.requestURI}",
                        exchange.requestHeaders.getFirst("Authorization"), exchange.requestBody.readBytes().size,
                        exchange.requestHeaders.getFirst("Idempotency-Key")))
                    val r = respuestas.poll()
                    r?.antes?.invoke()
                    val bytes = r?.body.orEmpty().toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.set("Retry-After", "0")
                    exchange.sendResponseHeaders(r?.http ?: 500, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } finally {
                    exchange.close()
                }
            }
            server.start()
            val http = EnverHttp("http://127.0.0.1:${server.address.port}", allowInsecureHttpForTests = true)
            repo = ApiPedidoSolicitanteRepository(deliveryApi = DeliveryApi(http), sesiones = sesiones, usuarios = UsersApi(http))
        }

        suspend fun operar(p: PedidoSolicitante? = pedido, vigente: () -> Boolean = { true }) =
            repo.verificarParaAccept(checkNotNull(sesiones.capturarOperacion()), p, vigente)

        fun responder(http: Int, body: String, antes: () -> Unit = {}) {
            respuestas.add(Respuesta(http, body, antes))
        }

        fun assertWire(vararg esperadas: String) {
            assertEquals(esperadas.toList(), requests.map { it.linea })
            requests.forEach {
                assertEquals("Bearer $TOKEN", it.bearer)
                assertEquals(0, it.bytes)
                assertNull(it.idempotencia)
            }
            assertTrue(respuestas.isEmpty())
        }

        override fun close() = server.stop(0)
    }

    private data class Request(val linea: String, val bearer: String?, val bytes: Int, val idempotencia: String?)
    private class Respuesta(val http: Int, val body: String, val antes: () -> Unit)
    private class Memoria : TokenStorage {
        private var sesion: Session? = null
        override fun save(session: Session) { sesion = session }
        override fun load() = sesion
        override fun clearSession() { sesion = null }
        override fun clear() = clearSession()
        override fun saveIdentity(fullName: String, email: String, id: String) = Unit
        override fun loadIdentity(): Identidad? = null
        override fun clearIdentity() = Unit
    }

    private companion object {
        const val TOKEN = "fixture-bearer"
        const val ID = "00000000-0000-0000-0000-000000000001"
        const val PERFIL = "00000000-0000-0000-0000-000000000002"
        const val OTRO = "00000000-0000-0000-0000-000000000003"
        const val STATUS = "/api/v1/users/me/rescuer-status"
        const val DETALLE = "/api/v1/orders/$ID"
        const val ACCEPT = "$DETALLE/accept"
        const val TRUE = """{"rescuerEnabled":true}"""
        const val FALSE = """{"rescuerEnabled":false}"""
        fun detalle(id: String = ID, estado: String = "Aceptado") =
            """{"id":"$id","status":"$estado","category":"Papelería","title":"Cuaderno","cost":"25.00","deliveryTime":"Ahora","location":{"detail":null}}"""
    }
}
