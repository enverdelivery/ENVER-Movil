package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue

// FT-12 T3.1/T4.1/T4.2 · Contrato de DeliveryApi (guía §22–§24, §27):
// assigned-to-me, transiciones sin body, Bearer, errores honestos,
// rating score int 1–5 con comment ≤500.
class DeliveryApiContractTest {

    private class Llamada(
        val metodo: String,
        val op: String,
        val path: String,
        val jsonBody: String?,
        val accessToken: String?
    )

    private class TransporteFalso(
        private val respuesta: EnverHttp.Respuesta
    ) : TransporteHttp {
        val llamadas = mutableListOf<Llamada>()

        private fun registrar(
            metodo: String,
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?
        ): EnverHttp.Respuesta {
            llamadas.add(Llamada(metodo, op, path, jsonBody, accessToken))
            return respuesta
        }

        override fun get(op: String, path: String, accessToken: String?) =
            registrar("GET", op, path, null, accessToken)

        override fun post(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String>
        ) = registrar("POST", op, path, jsonBody, accessToken)

        override fun put(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String>
        ) = registrar("PUT", op, path, jsonBody, accessToken)

        override fun patch(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?
        ) = registrar("PATCH", op, path, jsonBody, accessToken)

        override fun delete(
            op: String,
            path: String,
            accessToken: String?
        ) = registrar("DELETE", op, path, null, accessToken)
    }

    private fun ok(code: Int, body: String?) =
        EnverHttp.Respuesta(AuthApi.Resultado.Ok(code, body))

    private fun http(code: Int, body: String?, retryAfter: Int? = null) =
        EnverHttp.Respuesta(AuthApi.Resultado.Http(code, body), retryAfter)

    private fun red(tipo: AuthApi.TipoRed) =
        EnverHttp.Respuesta(AuthApi.Resultado.Red(tipo))

    private fun api(respuesta: EnverHttp.Respuesta): Pair<DeliveryApi, TransporteFalso> {
        val transporte = TransporteFalso(respuesta)
        return DeliveryApi(transporte) to transporte
    }

