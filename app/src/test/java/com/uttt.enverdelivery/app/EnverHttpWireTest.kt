package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.FormatoCorrelacion
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemasHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.io.IOException
import java.math.BigInteger
import java.util.concurrent.CopyOnWriteArrayList

// FT-12 T1.1 · Transporte EnverHttp contra servidor local simulado (JDK
// HttpServer): método, rutas, cabeceras (Accept/Content-Type/Bearer/
// extras como Idempotency-Key), Retry-After, 2xx/4xx/5xx, red caída,
// HTTPS obligatorio en producción y diagnóstico sin secretos. El método
// PATCH no es escribible en la JVM de pruebas (lista fija de métodos del
// JDK + módulos): su contrato se verifica en UsersApiContractTest con
// doble de TransporteHttp y queda pendiente de dispositivo.
class EnverHttpWireTest {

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

    private data class Respuesta(
        val codigo: Int,
        val cuerpo: String,
        val headers: Map<String, String> = emptyMap(),
        val bytesFaltantes: Int = 0,
        val contentType: String? = "application/json; charset=utf-8"
    )

    private lateinit var servidor: HttpServer
    private val peticiones = CopyOnWriteArrayList<Peticion>()
    private val registrosDiagnostico = CopyOnWriteArrayList<String>()
    @Volatile private var respuestaDelServidor: Respuesta = Respuesta(200, "{}")

    @Before
    fun configurar() {
        peticiones.clear()
        registrosDiagnostico.clear()
        respuestaDelServidor = Respuesta(200, "{}")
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
        respuesta.contentType?.let { intercambio.responseHeaders.add("Content-Type", it) }
        for ((nombre, valor) in respuesta.headers) {
            intercambio.responseHeaders.add(nombre, valor)
        }
        if (bytes.isEmpty()) {
            intercambio.sendResponseHeaders(respuesta.codigo, -1)
        } else {
            if (respuesta.bytesFaltantes > 0) intercambio.responseHeaders.add("Connection", "close")
            intercambio.sendResponseHeaders(respuesta.codigo, bytes.size.toLong() + respuesta.bytesFaltantes)
            try {
                intercambio.responseBody.use { it.write(bytes) }
            } catch (e: java.io.IOException) {
                if (respuesta.bytesFaltantes == 0) throw e
            } finally {
                intercambio.close()
            }
        }
        intercambio.close()
    }

    private fun httpLocal(
        formato: FormatoCorrelacion = FormatoCorrelacion.DESACTIVADO,
        nanoTime: () -> Long = System::nanoTime
    ) = EnverHttp(
        baseUrl = "http://127.0.0.1:${servidor.address.port}",
        allowInsecureHttpForTests = true,
        diagnostico = { registrosDiagnostico += it },
        timeoutMs = 2_000,
        nanoTime = nanoTime,
        formatoCorrelacion = formato
    )

    @Test
    fun media_restringe_http_a_origen_loopback_y_rechaza_destinos_y_bearer_invalidos() {
        val origen = "http://127.0.0.1:${servidor.address.port}"
        val foto = requireNotNull(FotoPublicacion.leer(FotoPublicacion.MIME_JPEG) {
            imagenSintetica(FotoPublicacion.MIME_JPEG).inputStream()
        })
        val path = "/api/v1/media/8d9043fa-a540-4426-9a25-3d30f69cb708/upload"
        val falsos = listOf(
            origen.replace("127.0.0.1", "localhost"), origen.replace("127.0.0.1", "127.0.0.2"),
            "$origen/api/v1", "$origen?", "$origen#", origen.replace("//", "//usuario@")
        )
        for (base in falsos) {
            val http = EnverHttp(base, true, 1_000, System::nanoTime, {})
            assertNull(http.reservarMedia("{}", "fixture-bearer").httpStatus)
            assertNull(http.subirMedia(path, foto, "fixture-bearer").httpStatus)
        }
        val http = httpLocal()
        for (ruta in listOf("$origen$path", "//$path", "$path?x", "$path#x", "/fuera")) {
            assertNull(http.subirMedia(ruta, foto, "fixture-bearer").httpStatus)
        }
        for (token in listOf("", " ", "fixture\r\nInvalida: x")) {
            assertNull(http.reservarMedia("{}", token).httpStatus)
            assertNull(http.subirMedia(path, foto, token).httpStatus)
        }
        assertTrue(peticiones.isEmpty())
        assertTrue(runCatching { EnverHttp(origen) }.exceptionOrNull() is IllegalArgumentException)
    }

