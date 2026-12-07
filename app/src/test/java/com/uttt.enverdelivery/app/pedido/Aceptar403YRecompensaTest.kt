package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.CategoriasReporte
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion
import com.uttt.enverdelivery.app.data.pedido.ResultadoReporte
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// Cierres de bloque 2026-12-04 (corrección de auditoría + contrato nuevo):
// (1) aceptar 403 → mensaje funcional SIN jerga;
// (2) increase-reward y reports EXISTEN en el contrato nuevo → se invocan
//     con ruta/cuerpo/Idempotency-Key correctos (no SinContrato);
// (3) categorías de reporte se traducen a literales exactos de ReportCategory.
class Aceptar403YRecompensaTest {

    private class Llamada(
        val metodo: String,
        val path: String,
        val jsonBody: String?,
        val accessToken: String?,
        val extras: Map<String, String>
    )

    private class TransporteFlexible(
        var respuesta: EnverHttp.Respuesta
    ) : TransporteHttp {
        val llamadas = mutableListOf<Llamada>()
        var mine: (() -> EnverHttp.Respuesta)? = null
        var antesDePost: (() -> Unit)? = null

        private fun registrar(
            metodo: String,
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String> = emptyMap()
        ): EnverHttp.Respuesta {
            llamadas.add(Llamada(metodo, path, jsonBody, accessToken, extras))
            if (metodo == "GET") return mine?.invoke() ?: respuesta
            if (metodo == "POST") antesDePost?.invoke()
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
        ) = registrar("POST", op, path, jsonBody, accessToken, extras)

        override fun put(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String>
        ) = registrar("PUT", op, path, jsonBody, accessToken, extras)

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

    private fun http(code: Int, body: String?) =
        EnverHttp.Respuesta(AuthApi.Resultado.Http(code, body))

    private val id = "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"
    private val bodyOk get() = """{"id":"$id","status":"Publicado","cost":"45.00"}"""
    private fun pagina(estado: String = "Publicado", propio: String = id) =
        ok(200, """{"items":[{"id":"$propio","status":"$estado"}],"nextCursor":null}""")

    private inner class Recompensa(respuesta: EnverHttp.Respuesta) {
        val transporte = TransporteFlexible(respuesta).apply { mine = { pagina() } }
        val sesiones = SessionManager(object : TokenStorage {
            private var sesion: Session? = null
            override fun save(session: Session) { sesion = session }
            override fun load() = sesion
            override fun clearSession() { sesion = null }
            override fun clear() = clearSession()
            override fun saveIdentity(fullName: String, email: String, id: String) = Unit
            override fun loadIdentity(): Identidad? = null
            override fun clearIdentity() = Unit
        }).apply { guardarSesion("jwt-test", 600) }
        val repo = ApiPedidoSolicitanteRepository(
            ordersApi = OrdersApi(transporte), deliveryApi = DeliveryApi(transporte), sesiones = sesiones
        )
        val posts get() = transporte.llamadas.filter { it.metodo == "POST" }
        suspend fun confirmar(inc: String, contexto: SessionManager.ContextoOperacion? = sesiones.capturarOperacion()) =
            repo.aumentarRecompensa(id, inc, contexto)
    }

    private fun repo403(): ApiPedidoSolicitanteRepository =
        ApiPedidoSolicitanteRepository(
            deliveryApi = DeliveryApi(
                TransporteFlexible(
                    http(
                        403,
                        """{"status":403,"code":"forbidden","detail":"No se permite acceder a este recurso"}"""
                    )
                )
            ),
            tokenProvider = { "jwt-test" }
        )

    @Test
    fun aceptar_403_mensaje_funcional_sin_jerga_tecnica() {
        val r = kotlinx.coroutines.runBlocking {
            repo403().aceptar("a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11", "repartidor-1")
        }
        assertTrue(r is ResultadoRecepcion.Error)
        val mensaje = (r as ResultadoRecepcion.Error).mensaje
        assertTrue(
            "debe invitar a revisar elegibilidad/inscripción: $mensaje",
            mensaje.contains("habilitada") || mensaje.contains("elegibilidad")
        )
        assertFalse("sin HTTP en UI: $mensaje", mensaje.contains("HTTP"))
        assertFalse("sin rescuerEnabled en UI: $mensaje", mensaje.contains("rescuerEnabled"))
        assertFalse(
            "sin detail crudo del servidor: $mensaje",
            mensaje.contains("No se permite acceder")
        )
        assertFalse("sin endpoint: $mensaje", mensaje.contains("endpoint"))
        assertFalse("sin backend: $mensaje", mensaje.contains("backend"))
        assertFalse(
            "no debe tratar 403 como sesión: $mensaje",
            mensaje.contains("Inicia sesión de nuevo")
        )
    }

    @Test
    fun aumentarRecompensa_invoca_increase_reward_con_idempotency_key() {
        val f = Recompensa(ok(200, bodyOk))
        val r = runBlocking { f.confirmar("5.00") }
        assertTrue("esperaba Ok, got=$r", r is ResultadoRecompensa.Ok)
        assertEquals("45.00", (r as ResultadoRecompensa.Ok).nuevoTotal)

        assertEquals(listOf("GET", "POST"), f.transporte.llamadas.map { it.metodo })
        val consulta = f.transporte.llamadas.first()
        assertEquals("/api/v1/orders/mine?limit=50", consulta.path)
        assertEquals("jwt-test", consulta.accessToken)
        assertNull(consulta.jsonBody)
        assertTrue(consulta.extras.isEmpty())
        val llamada = f.posts.single()
        assertEquals("POST", llamada.metodo)
        assertEquals(
            "/api/v1/orders/a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11/increase-reward",
            llamada.path
        )
        assertEquals("jwt-test", llamada.accessToken)
        assertEquals("""{"incremento":"5.00"}""", llamada.jsonBody)
        val key = llamada.extras["Idempotency-Key"]
        assertNotNull("Idempotency-Key obligatoria", key)
        val uuid = Regex(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
        )
        assertTrue("Idempotency-Key debe ser UUID", uuid.matches(key!!))
    }

    @Test
    fun aumentarRecompensa_sin_incremento_valido_no_llama_al_servidor() {
        val f = Recompensa(ok(200, "{}"))
        runBlocking {
            for (inc in listOf("abc", "NaN", "1e2", "-1", "0", "1.001", "+5", "５")) {
                assertTrue(f.confirmar(inc) is ResultadoRecompensa.Error)
            }
        }
        assertTrue(f.transporte.llamadas.isEmpty())
    }

    @Test
    fun aumentarRecompensa_reward_limit_exceeded_mensaje_honesto() {
        val body409 =
            """{"status":409,"code":"reward_limit_exceeded","detail":"El total superaría 99999.99"}"""
        val f = Recompensa(http(409, body409))
        val r = runBlocking { f.confirmar("100") }
        assertTrue(r is ResultadoRecompensa.Error)
        val mensaje = (r as ResultadoRecompensa.Error).mensaje
        assertTrue(mensaje.contains("99999.99"))
        assertFalse(mensaje.contains("HTTP"))
        assertFalse(mensaje.contains("reward_limit_exceeded"))
    }

    @Test
    fun reintento_explicito_reutiliza_clave_y_payload_tras_conflicto_red_y_200_invalido() {
        val f = Recompensa(http(409, """{"code":"idempotency_conflict"}"""))
        runBlocking {
            assertTrue(f.confirmar("5") is ResultadoRecompensa.Error)
            assertEquals(1, f.posts.size)
            f.transporte.respuesta = EnverHttp.Respuesta(AuthApi.Resultado.Red(AuthApi.TipoRed.TIMEOUT))
            assertTrue(f.confirmar("5.0") is ResultadoRecompensa.Error)
            f.transporte.respuesta = ok(200, """{"id":"$id","status":"Publicado"}""")
            assertTrue(f.confirmar("5.00") is ResultadoRecompensa.Error)
            f.transporte.respuesta = ok(200, bodyOk)
            assertEquals(ResultadoRecompensa.Ok("45.00"), f.confirmar("05.00"))
            assertEquals(4, f.posts.size)
            assertTrue(f.posts.all { it.jsonBody == """{"incremento":"5.00"}""" })
            val primera = f.posts.first().extras["Idempotency-Key"]
            assertNotNull(primera)
            assertTrue(f.posts.all { it.extras["Idempotency-Key"] == primera })
            assertEquals(ResultadoRecompensa.Ok("45.00"), f.confirmar("5.00"))
            assertFalse(f.posts.last().extras["Idempotency-Key"] == primera)
        }
    }

    @Test
    fun sin_titularidad_o_estado_compatible_no_hay_post() {
        val f = Recompensa(ok(200, bodyOk))
        runBlocking {
            assertTrue(f.confirmar("5", null) is ResultadoRecompensa.Error)
            assertTrue(f.transporte.llamadas.isEmpty())
            f.transporte.mine = { pagina(propio = "otro-id") }
            assertTrue(f.confirmar("5") is ResultadoRecompensa.Error)
            f.transporte.mine = { pagina(estado = "Aceptado") }
            assertTrue(f.confirmar("5") is ResultadoRecompensa.Error)
            f.transporte.mine = { http(503, null) }
            assertTrue(f.confirmar("5") is ResultadoRecompensa.Error)
        }
        assertTrue(f.posts.isEmpty())
    }

    @Test
    fun relogin_durante_mine_no_despacha_con_otra_generacion() {
        val f = Recompensa(ok(200, bodyOk))
        f.transporte.mine = { f.sesiones.guardarSesion("jwt-test", 600); pagina() }
        assertTrue(runBlocking { f.confirmar("5") } is ResultadoRecompensa.Error)
        assertTrue(f.posts.isEmpty())
    }

    @Test
    fun guard_impide_segundo_post_en_curso() {
        val f = Recompensa(ok(200, bodyOk))
        val admitido = CompletableDeferred<Unit>()
        val liberar = CountDownLatch(1)
        f.transporte.antesDePost = {
            admitido.complete(Unit)
            check(liberar.await(5, TimeUnit.SECONDS))
        }
        runBlocking {
            val primero = async { f.confirmar("5") }
            try {
                kotlinx.coroutines.withTimeout(5_000) { admitido.await() }
                assertTrue(f.confirmar("5") is ResultadoRecompensa.Error)
                assertEquals(1, f.posts.size)
            } finally {
                liberar.countDown()
            }
            assertEquals(ResultadoRecompensa.Ok("45.00"), primero.await())
        }
    }

    @Test
    fun reportar_invoca_reports_con_literal_de_categoria() {
        val transporte = TransporteFlexible(ok(201, """{"id":"r1"}"""))
        val repo = ApiPedidoSolicitanteRepository(
            deliveryApi = DeliveryApi(transporte),
            tokenProvider = { "jwt-test" }
        )
        val r = kotlinx.coroutines.runBlocking {
            repo.reportar(
                idPedido = "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
                categoria = "Llegó demasiado tarde (perdí mi clase/examen)",
                detalle = "Llegó 20 minutos tarde.",
                evidenciaUri = "content://evidencia"
            )
        }
        assertTrue("esperaba Ok, got=$r", r is ResultadoReporte.Ok)

        val llamada = transporte.llamadas.single()
        assertEquals("POST", llamada.metodo)
        assertEquals(
            "/api/v1/orders/a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11/reports",
            llamada.path
        )
        // Literal exacto del enum ReportCategory, no el texto largo de la UI.
        assertEquals(
            """{"category":"Llegó demasiado tarde","description":"Llegó 20 minutos tarde."}""",
            llamada.jsonBody
        )
        assertFalse(llamada.jsonBody!!.contains("mediaId"))
        assertFalse(llamada.jsonBody!!.contains("evidencia"))
    }

    @Test
    fun reportar_categoria_desconocida_no_inventa_valor() {
        val transporte = TransporteFlexible(ok(201, "{}"))
        val repo = ApiPedidoSolicitanteRepository(
            deliveryApi = DeliveryApi(transporte),
            tokenProvider = { "jwt-test" }
        )
        val r = kotlinx.coroutines.runBlocking {
            repo.reportar(
                idPedido = "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
                categoria = "Categoría inventada",
                detalle = "x",
                evidenciaUri = null
            )
        }
        assertTrue(r is ResultadoReporte.Error)
        assertTrue(transporte.llamadas.isEmpty())
    }

    @Test
    fun mapa_de_categorias_cubre_todos_los_literales_del_contrato() {
        val esperados = listOf(
            "Llegó demasiado tarde",
            "Producto incorrecto o en mal estado",
            "Producto incompleto",
            "No recibí mi pedido",
            "Problema o conducta inapropiada",
            "Otro motivo"
        )
        assertEquals(esperados.sorted(), CategoriasReporte.LITERALES_CONTRATO.sorted())
        CategoriasReporte.OPCIONES.forEach { opcion ->
            val literal = CategoriasReporte.aLiteralContrato(opcion)
            assertNotNull("falta traducción para: $opcion", literal)
            assertTrue(literal in CategoriasReporte.LITERALES_CONTRATO)
        }
        assertNull(CategoriasReporte.aLiteralContrato("Otra cosa"))
    }
}
