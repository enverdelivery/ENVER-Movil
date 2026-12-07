package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList

// Integración de autenticación contra un SERVIDOR LOCAL SIMULADO (JDK
// HttpServer). No se pega contra la API real: se valida el contrato exacto
// (rutas, método, cuerpo, Authorization, códigos 201/200/204/4xx/5xx) y el
// manejo honesto de errores. Sin dependencias nuevas.
class AuthApiIntegrationTest {

    // --- Doble en memoria de TokenStorage (sin Keystore en JVM de pruebas) ---
    private class AlmacenFalso : com.uttt.enverdelivery.app.data.session.TokenStorage {
        var guardado: com.uttt.enverdelivery.app.data.session.Session? = null
        var identidad: com.uttt.enverdelivery.app.data.session.Identidad? = null
        var limpiezas = 0
        var limpiezasSesion = 0
        override fun save(session: com.uttt.enverdelivery.app.data.session.Session) {
            guardado = session
        }
        override fun load(): com.uttt.enverdelivery.app.data.session.Session? = guardado
        override fun clearSession() {
            guardado = null
            limpiezasSesion++
        }
        override fun clear() {
            guardado = null
            identidad = null
            limpiezas++
        }
        override fun saveIdentity(fullName: String, email: String, id: String) {
            identidad = com.uttt.enverdelivery.app.data.session.Identidad(fullName, email, id)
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
    private var respuestaDelServidor: Respuesta = Respuesta(200, "{}")

    @Before
    fun configurar() {
        peticiones.clear()
        registrosDiagnostico.clear()
        ahora = 1_000_000L
        almacen = AlmacenFalso()
        sesion = com.uttt.enverdelivery.app.data.session.SessionManager(almacen) { ahora }
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { intercambio ->
            manejar(intercambio)
        }
        servidor.start()
    }

    @After
    fun apagar() {
        servidor.stop(0)
    }

    private fun manejar(intercambio: HttpExchange) {
        val cuerpo = intercambio.requestBody.readBytes().toString(Charsets.UTF_8)
        val peticion = Peticion(
            metodo = intercambio.requestMethod,
            ruta = intercambio.requestURI.path,
            encabezados = intercambio.requestHeaders.toMap(),
            cuerpo = cuerpo
        )
        peticiones += peticion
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

    private fun apiLocal() = com.uttt.enverdelivery.app.data.remote.AuthApi(
        baseUrl = "http://127.0.0.1:${servidor.address.port}",
        allowInsecureHttpForTests = true,
        diagnostico = { registrosDiagnostico += it }
    )

    private fun repositorio() = com.uttt.enverdelivery.app.data.AuthRepositoryApi(apiLocal(), sesion)

    // ================================================================
    // REGISTRO: POST /api/v1/auth/register
    // ================================================================

    @Test
    fun registro_201_sin_jwt_envia_los_cuatro_campos_del_contrato() = runBlocking {
        respuestaDelServidor = Respuesta(201, """{"message":"Usuario creado"}""")
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertEquals(1, peticiones.size)
        val p = peticiones.first()
        assertEquals("POST", p.metodo)
        assertEquals("/api/v1/auth/register", p.ruta)
        // Contrato: fullName, email, password y phone (E.164); sin extras.
        assertEquals(
            """{"fullName":"Mateo Alarcón","email":"alumno@uttt.edu.mx","password":"claveSegura123","phone":"+525512345678"}""",
            p.cuerpo
        )
        assertFalse(p.cuerpo.contains("confirmPassword"))
        assertFalse(p.cuerpo.contains("role"))
        // Sin sesión: el registro NO debe crear token.
        assertNull(almacen.guardado)
    }

    @Test
    fun registro_201_guarda_identidad_del_registro() = runBlocking {
        respuestaDelServidor = Respuesta(
            201,
            """{"id":"c7b3d1e2","fullName":"Aleks Andrew Garcia Granados","email":"aleks@uttt.edu.mx"}"""
        )
        val resultado = repositorio().registrarCuenta(
            "Aleks Andrew Garcia Granados",
            "aleks@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertEquals(
            com.uttt.enverdelivery.app.data.session.Identidad(
                "Aleks Andrew Garcia Granados",
                "aleks@uttt.edu.mx",
                id = "c7b3d1e2"
            ),
            sesion.identidad()
        )
        // El registro no crea sesión.
        assertNull(almacen.guardado)
    }

    @Test
    fun registro_201_sin_identidad_en_cuerpo_usa_datos_escritos() = runBlocking {
        respuestaDelServidor = Respuesta(201, """{"message":"Usuario creado"}""")
        val resultado = repositorio().registrarCuenta(
            "Aleks Andrew Garcia Granados",
            "aleks@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertEquals(
            com.uttt.enverdelivery.app.data.session.Identidad(
                "Aleks Andrew Garcia Granados",
                "aleks@uttt.edu.mx",
                id = ""
            ),
            sesion.identidad()
        )
        assertNull(almacen.guardado)
    }

    @Test
    fun registro_dominio_invalido_no_abre_red() = runBlocking {
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@gmail.com",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
                .mensaje.contains("@uttt.edu.mx")
        )
        assertTrue("no debe haber peticiones", peticiones.isEmpty())
    }

    @Test
    fun registro_password_corta_no_abre_red() = runBlocking {
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "corta123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
                .mensaje.contains("12")
        )
        assertTrue(peticiones.isEmpty())
    }