    // ================================================================
    // Métodos y cabeceras
    // ================================================================

    @Test
    fun get_envia_accept_y_bearer_y_devuelve_body() {
        respuestaDelServidor = Respuesta(200, """{"id":"abc"}""")
        val r = httpLocal().get("perfil", "/api/v1/users/me", "jwt.wire.1")
        assertTrue(r.resultado is AuthApi.Resultado.Ok)
        val ok = r.resultado as AuthApi.Resultado.Ok
        assertEquals("""{"id":"abc"}""", ok.body)
        val p = peticiones.single()
        assertEquals("GET", p.metodo)
        assertEquals("/api/v1/users/me", p.ruta)
        assertEquals("Bearer jwt.wire.1", p.header("Authorization"))
        assertEquals("application/json", p.header("Accept"))
        assertEquals("", p.cuerpo)
    }

    @Test
    fun get_sin_token_no_envia_authorization() {
        httpLocal().get("sinToken", "/api/v1/orders", accessToken = null)
        assertNullHeader("Authorization")
    }

    private fun assertNullHeader(nombre: String) {
        assertTrue(
            "no debe enviarse $nombre",
            peticiones.single().header(nombre) == null
        )
    }

    @Test
    fun post_envia_cuerpo_content_type_y_extras() {
        respuestaDelServidor = Respuesta(201, "{}")
        val r = httpLocal().post(
            "crearPedido",
            "/api/v1/orders",
            """{"selectedCategory":"Comida"}""",
            accessToken = "jwt.o",
            extras = mapOf("Idempotency-Key" to "clave-idem-1")
        )
        assertTrue(r.resultado is AuthApi.Resultado.Ok)
        val p = peticiones.single()
        assertEquals("POST", p.metodo)
        assertEquals("""{"selectedCategory":"Comida"}""", p.cuerpo)
        assertTrue(p.header("Content-Type")!!.startsWith("application/json"))
        assertEquals("Bearer jwt.o", p.header("Authorization"))
        assertEquals("clave-idem-1", p.header("Idempotency-Key"))
    }

    @Test
    fun put_envia_cuerpo() {
        respuestaDelServidor = Respuesta(200, """{"activeRole":"Rescatista"}""")
        val r = httpLocal().put(
            "activarRol",
            "/api/v1/users/me/active-role",
            """{"activeRole":"Rescatista"}""",
            accessToken = "jwt.u"
        )
        assertTrue(r.resultado is AuthApi.Resultado.Ok)
        val p = peticiones.single()
        assertEquals("PUT", p.metodo)
        assertEquals("""{"activeRole":"Rescatista"}""", p.cuerpo)
    }

    @Test
    fun post_sin_cuerpo_envia_cero_bytes() {
        respuestaDelServidor = Respuesta(204, "")
        val r = httpLocal().post(
            "transicion",
            "/api/v1/orders/abc/accept",
            jsonBody = null,
            accessToken = "jwt.t"
        )
        assertTrue(r.resultado is AuthApi.Resultado.Ok)
        val p = peticiones.single()
        assertEquals("POST", p.metodo)
        assertEquals("", p.cuerpo)
    }

    // ================================================================
    // Errores, Retry-After y red
    // ================================================================

    @Test
    fun respuesta_429_conserva_retry_after() {
        respuestaDelServidor = Respuesta(
            429,
            """{"detail":"slow down"}""",
            headers = mapOf("Retry-After" to "7")
        )
        val r = httpLocal().get("limite", "/api/v1/orders", "jwt.l")
        assertTrue(r.resultado is AuthApi.Resultado.Http)
        assertEquals(7, r.retryAfterSegundos)
        val problema = ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
        assertEquals(TipoProblema.LIMITE, problema!!.tipo)
        assertEquals(7, problema.retryAfterSegundos)
    }

