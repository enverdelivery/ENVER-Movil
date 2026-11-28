package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

// Contrato de T1.1: POST /api/v1/orders contra servidor local simulado.
// Valida body literal PDF v3, Authorization Bearer, 2xx/4xx/5xx, red,
// ausencia de sesión y diagnóstico sin secretos. Sin rating ni rutas CAPEND.
class EnverApiV1IntegrationTest {

    private class AlmacenFalso : com.uttt.enverdelivery.app.data.session.TokenStorage {
        var guardado: com.uttt.enverdelivery.app.data.session.Session? = null
        var identidad: com.uttt.enverdelivery.app.data.session.Identidad? = null
        override fun save(session: com.uttt.enverdelivery.app.data.session.Session) {
            guardado = session
        }
        override fun load(): com.uttt.enverdelivery.app.data.session.Session? = guardado
        override fun clearSession() {
            guardado = null
        }
        override fun clear() {
            guardado = null
            identidad = null
        }
        override fun saveIdentity(fullName: String, email: String) {
            identidad = com.uttt.enverdelivery.app.data.session.Identidad(fullName, email)
        }
        override fun loadIdentity(): com.uttt.enverdelivery.app.data.session.Identidad? = identidad
        override fun clearIdentity() {
            identidad = null
        }
    }

    private class Peticion(
        val metodo: String,
        val ruta: String,
        val encabezados: Map<String, List<String>>,
        val cuerpo: String
    ) {
        fun header(nombre: String): String? =
            encabezados.entries.firstOrNull { it.key.equals(nombre, ignoreCase = true) }
                ?.value?.firstOrNull()
    }

    private data class Respuesta(val codigo: Int, val cuerpo: String)

    private lateinit var servidor: HttpServer
    private lateinit var almacen: AlmacenFalso
    private lateinit var sesion: com.uttt.enverdelivery.app.data.session.SessionManager
    private val peticiones = CopyOnWriteArrayList<Peticion>()
    private val registrosDiagnostico = CopyOnWriteArrayList<String>()
    private var ahora = 1_000_000L
    private var respuestaDelServidor: Respuesta = Respuesta(201, "{}")

    @Before
    fun configurar() {
        peticiones.clear()
        registrosDiagnostico.clear()
        ahora = 1_000_000L
        almacen = AlmacenFalso()
        sesion = com.uttt.enverdelivery.app.data.session.SessionManager(almacen) { ahora }
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { intercambio -> manejar(intercambio) }
        servidor.start()
    }

    @After
    fun apagar() {
        servidor.stop(0)
    }

    private fun manejar(intercambio: HttpExchange) {
        val cuerpo = intercambio.requestBody.readBytes().toString(Charsets.UTF_8)
        peticiones += Peticion(
            metodo = intercambio.requestMethod,
            ruta = intercambio.requestURI.path,
            encabezados = intercambio.requestHeaders.toMap(),
            cuerpo = cuerpo
        )
        val respuesta = respuestaDelServidor
        val bytes = respuesta.cuerpo.toByteArray(Charsets.UTF_8)
        intercambio.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        if (bytes.isEmpty()) {
            intercambio.sendResponseHeaders(respuesta.codigo, -1)
        } else {
            intercambio.sendResponseHeaders(respuesta.codigo, bytes.size.toLong())
            intercambio.responseBody.use { it.write(bytes) }
        }
        intercambio.close()
    }

    private fun apiLocal() = com.uttt.enverdelivery.app.data.remote.EnverApiV1(
        baseUrl = "http://127.0.0.1:${servidor.address.port}",
        allowInsecureHttpForTests = true,
        diagnostico = { registrosDiagnostico += it }
    )

    private fun repositorio() = com.uttt.enverdelivery.app.data.OrdersRepository(
        apiLocal(),
        sesion
    )

    private fun abrirSesion(token: String = "jwt.test.orders.1") {
        sesion.guardarSesion(token, 900)
        ahora = 1_000_000L
    }

    private fun crearPedidoDemo() = runBlocking {
        repositorio().crearPedido(
            selectedCategory = "Comida",
            orderTitle = "Necesito una torta",
            specialInstructions = "Sin cebolla",
            tarifa = "30",
            deliveryTime = "Ahora",
            mediaId = null
        )
    }

    // ================================================================
    // POST /api/v1/orders — cuerpo exacto PDF v3
    // ================================================================