    @Test
    fun recompensa_wire_loopback_con_bearer_json_y_clave_identicos() {
        val id = "00000000-0000-0000-0000-000000000001"
        val clave = "00000000-0000-0000-0000-000000000002"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val solicitudes = LinkedBlockingQueue<List<String?>>()
        server.createContext("/") { exchange ->
            try {
                solicitudes.add(listOf(
                    exchange.requestMethod, exchange.requestURI.toString(),
                    exchange.requestHeaders.getFirst("Authorization"),
                    exchange.requestHeaders.getFirst("Content-Type"),
                    exchange.requestHeaders.getFirst("Idempotency-Key"),
                    exchange.requestBody.readBytes().toString(Charsets.UTF_8)
                ))
                val body = """{"id":"$id","status":"Publicado","cost":"42.35"}""".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } finally {
                exchange.close()
            }
        }
        server.start()
        try {
            val api = DeliveryApi(EnverHttp("http://127.0.0.1:${server.address.port}", allowInsecureHttpForTests = true))
            for (inc in listOf("5", "5.00")) {
                val r = api.aumentarRecompensa("fixture-reward", id, inc, clave)
                assertTrue(r is DeliveryApi.ResultadoEntrega.Ok)
                assertEquals("42.35", (r as DeliveryApi.ResultadoEntrega.Ok).detalle.cost)
            }
            assertEquals(2, solicitudes.size)
            val primera = solicitudes.remove()
            val segunda = solicitudes.remove()
            assertEquals(listOf("POST", "/api/v1/orders/$id/increase-reward", "Bearer fixture-reward"), primera.take(3))
            assertTrue(primera[3].orEmpty().startsWith("application/json"))
            assertTrue(primera[4] == clave && segunda[4] == clave)
            assertEquals("""{"incremento":"5.00"}""", primera[5])
            assertEquals(primera[5], segunda[5])
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun recompensa_rechaza_exito_fuera_de_contrato_o_total_no_confirmado() {
        val id = "00000000-0000-0000-0000-000000000001"
        val otro = "00000000-0000-0000-0000-000000000002"
        val detalle = """{"id":"$id","status":"Publicado","cost":"42.35"}"""
        val casos = listOf(
            ok(201, detalle), ok(200, detalle.replace(id, otro)), ok(200, "$detalle basura"),
            ok(200, detalle.replace("\"42.35\"", "42.35")), ok(200, detalle.replace("42.35", "0.00")),
            ok(200, detalle.replace("42.35", "100000.00")), ok(200, null)
        )
        for (respuesta in casos) {
            val (api, transporte) = api(respuesta)
            assertTrue(api.aumentarRecompensa("fixture", id, "5", otro) is DeliveryApi.ResultadoEntrega.Error)
            assertEquals(1, transporte.llamadas.size)
        }
    }

    // ================================================================
    // GET /orders/assigned-to-me (§22)
    // ================================================================

    @Test
    fun assigned_to_me_parsea_items_y_cursor() {
        val (api, transporte) = api(
            ok(
                200,
                """
                {"items":[
                  {"id":"a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
                   "category":"Comida","title":"Torta","cost":"30.00",
                   "status":"Aceptado","requesterName":"Ana"}
                ],
                "nextCursor":"c1"}
                """.trimIndent()
            )
        )
        val r = api.assignedToMe("jwt.1", limit = 10, cursor = null)
        assertTrue(r is DeliveryApi.ResultadoPagina.Ok)
        val ok = r as DeliveryApi.ResultadoPagina.Ok
        assertEquals(1, ok.items.size)
        assertEquals("a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11", ok.items[0].id)
        assertEquals("Aceptado", ok.items[0].status)
        assertEquals("c1", ok.nextCursor)

        val llamada = transporte.llamadas.single()
        assertEquals("GET", llamada.metodo)
        assertEquals("/api/v1/orders/assigned-to-me?limit=10", llamada.path)
        assertEquals("jwt.1", llamada.accessToken)
        assertNull(llamada.jsonBody)
    }

    @Test
    fun assigned_to_me_con_cursor_reutiliza_opaco() {
        val (api, transporte) = api(ok(200, """{"items":[],"nextCursor":null}"""))
        api.assignedToMe("t", limit = 5, cursor = "abc+def")
        assertEquals(
            "/api/v1/orders/assigned-to-me?limit=5&cursor=abc+def",
            transporte.llamadas.single().path
        )
    }

    @Test
    fun assigned_to_me_503_es_error_honesto() {
        val (api, _) = api(
            http(503, """{"title":"Service Unavailable","status":503}""")
        )
        val r = api.assignedToMe("t")
        assertTrue(r is DeliveryApi.ResultadoPagina.Error)
        assertEquals(
            TipoProblema.INDISPONIBLE,
            (r as DeliveryApi.ResultadoPagina.Error).problema.tipo
        )
    }

    // ================================================================
    // Transiciones §23: sin body, Bearer, OrderDetail
    // ================================================================

    @Test
    fun accept_envia_post_sin_body_con_bearer() {
        val (api, transporte) = api(
            ok(200, """{"id":"uuid-1","status":"Aceptado"}""")
        )
        val r = api.accept("jwt.aceptar", "uuid-1")
        assertTrue(r is DeliveryApi.ResultadoEntrega.Ok)
        val detalle = (r as DeliveryApi.ResultadoEntrega.Ok).detalle
        assertEquals("uuid-1", detalle.id)
        assertEquals("Aceptado", detalle.status)

        val llamada = transporte.llamadas.single()
        assertEquals("POST", llamada.metodo)
        assertEquals("/api/v1/orders/uuid-1/accept", llamada.path)
        assertEquals("jwt.aceptar", llamada.accessToken)
        assertNull("accept no lleva JSON body (§23)", llamada.jsonBody)
    }

    @Test
    fun start_delivery_arrive_request_y_confirm_usan_sufijos_oficiales() {
        val body = """{"id":"u","status":"En camino"}"""
        val casos = listOf(
            Triple("start-delivery", "iniciarEntrega", "En camino"),
            Triple("arrive", "llegarPedido", "Llegué"),
            Triple("request-completion", "solicitarConfirmacion", "Esperando confirmación"),
            Triple("confirm-completion", "confirmarRecepcion", "Completado")
        )
        for ((sufijo, op, status) in casos) {
            val (api, transporte) = api(ok(200, body.replace("En camino", status)))
            when (sufijo) {
                "start-delivery" -> api.startDelivery("t", "uuid-x")
                "arrive" -> api.arrive("t", "uuid-x")
                "request-completion" -> api.requestCompletion("t", "uuid-x")
                else -> api.confirmCompletion("t", "uuid-x")
            }
            val llamada = transporte.llamadas.single()
            assertEquals(op, llamada.op)
            assertEquals("/api/v1/orders/uuid-x/$sufijo", llamada.path)
            assertNull(llamada.jsonBody)
            assertEquals("t", llamada.accessToken)
        }
    }

    @Test
    fun transicion_id_vacio_es_validacion_sin_red() {
        val (api, transporte) = api(ok(200, "{}"))
        val r = api.accept("t", "  ")
        assertTrue(r is DeliveryApi.ResultadoEntrega.Error)
        assertTrue(transporte.llamadas.isEmpty())
    }

    @Test
    fun transicion_409_conflict_es_error_honesto() {
        val (api, _) = api(
            http(409, """{"code":"order_state_conflict","detail":"El estado actual no permite esta acción."}""")
        )
        val r = api.startDelivery("t", "uuid-1")
        assertTrue(r is DeliveryApi.ResultadoEntrega.Error)
        val problema = (r as DeliveryApi.ResultadoEntrega.Error).problema
        assertEquals(TipoProblema.CONFLICTO, problema.tipo)
    }

    @Test
    fun transicion_red_no_finge_exito() {
        val (api, _) = api(red(AuthApi.TipoRed.TIMEOUT))
        val r = api.arrive("t", "uuid-1")
        assertTrue(r is DeliveryApi.ResultadoEntrega.Red)
        assertEquals(AuthApi.TipoRed.TIMEOUT, (r as DeliveryApi.ResultadoEntrega.Red).tipo)
    }

    // ================================================================
    // Rating §27
    // ================================================================

    @Test
    fun rating_envia_score_int_y_comment_opcional() {
        val (api, transporte) = api(
            ok(201, """{"id":"r1","orderId":"o1","score":5,"comment":"Muy rápido"}""")
        )
        val r = api.calificar("jwt.rate", "uuid-o", score = 5, comment = "Muy rápido")
        assertTrue(r is DeliveryApi.ResultadoCalificacion.Ok)
        val ok = r as DeliveryApi.ResultadoCalificacion.Ok
        assertEquals("r1", ok.id)
        assertEquals(5, ok.score)

        val llamada = transporte.llamadas.single()
        assertEquals("POST", llamada.metodo)
        assertEquals("/api/v1/orders/uuid-o/rating", llamada.path)
        assertEquals("jwt.rate", llamada.accessToken)
        val body = llamada.jsonBody!!
        assertTrue("score debe ser entero sin comillas", body.contains("\"score\":5"))
        assertFalse(body.contains("\"score\":\"5\""))
        assertFalse(body.contains("\"score\":5.0"))
        assertTrue(body.contains("\"comment\":\"Muy rápido\""))
    }

    @Test
    fun rating_score_fuera_de_rango_no_llama_red() {
        val (api, transporte) = api(ok(201, "{}"))
        for (score in listOf(0, 6, -1)) {
            val r = api.calificar("t", "uuid", score)
            assertTrue(r is DeliveryApi.ResultadoCalificacion.Error)
        }
        assertTrue(transporte.llamadas.isEmpty())
    }

    @Test
    fun rating_comentario_largo_se_trunca_a_500() {
        val (api, transporte) = api(ok(201, """{"id":"r","score":4}"""))
        val largo = "x".repeat(600)
        api.calificar("t", "uuid", 4, largo)
        val body = transporte.llamadas.single().jsonBody!!
        assertTrue(body.contains("x".repeat(500)))
        assertFalse(body.contains("x".repeat(501)))
    }

    @Test
    fun rating_200_repeticion_identica_tambien_es_exito() {
        val (api, _) = api(ok(200, """{"id":"r","score":5}"""))
        val r = api.calificar("t", "uuid", 5, null)
        assertTrue(r is DeliveryApi.ResultadoCalificacion.Ok)
    }

    @Test
    fun rating_409_es_conflict_honesto() {
        val (api, _) = api(http(409, """{"code":"rating_conflict"}"""))
        val r = api.calificar("t", "uuid", 3, null)
        assertTrue(r is DeliveryApi.ResultadoCalificacion.Error)
        assertEquals(
            TipoProblema.CONFLICTO,
            (r as DeliveryApi.ResultadoCalificacion.Error).problema.tipo
        )
    }

    @Test
    fun rating_sin_comentario_envia_null() {
        val (api, transporte) = api(ok(201, """{"id":"r","score":3}"""))
        api.calificar("t", "uuid", 3, null)
        val body = transporte.llamadas.single().jsonBody!!
        assertTrue(body.contains("\"comment\":null"))
    }
}