    @Test
    fun respuesta_503_se_clasifica_indisponible() {
        respuestaDelServidor = Respuesta(
            503,
            """{"code":"temporarily_unavailable","detail":"Servicio caído."}"""
        )
        val r = httpLocal().get("perfil", "/api/v1/users/me", "jwt.s")
        val problema = ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
        assertEquals(TipoProblema.INDISPONIBLE, problema!!.tipo)
        assertEquals("Servicio caído.", problema.detail)
    }

    @Test
    fun body_truncado_no_confirma_2xx_y_conserva_http_y_plazo_en_errores() {
        for ((status, tipo) in listOf(200 to TipoProblema.RED, 401 to TipoProblema.SESION_INVALIDA,
            409 to TipoProblema.CONFLICTO, 503 to TipoProblema.INDISPONIBLE)) {
            respuestaDelServidor = Respuesta(status, """{"code":"rescuer_phone_required"}""",
                headers = mapOf("Retry-After" to "2147483648"), bytesFaltantes = 41)
            val r = httpLocal().post("alta", "/api/v1/users/me/rescuer-enrollment", "{}", "jwt.fixture")
            assertEquals(status, r.httpStatus)
            assertTrue(r.lecturaFallida)
            assertFalse(r.resultado is AuthApi.Resultado.Ok)
            assertNull(r.retryAfterSegundos)
            val p = ProblemasHttp.de(r, OperacionHttp.ALTA)!!
            assertEquals(tipo, p.tipo)
            assertNull(p.conflicto)
            assertEquals(BigInteger("2147483648"), p.retryAfter!!.segundos)
        }
        assertEquals(List(4) { "POST" }, peticiones.map { it.metodo })
    }

    @Test
    fun retry_after_wire_solo_segundos_ascii_unicos_sin_limite_int_o_long() {
        val casos = listOf(null to null, "0" to "0", " 0007 " to "7",
            "18446744073709551616" to "18446744073709551616", "-1" to null,
            "+1" to null, "1.5" to null, "1, 2" to null, "Wed, 09 Dec 2026 10:00:00 GMT" to null)
        for ((header, esperado) in casos) {
            respuestaDelServidor = Respuesta(429, "", header?.let { mapOf("Retry-After" to it) }.orEmpty())
            val r = httpLocal().get("limite", "/api/v1/orders", "jwt.fixture")
            assertEquals(esperado, r.retryAfter?.segundos?.toString())
            assertFalse(r.lecturaFallida)
        }
        respuestaDelServidor = Respuesta(429, "", mapOf("Retry-After" to "3", "retry-after" to "4"))
        assertNull(httpLocal().get("limite", "/api/v1/orders", "jwt.fixture").retryAfter)
    }

    @Test
    fun d4_correlacion_desactivada_por_defecto_para_cabecera_y_envelope() {
        val sinPolitica = EnverHttp("http://127.0.0.1:${servidor.address.port}", true)
        for (headers in listOf(emptyMap(), mapOf("X-Correlation-ID" to hexDeCabecera))) {
            respuestaDelServidor = Respuesta(503, envelopeHex, headers + ("Retry-After" to "2"), contentType = tipoProblema)
            val r = sinPolitica.get("fixture", "/fixture", null)
            assertNull(r.correlacion)
            assertEquals(TipoProblema.INDISPONIBLE, ProblemasHttp.de(r, OperacionHttp.ALTA)?.tipo)
            assertEquals(BigInteger.valueOf(2), r.retryAfter?.segundos)
        }
    }