    @Test
    fun crear_pedido_body_literal_pdf_v3_con_media_id_null() {
        respuestaDelServidor = Respuesta(201, """{"message":"Pedido creado"}""")
        abrirSesion()
        val resultado = crearPedidoDemo()

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoPedido.Exito)
        assertEquals(1, peticiones.size)
        val p = peticiones.first()
        assertEquals("POST", p.metodo)
        assertEquals("/api/v1/orders", p.ruta)
        assertEquals(
            """{"selectedCategory":"Comida","orderTitle":"Necesito una torta","specialInstructions":"Sin cebolla","tarifa":"30","deliveryTime":"Ahora","mediaId":null}""",
            p.cuerpo
        )
        assertFalse(p.cuerpo.contains("imageResId"))
        assertFalse(p.cuerpo.contains("photoPath"))
        assertFalse(p.cuerpo.contains("description"))
    }

    @Test
    fun crear_pedido_200_tambien_es_exito() {
        respuestaDelServidor = Respuesta(200, "{}")
        abrirSesion()
        assertTrue(crearPedidoDemo() is com.uttt.enverdelivery.app.data.ResultadoPedido.Exito)
    }

    @Test
    fun crear_pedido_envia_bearer_desde_sesion() {
        respuestaDelServidor = Respuesta(201, "{}")
        abrirSesion("jwt.solo.para.pedidos")
        crearPedidoDemo()
        assertEquals(
            "Bearer jwt.solo.para.pedidos",
            peticiones.first().header("Authorization")
        )
    }

    // ================================================================
    // Errores HTTP honestos
    // ================================================================

    @Test
    fun crear_pedido_401_no_inventa_exito() {
        respuestaDelServidor = Respuesta(
            401,
            """{"type":"about:blank","title":"Unauthorized","status":401,"code":"authentication_failed"}"""
        )
        abrirSesion()
        val resultado = crearPedidoDemo()
        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
                .mensaje.contains("sesión")
        )
    }

    @Test
    fun crear_pedido_422_muestra_mensaje_del_servidor() {
        respuestaDelServidor = Respuesta(422, """{"message":"Datos de pedido inválidos"}""")
        abrirSesion()
        val resultado = crearPedidoDemo()
        assertEquals(
            "Datos de pedido inválidos",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error).mensaje
        )
    }

    @Test
    fun crear_pedido_429_rate_limit() {
        respuestaDelServidor = Respuesta(429, """{"message":"too many requests"}""")
        abrirSesion()
        val resultado = crearPedidoDemo()
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
                .mensaje.contains("Demasiados")
        )
    }

    @Test
    fun crear_pedido_409_conflicto() {
        respuestaDelServidor = Respuesta(409, """{"message":"conflicto de pedido"}""")
        abrirSesion()
        val resultado = crearPedidoDemo()
        assertEquals(
            "conflicto de pedido",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error).mensaje
        )
    }

    @Test
    fun crear_pedido_503_servidor_no_disponible_sin_exito_falso() {
        respuestaDelServidor = Respuesta(
            503,
            """{"type":"about:blank","title":"Service Unavailable","status":503,"detail":"El servicio no está disponible temporalmente.","code":"temporarily_unavailable"}"""
        )
        abrirSesion()
        val resultado = crearPedidoDemo()
        assertEquals(
            "El servidor no está disponible ahora mismo. Intenta más tarde.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error).mensaje
        )
        assertTrue(
            registrosDiagnostico.any {
                it.contains("op=crearPedido") && it.contains("http=503")
            }
        )
    }

    // ================================================================
    // Sin sesión / red / diagnóstico / límites de alcance
    // ================================================================

    @Test
    fun crear_pedido_sin_sesion_no_abre_red() {
        val resultado = crearPedidoDemo()
        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
                .mensaje.contains("Inicia sesión")
        )
        assertTrue("no debe haber peticiones", peticiones.isEmpty())
    }

    @Test
    fun crear_pedido_servidor_caido_es_error_de_red_honesto() {
        abrirSesion()
        servidor.stop(0)
        val resultado = crearPedidoDemo()
        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoPedido.Error)
        val mensaje =
            (resultado as com.uttt.enverdelivery.app.data.ResultadoPedido.Error).mensaje
        assertTrue(
            mensaje.contains("conectar") || mensaje.contains("conexión") ||
                mensaje.contains("servidor")
        )
        assertTrue(
            registrosDiagnostico.any {
                it.contains("op=crearPedido") && it.contains("fallo=")
            }
        )
    }

    @Test
    fun diagnostico_no_contiene_token_ni_cuerpo() {
        respuestaDelServidor = Respuesta(503, """{"message":"caído"}""")
        abrirSesion("jwt.secreto.no.debe.loguearse")
        crearPedidoDemo()
        assertTrue(registrosDiagnostico.isNotEmpty())
        for (linea in registrosDiagnostico) {
            assertFalse(linea.contains("jwt.secreto"))
            assertFalse(linea.contains("Bearer"))
            assertFalse(linea.contains("Necesito una torta"))
            assertFalse(linea.contains("Comida"))
        }
    }

    @Test
    fun enver_api_v1_no_expone_metodos_capend() {
        val nombres = com.uttt.enverdelivery.app.data.remote.EnverApiV1::class.java
            .declaredMethods
            .map { it.name.lowercase() }
        val prohibidos = listOf(
            "cancel", "rating", "calificar", "accept", "start", "arrive",
            "confirm", "completion", "presign", "enrollment", "users",
            "assigned", "mine", "active"
        )
        for (p in prohibidos) {
            assertFalse(
                "no debe existir método con «$p»",
                nombres.any { it.contains(p) }
            )
        }
        assertTrue(nombres.any { it.contains("crearpedido") })
    }

    @Test
    fun base_url_produccion_es_https() {
        val prod = com.uttt.enverdelivery.app.data.remote.EnverApiV1()
        assertTrue(prod.baseUrlComienzaConHttps())
        assertEquals(
            "https://d3htt8nzgp6ksn.cloudfront.net",
            com.uttt.enverdelivery.app.data.remote.EnverApiV1.API_BASE_URL
        )
        assertEquals(
            "/api/v1/orders",
            com.uttt.enverdelivery.app.data.remote.EnverApiV1.ORDERS_PATH
        )
    }
}