    @Test
    fun registro_400_muestra_mensaje_del_servidor() = runBlocking {
        respuestaDelServidor =
            Respuesta(400, """{"message":"El correo no es válido según el formato"}""")
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertEquals(
            "El correo no es válido según el formato",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
    }

    @Test
    fun registro_409_correo_ya_registrado() = runBlocking {
        respuestaDelServidor = Respuesta(409, """{"message":"duplicado"}""")
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertEquals(
            "Ese correo ya está registrado.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
    }

    @Test
    fun registro_503_servidor_no_disponible_sin_inventar_exito() = runBlocking {
        // Respuesta observada en la API real el 2026-11-19: problem+json con 503.
        respuestaDelServidor = Respuesta(
            503,
            """{"type":"about:blank","title":"Service Unavailable","status":503,"detail":"El servicio no está disponible temporalmente.","code":"temporarily_unavailable"}"""
        )
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertEquals(
            "No pudimos confirmar tu registro. Es posible que tu cuenta ya exista: " +
                "intenta iniciar sesión antes de registrarte de nuevo.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
        // Diagnóstico: deja constancia del código HTTP real recibido.
        assertTrue(
            registrosDiagnostico.any {
                it.contains("op=registrar") &&
                    it.contains("http=503") &&
                    it.contains("duracionMs=")
            }
        )
    }

    @Test
    fun registro_3xx_no_se_sigue_redireccion_y_se_declara_inesperada() = runBlocking {
        respuestaDelServidor = Respuesta(302, "")

        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertEquals(
            "Respuesta inesperada del servidor. Intenta más tarde.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
        // Sin seguimiento automático: exactamente una petición.
        assertEquals(1, peticiones.size)
    }

    // ================================================================
    // LOGIN: POST /api/v1/auth/login
    // ================================================================

    @Test
    fun login_200_con_perfil_503_conserva_la_sesion_sin_inventar_identidad_y_401_la_cierra() = runBlocking {
        fun repoConPerfil(resultado: com.uttt.enverdelivery.app.data.remote.UsersApi.ResultadoPerfil) =
            com.uttt.enverdelivery.app.data.AuthRepositoryApi(apiLocal(), sesion, leerPerfil = { resultado })
        fun error(status: Int) = com.uttt.enverdelivery.app.data.remote.UsersApi.ResultadoPerfil.Error(
            com.uttt.enverdelivery.app.data.remote.ProblemaHttp(
                com.uttt.enverdelivery.app.data.remote.TipoProblema.INDISPONIBLE, status, "temporarily_unavailable", null
            )
        )
        respuestaDelServidor = Respuesta(200, """{"accessToken":"jwt.test.123","tokenType":"Bearer","expiresIn":900}""")
        // 503 al leer el perfil: la sesión sigue vigente y no se fabrica nombre ni id.
        val conServicioCaido = repoConPerfil(error(503)).iniciarSesion("alumno@uttt.edu.mx", "claveSegura123")
        assertTrue(conServicioCaido is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertTrue(sesion.haySesion())
        assertNull(sesion.identidad()?.id?.takeIf { it.isNotEmpty() })
        // 401 al leer el perfil: sí cierra la sesión recién creada.
        val rechazado = repoConPerfil(error(401)).iniciarSesion("alumno@uttt.edu.mx", "claveSegura123")
        assertTrue(rechazado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertFalse(sesion.haySesion())
    }

    @Test
    fun login_200_guarda_token_con_expiracion_de_900s() {
        respuestaDelServidor = Respuesta(
            200,
            """{"accessToken":"jwt.test.123","tokenType":"Bearer","expiresIn":900}"""
        )
        val resultado = runBlocking {
            repositorio().iniciarSesion("alumno@uttt.edu.mx", "claveSegura123")
        }

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        val p = peticiones.first()
        assertEquals("POST", p.metodo)
        assertEquals("/api/v1/auth/login", p.ruta)
        assertEquals(
            """{"email":"alumno@uttt.edu.mx","password":"claveSegura123"}""",
            p.cuerpo
        )
        val guardado = almacen.guardado!!
        assertEquals("jwt.test.123", guardado.accessToken)
        assertEquals(ahora + 900_000L, guardado.expiresAtMillis)
        assertEquals("Bearer jwt.test.123", sesion.authorizationBearer())
        assertTrue(sesion.haySesion())
    }

    @Test
    fun login_con_identidad_del_mismo_correo_la_conserva() = runBlocking {
        sesion.guardarIdentidadDeRegistro(
            "Aleks Andrew Garcia Granados",
            "aleks@uttt.edu.mx"
        )
        respuestaDelServidor = Respuesta(
            200,
            """{"accessToken":"jwt.login.1","tokenType":"Bearer","expiresIn":900}"""
        )
        val resultado = repositorio().iniciarSesion("aleks@uttt.edu.mx", "claveSegura123")

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertEquals(
            com.uttt.enverdelivery.app.data.session.Identidad(
                "Aleks Andrew Garcia Granados",
                "aleks@uttt.edu.mx"
            ),
            sesion.identidad()
        )
        assertEquals("jwt.login.1", almacen.guardado!!.accessToken)
    }

    @Test
    fun login_con_correo_distinto_descarta_identidad() = runBlocking {
        sesion.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")
        respuestaDelServidor = Respuesta(
            200,
            """{"accessToken":"jwt.login.2","tokenType":"Bearer","expiresIn":900}"""
        )
        val resultado = repositorio().iniciarSesion("otro@uttt.edu.mx", "claveSegura123")

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        // Sin nombre de la cuenta anterior; solo el correo real del login.
        assertEquals(
            com.uttt.enverdelivery.app.data.session.Identidad("", "otro@uttt.edu.mx"),
            sesion.identidad()
        )
        assertEquals("jwt.login.2", almacen.guardado!!.accessToken)
    }

    @Test
    fun login_sin_identidad_previa_guarda_solo_el_correo() = runBlocking {
        respuestaDelServidor = Respuesta(
            200,
            """{"accessToken":"jwt.login.3","tokenType":"Bearer","expiresIn":900}"""
        )
        val resultado = repositorio().iniciarSesion("nuevo@uttt.edu.mx", "claveSegura123")

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertEquals(
            com.uttt.enverdelivery.app.data.session.Identidad("", "nuevo@uttt.edu.mx"),
            sesion.identidad()
        )
    }

    @Test
    fun login_401_error_honesto_sin_token() {
        respuestaDelServidor = Respuesta(401, """{"message":"unauthorized"}""")
        val resultado = runBlocking {
            repositorio().iniciarSesion("alumno@uttt.edu.mx", "malaClave12345")
        }

        assertEquals(
            "Correo o contraseña incorrectos.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
        assertNull(almacen.guardado)
        assertNull(sesion.authorizationBearer())
    }

    @Test
    fun login_500_error_de_servidor_sin_fingir_exito() {
        respuestaDelServidor = Respuesta(500, """{"message":"boom"}""")
        val resultado = runBlocking {
            repositorio().iniciarSesion("alumno@uttt.edu.mx", "claveSegura123")
        }

        val mensaje = (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        assertTrue(mensaje.contains("servidor"))
        assertNull(almacen.guardado)
    }

    @Test
    fun login_red_caida_mensaje_de_conexion() {
        val socketLibre = ServerSocket(0)
        val puertoLibre = socketLibre.localPort
        socketLibre.close()
        val apiCaida = com.uttt.enverdelivery.app.data.remote.AuthApi(
            baseUrl = "http://127.0.0.1:$puertoLibre",
            allowInsecureHttpForTests = true,
            diagnostico = { registrosDiagnostico += it }
        )
        val repo = com.uttt.enverdelivery.app.data.AuthRepositoryApi(apiCaida, sesion)

        val resultado = runBlocking { repo.iniciarSesion("alumno@uttt.edu.mx", "claveSegura123") }

        val mensaje = (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        assertTrue(mensaje.contains("No se pudo conectar"))
        assertNull(almacen.guardado)
        // Diagnóstico: etapa y tipo de excepción quedan registrados.
        assertTrue(
            registrosDiagnostico.any {
                it.contains("op=login") && it.contains("etapa=") && it.contains("fallo=")
            }
        )
    }

    @Test
    fun login_200_cuerpo_malformado_sin_token_respuesta_inesperada() {
        respuestaDelServidor = Respuesta(200, "OK") // no es JSON con accessToken
        val resultado = runBlocking {
            repositorio().iniciarSesion("alumno@uttt.edu.mx", "claveSegura123")
        }

        assertEquals(
            "Respuesta inesperada del servidor. Intenta más tarde.",
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        )
        assertNull(almacen.guardado)
    }

    @Test
    fun login_timeout_mensaje_diferenciado() {
        val servidorLento = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidorLento.createContext("/") { intercambio ->
            try {
                Thread.sleep(800)
                intercambio.close()
            } catch (_: Exception) {
                // El cliente ya abortó por timeout: cerrar es suficiente.
            }
        }
        servidorLento.start()
        try {
            val apiLenta = com.uttt.enverdelivery.app.data.remote.AuthApi(
                baseUrl = "http://127.0.0.1:${servidorLento.address.port}",
                allowInsecureHttpForTests = true,
                timeoutMs = 250,
                diagnostico = { registrosDiagnostico += it }
            )
            val repo = com.uttt.enverdelivery.app.data.AuthRepositoryApi(apiLenta, sesion)

            val resultado = runBlocking { repo.iniciarSesion("alumno@uttt.edu.mx", "claveSegura123") }

            assertEquals(
                "El servidor tardó demasiado en responder. Intenta de nuevo.",
                (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
            )
            assertTrue(registrosDiagnostico.any { it.contains("fallo=SocketTimeoutException") })
        } finally {
            servidorLento.stop(0)
        }
    }

    @Test
    fun login_tls_mensaje_diferenciado() {
        // Servidor TCP plano que responde como HTTP mientras el cliente espera
        // el apretón TLS: los datos recibidos no son TLS => fallo SSL.
        val servidorPlano = ServerSocket(0)
        val puertoPlano = servidorPlano.localPort
        val hilo = Thread {
            try {
                val socket = servidorPlano.accept()
                val buf = ByteArray(1024)
                // Espera el ClientHello del cliente antes de responder.
                socket.getInputStream().read(buf)
                socket.getOutputStream().write(
                    "HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\n\r\n".toByteArray()
                )
                socket.getOutputStream().flush()
                socket.close()
            } catch (_: Exception) {
                // El cliente pudo abortar primero; el resultado se verifica abajo.
            }
        }
        hilo.isDaemon = true
        hilo.start()
        try {
            val apiTls = com.uttt.enverdelivery.app.data.remote.AuthApi(
                baseUrl = "https://127.0.0.1:$puertoPlano",
                timeoutMs = 5_000,
                diagnostico = { registrosDiagnostico += it }
            )
            val repo = com.uttt.enverdelivery.app.data.AuthRepositoryApi(apiTls, sesion)

            val resultado = runBlocking { repo.iniciarSesion("alumno@uttt.edu.mx", "claveSegura123") }

            assertEquals(
                "No se pudo establecer una conexión segura con el servidor.",
                (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
            )
        } finally {
            servidorPlano.close()
        }
    }

    @Test
    fun diagnostico_no_contiene_datos_sensibles() = runBlocking {
        respuestaDelServidor = Respuesta(
            503,
            """{"detail":"El servicio no está disponible temporalmente."}"""
        )
        val resultado = repositorio().registrarCuenta(
            "Mateo Alarcón",
            "alumno@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertTrue("debe haber diagnóstico", registrosDiagnostico.isNotEmpty())
        for (linea in registrosDiagnostico) {
            assertFalse(linea.contains("claveSegura123"))
            assertFalse(linea.contains("alumno@uttt.edu.mx"))
            assertFalse(linea.contains("Mateo"))
            assertFalse(linea.contains("accessToken"))
            assertFalse(linea.contains("Bearer"))
            assertFalse(linea.contains("password"))
        }
    }

    // ================================================================
    // LOGOUT: POST /api/v1/auth/logout con Bearer
    // ================================================================

    @Test
    fun logout_204_envia_bearer_cuerpo_vacio_y_limpia_sesion() = runBlocking {
        // Sesión previa (como tras un login real).
        sesion.guardarSesion("jwt.salida.999", 900)
        respuestaDelServidor = Respuesta(204, "")

        val resultado = repositorio().cerrarSesion()

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        val p = peticiones.first()
        assertEquals("POST", p.metodo)
        assertEquals("/api/v1/auth/logout", p.ruta)
        assertEquals("Bearer jwt.salida.999", p.header("Authorization"))
        assertTrue("el cuerpo debe ir vacío", p.cuerpo.isEmpty())
        // Sesión local limpia tras confirmación del servidor.
        assertNull(almacen.guardado)
        assertNull(sesion.authorizationBearer())
    }

    @Test
    fun logout_204_limpia_identidad_de_la_sesion() = runBlocking {
        sesion.guardarSesion("jwt.salida.999", 900)
        sesion.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")
        respuestaDelServidor = Respuesta(204, "")

        val resultado = repositorio().cerrarSesion()

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito)
        assertNull(almacen.guardado)
        assertNull(sesion.identidad())
        assertNull(sesion.authorizationBearer())
    }

    @Test
    fun logout_500_limpia_sesion_local_y_no_afirma_confirmacion() = runBlocking {
        sesion.guardarSesion("jwt.salida.999", 900)
        respuestaDelServidor = Respuesta(500, """{"message":"error interno"}""")

        val resultado = repositorio().cerrarSesion()

        val mensaje = (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        assertTrue(mensaje.contains("No se pudo confirmar"))
        assertTrue(mensaje.contains("Se cerró la sesión en este dispositivo"))
        // Protección local SIEMPRE: el token no puede quedar vivo sin confirmación.
        assertNull(almacen.guardado)
        assertNull(sesion.authorizationBearer())
    }

    @Test
    fun logout_401_token_rechazado_limpia_sesion_local() = runBlocking {
        sesion.guardarSesion("jwt.expirado", 900)
        respuestaDelServidor = Respuesta(401, """{"message":"token inválido"}""")

        val resultado = repositorio().cerrarSesion()

        val mensaje = (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error).mensaje
        assertTrue(mensaje.contains("Se cerró la sesión en este dispositivo"))
        assertNull(almacen.guardado)
    }

    @Test
    fun logout_sin_token_no_abre_red() = runBlocking {
        val resultado = repositorio().cerrarSesion()

        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertTrue(peticiones.isEmpty())
    }

    // ================================================================
    // SEGURIDAD DEL TRANSPORTE
    // ================================================================

    @Test(expected = IllegalArgumentException::class)
    fun produccion_rechaza_url_no_https() {
        com.uttt.enverdelivery.app.data.remote.AuthApi("http://inseguro.example")
    }

    @Test
    fun produccion_acepta_url_https() {
        val api = com.uttt.enverdelivery.app.data.remote.AuthApi(
            "https://d3htt8nzgp6ksn.cloudfront.net"
        )
        // Sólo se verifica la construcción con la base HTTPS real (sin llamadas).
        assertEquals(
            "https://d3htt8nzgp6ksn.cloudfront.net/api/v1/auth/login",
            com.uttt.enverdelivery.app.data.remote.AuthApi.AUTH_BASE_URL +
                com.uttt.enverdelivery.app.data.remote.AuthApi.LOGIN_PATH
        )
        // api construido sin excepción = la URL base fue aceptada.
        assertTrue(api.baseUrlComienzaConHttps())
    }

    @Test
    fun sesion_expirada_no_viaja_en_el_siguiente_cierre() = runBlocking {
        sesion.guardarSesion("jwt.viejo", 1) // expira en 1 s
        ahora += 2_000L                        // ya pasó

        val resultado = repositorio().cerrarSesion()

        // Sin token vigente: no se abre red y se asegura el cierre local.
        assertTrue(resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
        assertTrue(peticiones.isEmpty())
        assertNull(almacen.guardado)
    }
}