    @Test
    fun d4_fixture_rechaza_bases_fuera_del_origen_permitido() {
        val formato = FormatoCorrelacion.HEX_ASCII_32
        for (base in listOf("http://fixture.invalid", "https://127.0.0.1", "http://localhost",
            "http://usuario@127.0.0.1", "http://127.0.0.1:0", "http://127.0.0.1:65536")) {
            val rechazo = runCatching { EnverHttp(base, true, 2_000, System::nanoTime, {}, formato) }.exceptionOrNull()
            assertTrue("base $base", rechazo is IllegalArgumentException)
        }
        val sinOptIn = runCatching {
            EnverHttp("http://127.0.0.1", false, 2_000, System::nanoTime, {}, formato)
        }.exceptionOrNull()
        assertTrue(sinOptIn is IllegalArgumentException)
        assertTrue(peticiones.isEmpty())
    }

    @Test
    fun d4_fixture_no_usa_proxy_del_proceso() {
        val previo = ProxySelector.getDefault()
        var consultas = 0
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI): List<Proxy> {
                consultas++
                return listOf(Proxy(Proxy.Type.HTTP, servidor.address))
            }

            override fun connectFailed(uri: URI, sa: SocketAddress, ioe: IOException) = Unit
        })
        try {
            respuestaDelServidor = Respuesta(503, envelopeHex, contentType = tipoProblema)
            val formato = FormatoCorrelacion.HEX_ASCII_32
            val r = httpLocal(formato).get("fixture", "/directo", "jwt.fixture")
            assertEquals(formato.validar(hexDeEnvelope), r.correlacion)
            assertEquals(0, consultas)
            assertEquals("/directo", peticiones.single().ruta)
        } finally {
            ProxySelector.setDefault(previo)
        }
    }

    @Test
    fun d4_fixture_rechaza_cambiar_el_puerto_o_la_autoridad_antes_de_abrir_red() {
        val puerto = servidor.address.port.toString()
        val http = EnverHttp("http://127.0.0.1:${puerto.dropLast(1)}", true,
            2_000, System::nanoTime, { registrosDiagnostico += it }, FormatoCorrelacion.HEX_ASCII_32)
        for (ruta in listOf("${puerto.last()}/otro-puerto", "@127.0.0.1:$puerto/otra-autoridad")) {
            val r = http.get("fixture", ruta, "jwt.fixture")
            assertEquals(AuthApi.Resultado.Red(AuthApi.TipoRed.OTRO), r.resultado)
            assertNull(r.httpStatus)
            assertNull(r.correlacion)
        }
        assertTrue(peticiones.isEmpty())
    }

    @Test
    fun d4_fixture_no_sigue_redirect_a_otro_puerto_loopback() {
        val destino = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val recibidas = CopyOnWriteArrayList<String>()
        destino.createContext("/") {
            recibidas += it.requestURI.path
            it.sendResponseHeaders(204, -1)
            it.close()
        }
        destino.start()
        try {
            respuestaDelServidor = Respuesta(307, "", mapOf("Location" to "http://127.0.0.1:${destino.address.port}/no"))
            val r = httpLocal(FormatoCorrelacion.HEX_ASCII_32).get("fixture", "/redirect", "jwt.fixture")
            assertEquals(307, r.httpStatus)
            assertEquals("/redirect", peticiones.single().ruta)
            assertTrue(recibidas.isEmpty())
        } finally {
            destino.stop(0)
        }
    }

    @Test
    fun d4_wire_cabecera_unica_prevalece_y_el_fallback_no_reutiliza_duplicados() {
        val formato = FormatoCorrelacion.HEX_ASCII_32
        val http = httpLocal(formato)
        val header = "X-Correlation-ID"
        val casos = listOf(
            mapOf("x-CoRrElAtIoN-iD" to hexDeCabecera) to hexDeCabecera,
            emptyMap<String, String>() to hexDeEnvelope,
            mapOf(header to "correlacion-invalida") to hexDeEnvelope,
            mapOf(header to hexDeCabecera, header.lowercase() to hexDeCabecera) to hexDeEnvelope,
            mapOf(header to "$hexDeCabecera,$hexDeEnvelope") to hexDeEnvelope
        )
        for ((headers, esperado) in casos) {
            respuestaDelServidor = Respuesta(503, envelopeHex, headers, contentType = tipoProblema)
            val r = http.get("fixture", "/fixture", null)
            assertNotNull(r.correlacion)
            assertEquals(formato.validar(esperado), r.correlacion)
        }
        assertTrue(peticiones.all { it.header(header) == null })
    }

    @Test
    fun d4_wire_fallback_solo_con_content_type_problem_json_unico() {
        val formato = FormatoCorrelacion.HEX_ASCII_32
        val http = httpLocal(formato)
        for (tipo in listOf(null, "application/json", "text/html", "application/problem+jsonx",
            "application/problem+json, application/json", "application/problem+json; charset=utf-8, text/html")) {
            respuestaDelServidor = Respuesta(503, envelopeHex, contentType = tipo)
            val r = http.get("fixture", "/fixture", null)
            assertNull(tipo, r.correlacion)
            assertEquals(TipoProblema.INDISPONIBLE, ProblemasHttp.de(r, OperacionHttp.ALTA)?.tipo)
        }
        respuestaDelServidor = Respuesta(503, envelopeHex, mapOf("content-type" to tipoProblema), contentType = tipoProblema)
        assertNull(http.get("fixture", "/fixture", null).correlacion)
        respuestaDelServidor = Respuesta(503, envelopeHex, contentType = "Application/Problem+JSON; charset=\"UTF-8\"")
        assertEquals(formato.validar(hexDeEnvelope), http.get("fixture", "/fixture", null).correlacion)
        respuestaDelServidor = Respuesta(503, envelopeHex, mapOf("X-Correlation-ID" to hexDeCabecera))
        assertEquals(formato.validar(hexDeCabecera), http.get("fixture", "/fixture", null).correlacion)
    }

    @Test
    fun d4_wire_conserva_solo_cabecera_valida_si_falla_lectura() {
        val formato = FormatoCorrelacion.HEX_ASCII_32
        val http = httpLocal(formato)
        for (headers in listOf(emptyMap(), mapOf("X-Correlation-ID" to hexDeCabecera))) {
            respuestaDelServidor = Respuesta(503, envelopeHex, headers + ("Retry-After" to "7"),
                bytesFaltantes = 32, contentType = tipoProblema)
            val r = http.get("fixture", "/fixture", null)
            assertTrue(r.lecturaFallida)
            assertEquals(503, r.httpStatus)
            assertEquals(BigInteger.valueOf(7), r.retryAfter?.segundos)
            assertEquals(formato.validar(headers["X-Correlation-ID"]), r.correlacion)
            assertFalse(r.toString().contains(hexDeCabecera))
        }
        assertTrue(registrosDiagnostico.size == 2 && registrosDiagnostico.all {
            it.matches(Regex("op=GET etapa=lectura fallo=[A-Z_]+ duracionMs=[0-9]+"))
        })
    }

    @Test
    fun d4_wire_uuid_explicito_y_sin_proyeccion_a_mensaje_ni_diagnostico() {
        val formato = FormatoCorrelacion.UUID_CANONICO
        val uuid = "01234567-89ab-4cde-89ab-0123456789ab"
        val http = httpLocal(formato)
        respuestaDelServidor = Respuesta(503, envelopeHex, mapOf("X-Correlation-ID" to hexDeCabecera), contentType = tipoProblema)
        assertNull(http.get("fixture", "/fixture", null).correlacion)
        respuestaDelServidor = Respuesta(503, envelopeHex, mapOf("X-Correlation-ID" to uuid), contentType = tipoProblema)
        val r = http.get("fixture", "/fixture", null)
        assertNotNull(r.correlacion)
        assertEquals(formato.validar(uuid), r.correlacion)
        assertNull(r.copy().correlacion)
        val problema = ProblemasHttp.de(r, OperacionHttp.ALTA)!!
        val sinMetadato = ProblemasHttp.de(r.copy(), OperacionHttp.ALTA)!!
        assertEquals(sinMetadato.mensaje, problema.mensaje)
        assertTrue((registrosDiagnostico + listOf(r.toString(), r.correlacion.toString(), problema.toString(), problema.mensaje))
            .none { it.contains(uuid) || it.contains(hexDeEnvelope) || it.contains(hexDeCabecera) })
    }

    private val tipoProblema = "application/problem+json"
    private val hexDeCabecera = "0123456789abcdef".repeat(2)
    private val hexDeEnvelope = "fedcba9876543210".repeat(2)
    private val envelopeHex =
        """{"type":"about:blank","title":"Fixture","status":503,"code":"temporarily_unavailable","traceId":"$hexDeEnvelope"}"""

    @Test
    fun vencer_plazo_no_envia_escritura_y_get_fallido_no_se_repite() {
        val f = ProblemasHttpTest.Fixture()
        val ambito = f.ambito()
        val transporte = httpLocal { f.ns }
        val pedido = "/api/v1/orders/pedido-a"
        respuestaDelServidor = Respuesta(503, "", mapOf("Retry-After" to "7"))
        val r = transporte.post("aceptar", "$pedido/accept", null, "jwt.fixture")
        f.ns = 2_000_000_000L
        val espera = f.espera(ambito, r)
        assertEquals(BigInteger.valueOf(5), espera.segundosRestantes(ambito))
        f.ns = 6_999_999_999L
        assertFalse(espera.tomarGetDiferido(ambito))
        f.ns++
        assertEquals(BigInteger.ZERO, espera.segundosRestantes(ambito))
        assertEquals(listOf("POST"), peticiones.map { it.metodo })
        repeat(2) {
            if (espera.tomarGetDiferido(ambito)) {
                val lectura = transporte.get("detalle", pedido, "jwt.fixture")
                assertEquals(503, lectura.httpStatus)
            }
        }
        assertEquals(listOf("POST" to "$pedido/accept", "GET" to pedido), peticiones.map { it.metodo to it.ruta })
    }

    @Test
    fun un_200_completo_conserva_la_espera_para_el_get_de_confirmacion() {
        val f = ProblemasHttpTest.Fixture()
        val ambito = f.ambito(op = OperacionHttp.ALTA)
        respuestaDelServidor = Respuesta(200, "{}", mapOf("Retry-After" to "2"))
        val r = httpLocal { f.ns }.post("alta", "/api/v1/users/me/rescuer-enrollment", "{}", "jwt.fixture")
        assertNull(ProblemasHttp.de(r, OperacionHttp.ALTA))
        val espera = f.espera(ambito, r)
        assertEquals(BigInteger.valueOf(2), espera.segundosRestantes(ambito))
        assertFalse(espera.tomarGetDiferido(ambito))
        f.ns = 2_000_000_000L
        assertTrue(espera.tomarGetDiferido(ambito))
        assertFalse(espera.tomarGetDiferido(ambito))
        assertEquals(listOf("POST"), peticiones.map { it.metodo })
    }

    @Test
    fun constructor_compatible_y_redireccion_no_reenvia_post() {
        respuestaDelServidor = Respuesta(307, "{}", mapOf("Location" to "/no-seguir"))
        val http = EnverHttp("http://127.0.0.1:${servidor.address.port}", true, { registrosDiagnostico += it })
        val r = http.post("fixture", "/origen", "{}", "jwt.fixture")
        assertEquals(307, r.httpStatus)
        assertTrue(r.resultado is AuthApi.Resultado.Http)
        assertFalse(r.lecturaFallida)
        assertEquals(listOf("POST" to "/origen"), peticiones.map { it.metodo to it.ruta })
    }

    @Test
    fun http_real_clasifica_aun_sin_envelope_utilizable() {
        val casos = mapOf(400 to TipoProblema.VALIDACION, 401 to TipoProblema.SESION_INVALIDA,
            403 to TipoProblema.DENEGADO, 404 to TipoProblema.NO_ENCONTRADO, 409 to TipoProblema.CONFLICTO,
            413 to TipoProblema.VALIDACION, 415 to TipoProblema.VALIDACION, 429 to TipoProblema.LIMITE,
            500 to TipoProblema.SERVIDOR, 503 to TipoProblema.INDISPONIBLE)
        for ((status, tipo) in casos) {
            for (body in listOf("", "<html>no disponible</html>", """{"status":200,"code":"media_not_usable"""")) {
                respuestaDelServidor = Respuesta(status, body)
                val respuesta = httpLocal().put("media", "/api/v1/media/fixture/upload", "{}", "jwt.fixture")
                val problema = ProblemasHttp.de(respuesta, OperacionHttp.SUBIR_MEDIA)!!
                assertEquals(status, problema.httpStatus)
                assertEquals(tipo, problema.tipo)
                assertNull(problema.conflicto)
            }
        }
        assertEquals(List(casos.size * 3) { "PUT" }, peticiones.map { it.metodo })
    }

    @Test
    fun servidor_caido_es_red_conexion_sin_exito_falso() {
        servidor.stop(0)
        val r = httpLocal().get("perfil", "/api/v1/users/me", "jwt.x")
        assertTrue(r.resultado is AuthApi.Resultado.Red)
        assertEquals(
            AuthApi.TipoRed.CONEXION,
            (r.resultado as AuthApi.Resultado.Red).tipo
        )
        assertTrue(registrosDiagnostico.any { it.contains("fallo=") })
        assertEquals(TipoProblema.RED, ProblemasHttp.de(r, OperacionHttp.PERFIL)!!.tipo)
    }

    // ================================================================
    // Producción y diagnóstico
    // ================================================================

    @Test
    fun produccion_requiere_https() {
        assertTrue(EnverHttp().baseUrlComienzaConHttps())
        val error = runCatching {
            EnverHttp(baseUrl = "http://inseguro.example")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun diagnostico_no_contiene_token_ni_cuerpo() {
        respuestaDelServidor = Respuesta(
            401,
            """{"code":"authentication_failed"}"""
        )
        httpLocal().get("perfil", "/api/v1/users/me", "jwt.secreto.no.debe.loguearse")
        httpLocal().post(
            "crearPedido",
            "/api/v1/orders",
            """{"orderTitle":"Necesito una torta"}""",
            accessToken = "jwt.secreto.2"
        )
        assertTrue(registrosDiagnostico.isNotEmpty())
        for (linea in registrosDiagnostico) {
            assertFalse(linea.contains("jwt.secreto"))
            assertFalse(linea.contains("Bearer"))
            assertFalse(linea.contains("Necesito una torta"))
            assertTrue(linea.contains("op="))
            assertTrue(linea.contains("etapa="))
        }
        assertNotNull(registrosDiagnostico.firstOrNull())
    }

    @Test
    fun diagnostico_y_representacion_no_reflejan_entradas_no_confiables() {
        val privado = "fixture-privado"
        respuestaDelServidor = Respuesta(409, """{"code":"$privado","detail":"$privado"}""",
            mapOf("Retry-After" to privado))
        val r = httpLocal().post("$privado\netapa=falsa", "/fixture/$privado", "{\"texto\":\"$privado\"}", privado)
        val p = ProblemasHttp.de(r, OperacionHttp.ALTA)!!
        assertFalse(r.toString().contains(privado))
        assertFalse(p.mensaje.contains(privado))
        assertFalse(p.toString().contains(privado))
        assertTrue(registrosDiagnostico.single().matches(Regex("op=POST etapa=lectura http=409 duracionMs=[0-9]+")))
    }

    @Test
    fun las_tres_rutas_de_negocio_llegan_al_servidor() {
        httpLocal().get("feed", "/api/v1/orders", "jwt.a")
        httpLocal().post("mine", "/api/v1/orders/mine", null, "jwt.a")
        httpLocal().put(
            "activarRol",
            "/api/v1/users/me/active-role",
            """{"activeRole":"Rescatista"}""",
            "jwt.a"
        )
        assertEquals(
            listOf("/api/v1/orders", "/api/v1/orders/mine", "/api/v1/users/me/active-role"),
            peticiones.map { it.ruta }
        )
    }
}
