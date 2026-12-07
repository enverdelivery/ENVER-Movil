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

// FT-12 T1 (D1) · Registro con teléfono obligatorio en Android (guía §7.1): 10 dígitos
// locales → E.164 +52<número>; valores "+" ya formados se respetan; sin
// teléfono se OMITE la propiedad (nunca "phone": null); teléfono
// normalizable inválido se rechaza ANTES de abrir red.
class AuthRegistroTelefonoTest {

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
    private var respuestaDelServidor: Respuesta = Respuesta(201, "{}")

    @Before
    fun configurar() {
        peticiones.clear()
        respuestaDelServidor = Respuesta(201, "{}")
        almacen = AlmacenFalso()
        sesion = com.uttt.enverdelivery.app.data.session.SessionManager(almacen)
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

    private fun repositorio() = com.uttt.enverdelivery.app.data.AuthRepositoryApi(
        com.uttt.enverdelivery.app.data.remote.AuthApi(
            baseUrl = "http://127.0.0.1:${servidor.address.port}",
            allowInsecureHttpForTests = true
        ),
        sesion
    )

    @Test
    fun telefono_diez_digitos_se_envia_como_e164() = runBlocking {
        respuestaDelServidor = Respuesta(
            201,
            """{"id":"5226755b-6038-403a-af48-90b371e64056",
                "fullName":"Ana Ejemplo","email":"ana@uttt.edu.mx"}"""
        )
        val resultado = repositorio().registrarCuenta(
            "Ana Ejemplo",
            "ana@uttt.edu.mx",
            "claveSegura123",
            telefono = "5512345678"
        )
        assertTrue(
            resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito
        )
        val p = peticiones.single()
        assertEquals("/api/v1/auth/register", p.ruta)
        assertEquals(
            """{"fullName":"Ana Ejemplo","email":"ana@uttt.edu.mx",""" +
                """"password":"claveSegura123","phone":"+525512345678"}""",
            p.cuerpo
        )
    }

    @Test
    fun telefono_ausente_o_en_blanco_es_obligatorio_y_no_abre_red() = runBlocking {
        for (entrada in listOf(null, "", "   ", "\t\n")) {
            val resultado = repositorio().registrarCuenta(
                "Ana Ejemplo",
                "ana@uttt.edu.mx",
                "claveSegura123",
                telefono = entrada
            )
            val error = resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error
            assertEquals("El teléfono es obligatorio para crear tu cuenta.", error.mensaje)
        }
        assertTrue("no debe haber peticiones", peticiones.isEmpty())
    }

    @Test
    fun el_cuerpo_de_registro_contiene_exactamente_los_cuatro_campos_del_contrato() = runBlocking {
        respuestaDelServidor = Respuesta(
            201,
            """{"id":"5226755b-6038-403a-af48-90b371e64056",
                "fullName":"Ana Ejemplo","email":"ana@uttt.edu.mx"}"""
        )
        repositorio().registrarCuenta("Ana Ejemplo", "ana@uttt.edu.mx", "claveSegura123", "55 1234-5678")
        val cuerpo = peticiones.single().cuerpo
        assertEquals(
            listOf("fullName", "email", "password", "phone"),
            Regex("\"([A-Za-z]+)\":").findAll(cuerpo).map { it.groupValues[1] }.toList()
        )
        assertFalse(cuerpo.contains("\"name\""))
        assertFalse(cuerpo.contains("null"))
    }

    @Test
    fun telefono_e164_con_mas_se_respeta_tal_cual() = runBlocking {
        val resultado = repositorio().registrarCuenta(
            "Ana Ejemplo",
            "ana@uttt.edu.mx",
            "claveSegura123",
            telefono = "+5215512345678"
        )
        assertTrue(
            resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Exito
        )
        assertTrue(
            peticiones.single().cuerpo.contains("\"phone\":\"+5215512345678\"")
        )
    }

    @Test
    fun telefono_invalido_no_abre_red() = runBlocking {
        val resultado = repositorio().registrarCuenta(
            "Ana Ejemplo",
            "ana@uttt.edu.mx",
            "claveSegura123",
            telefono = "12345"
        )
        assertTrue(
            resultado is com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error
        )
        assertTrue(
            (resultado as com.uttt.enverdelivery.app.data.ResultadoAutenticacion.Error)
                .mensaje.contains("teléfono")
        )
        assertTrue("no debe haber peticiones", peticiones.isEmpty())
    }
}
