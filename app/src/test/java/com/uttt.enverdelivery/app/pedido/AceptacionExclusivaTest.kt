package com.uttt.enverdelivery.app.pedido

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAccept
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.MENSAJE_PEDIDO_NO_DISPONIBLE
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * Dos repartidores aceptan el MISMO pedido a la vez contra un servidor de prueba que asigna de
 * forma atómica (compareAndSet). Demuestra que el cliente respeta la respuesta: solo una
 * aceptación se confirma y la otra recibe el mensaje de «ya no disponible». La garantía real de
 * exclusividad está en el Backend; esta prueba NO la demuestra, solo el comportamiento de Android.
 */
class AceptacionExclusivaTest {
    private val id = "00000000-0000-0000-0000-000000000001"
    private val estado = """{"rescuerEnabled":true}"""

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

    @Test
    fun dos_repartidores_simultaneos_solo_uno_queda_asignado() {
        val ganador = AtomicReference<String?>(null)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newFixedThreadPool(4)
        val posts = java.util.concurrent.atomic.AtomicInteger()
        server.createContext("/") { ex ->
            try {
                val quien = ex.requestHeaders.getFirst("Authorization").orEmpty()
                ex.requestBody.readBytes()
                val ruta = ex.requestURI.path
                val (http, body) = when {
                    ruta.endsWith("/rescuer-status") -> 200 to estado
                    ruta.endsWith("/accept") -> {
                        posts.incrementAndGet()
                        if (ganador.compareAndSet(null, quien)) 200 to detalle("Aceptado")
                        else 409 to """{"code":"order_state_conflict"}"""
                    }
                    ruta == "/api/v1/orders/$id" ->
                        if (ganador.get() == quien) 200 to detalle("Aceptado") else 404 to ""
                    else -> 404 to ""
                }
                val bytes = body.toByteArray()
                ex.sendResponseHeaders(http, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
            } finally { ex.close() }
        }
        server.start()
        try {
            val http = EnverHttp("http://127.0.0.1:${server.address.port}", allowInsecureHttpForTests = true)
            fun repartidor(token: String, perfil: String): Pair<ApiPedidoSolicitanteRepository, SessionManager> {
                val s = SessionManager(Memoria())
                s.guardarSesion(token, 600)
                checkNotNull(s.vincularPerfilAutenticado(checkNotNull(s.capturarOperacion()), perfil))
                return ApiPedidoSolicitanteRepository(deliveryApi = DeliveryApi(http), sesiones = s, usuarios = UsersApi(http)) to s
            }
            val (r1, s1) = repartidor("token-a", "00000000-0000-0000-0000-0000000000a1")
            val (r2, s2) = repartidor("token-b", "00000000-0000-0000-0000-0000000000b2")
            val pedido = PedidoSolicitante(id, "", "Papelería", "Cuaderno", tarifa = "25.00", esDemo = false)
            val salida = Array<ResultadoAccept?>(2) { null }
            val listos = CountDownLatch(2)
            val arranque = CountDownLatch(1)
            listOf(0 to (r1 to s1), 1 to (r2 to s2)).forEach { (i, par) ->
                Thread {
                    arranque.await()
                    salida[i] = runBlocking { par.first.verificarParaAccept(checkNotNull(par.second.capturarOperacion()), pedido, { true }) }
                    listos.countDown()
                }.start()
            }
            arranque.countDown()
            assertTrue(listos.await(20, java.util.concurrent.TimeUnit.SECONDS))

            val confirmadas = salida.count { it is ResultadoAccept.Confirmado }
            assertEquals("solo una aceptación puede confirmarse", 1, confirmadas)
            assertEquals(2, posts.get())
            val perdedor = salida.filterIsInstance<ResultadoAccept.NoConfirmado>().single()
            assertEquals(MENSAJE_PEDIDO_NO_DISPONIBLE, perdedor.mensaje)
            assertTrue("el perdedor no puede reintentar", perdedor.bloquearEscritura)
            assertNotNull(ganador.get())
        } finally {
            server.stop(0)
        }
    }

    private fun detalle(estado: String) =
        """{"id":"$id","status":"$estado","category":"Papelería","title":"Cuaderno","cost":"25.00","deliveryTime":"Ahora","location":{"detail":null}}"""
}
