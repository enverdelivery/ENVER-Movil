package com.uttt.enverdelivery.app.pedido

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStoreFactory
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * Dos solicitantes y dos repartidores contra un servidor de prueba que filtra por el Bearer (como
 * hace el Backend con el `sub` del JWT). Comprueba que Android pide siempre con SU credencial y
 * no mezcla resultados ni historiales. El aislamiento real lo garantiza el Backend.
 */
class AislamientoPorUsuarioTest {
    private fun item(id: String, estado: String) =
        """{"id":"$id","category":"c","title":"t-$id","cost":"1.00","is100PercentYours":false,"requesterName":"n","rating":null,"faculty":null,"imageUrl":null,"status":"$estado","deliveryTime":"Ahora","createdAt":"2026-12-04T15:00:00Z","updatedAt":"2026-12-04T15:00:00Z"}"""

    private val porToken = mapOf(
        "mine:tok-s1" to listOf(item("a1", "Publicado"), item("a2", "Cancelado")),
        "mine:tok-s2" to listOf(item("b1", "Completado")),
        "asig:tok-r1" to listOf(item("c1", "Aceptado")),
        "asig:tok-r2" to listOf(item("d1", "Completado"), item("d2", "Cancelado"))
    )

    private fun conServidor(prueba: (EnverHttp) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            try {
                val tok = ex.requestHeaders.getFirst("Authorization").orEmpty().removePrefix("Bearer ")
                val p = ex.requestURI.path
                val clave = when {
                    p.endsWith("/orders/mine") -> "mine:$tok"
                    p.endsWith("/orders/assigned-to-me") -> "asig:$tok"
                    else -> ""
                }
                val items = porToken[clave]
                val body = if (items == null) "" else """{"items":[${items.joinToString(",")}],"nextCursor":null}"""
                val bytes = body.toByteArray()
                ex.sendResponseHeaders(if (items == null) 404 else 200, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
            } finally { ex.close() }
        }
        server.start()
        try { prueba(EnverHttp("http://127.0.0.1:${server.address.port}", allowInsecureHttpForTests = true)) } finally { server.stop(0) }
    }

    private fun repo(http: EnverHttp, token: String) = ApiPedidoSolicitanteRepository(
        ordersApi = OrdersApi(http), deliveryApi = DeliveryApi(http), tokenProvider = { token })

    @Test
    fun dos_solicitantes_ven_historiales_independientes_incluidas_cancelaciones() = conServidor { http ->
        runBlocking {
            val s1 = repo(http, "tok-s1").listarMisPedidos("")!!
            val s2 = repo(http, "tok-s2").listarMisPedidos("")!!
            assertEquals(listOf("a1", "a2"), s1.map { it.id })
            assertEquals(listOf("b1"), s2.map { it.id })
            assertEquals(EtapaPedido.CANCELADO, s1.single { it.id == "a2" }.etapa)
            assertTrue(s1.none { it.id in s2.map { p -> p.id } })
        }
    }

    @Test
    fun dos_repartidores_ven_solo_sus_asignaciones_y_no_las_del_otro() = conServidor { http ->
        runBlocking {
            val r1 = repo(http, "tok-r1").listarAsignados("")!!
            val r2 = repo(http, "tok-r2").listarAsignados("")!!
            assertEquals(listOf("c1"), r1.map { it.id })
            assertEquals(listOf("d1", "d2"), r2.map { it.id })
            // El historial del solicitante no se mezcla con el del repartidor aunque sea la misma persona.
            val mios = repo(http, "tok-r1").listarMisPedidos("")
            assertNull("sin pedidos como solicitante el servidor responde 404 → null, no se rellena con asignaciones", mios)
        }
    }

    @Test
    fun el_store_local_es_de_una_cuenta_y_se_recrea_si_cambia_la_identidad() {
        val a = PedidoSolicitanteStoreFactory.crear(null, Identidad("Ana", "ana@uttt.edu.mx"))
        val b = PedidoSolicitanteStoreFactory.crear(null, Identidad("Beto", "beto@uttt.edu.mx"))
        assertNotEquals(a.clave(), b.clave())
        a.agregar(com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante("x1", "", "c", "t", tarifa = "1", esDemo = false))
        assertTrue(b.todos().isEmpty())
        val g = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/data/AuthGraph.kt").readText()
        assertTrue(g.contains("store.clave() != claveActual"))
    }
}
