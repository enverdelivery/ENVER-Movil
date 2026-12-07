package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * FT-09 T-C1 · Riesgos: protección/persistencia del token y logout correcto
 * (OWASP M4 / A07). Usa el mismo doble en memoria que los tests existentes.
 */
class SecuritySesionTest {

    private class AlmacenFalso : TokenStorage {
        var session: Session? = null
        var identidad: Identidad? = null
        var clearSessionLlamado = 0
        var clearLlamado = 0
        override fun save(session: Session) { this.session = session }
        override fun load(): Session? = session
        override fun clearSession() { session = null; clearSessionLlamado++ }
        override fun clear() { session = null; identidad = null; clearLlamado++ }
        override fun saveIdentity(fullName: String, email: String, id: String) { identidad = Identidad(fullName, email, id) }
        override fun loadIdentity(): Identidad? = identidad
        override fun clearIdentity() { identidad = null }
    }

    private lateinit var almacen: AlmacenFalso
    private lateinit var sesion: SessionManager
    private var ahora = 1_000_000L

    @Before
    fun preparar() {
        almacen = AlmacenFalso()
        ahora = 1_000_000L
        sesion = SessionManager(almacen) { ahora }
    }

    @Test
    fun token_expirado_no_se_devuelve_y_se_limpia() {
        sesion.guardarSesion("token-secreto", expiraEnSegundos = 900)
        assertNotNull(sesion.tokenActual())
        ahora += 901_000L
        assertNull(sesion.tokenActual())
        assertNull(almacen.session)
    }

    @Test
    fun logout_limpia_token_e_identidad() {
        sesion.guardarIdentidadDeRegistro("Ana Lopez", "ana@uttt.edu.mx")
        sesion.guardarSesion("token-secreto", 900)
        sesion.cerrarSesionLocal()
        assertNull(sesion.tokenActual())
        assertNull(sesion.identidad())
        assertEquals(1, almacen.clearLlamado)
    }

    @Test
    fun token_en_bearer_incluye_solo_el_esquema_esperado() {
        sesion.guardarSesion("abc123", 900)
        assertEquals("Bearer abc123", sesion.authorizationBearer())
    }

    @Test
    fun sin_sesion_no_hay_bearer() {
        assertNull(sesion.authorizationBearer())
        assertFalse(sesion.haySesion())
    }

    @Test
    fun login_con_correo_distinto_descarta_identidad_previa() {
        sesion.guardarIdentidadDeRegistro("Ana Lopez", "ana@uttt.edu.mx")
        sesion.guardarSesionDeLogin("tok", 900, "otra@uttt.edu.mx")
        val identidad = sesion.identidad()
        assertNotNull(identidad)
        assertEquals("otra@uttt.edu.mx", identidad!!.email)
        // Nunca conserva el nombre de otra cuenta.
        assertEquals("", identidad.fullName)
    }

    @Test
    fun sesion_expirada_marca_isExpired() {
        val s = Session("t", expiresAtMillis = 2_000L)
        assertFalse(s.isExpired(1_999L))
        assertTrue(s.isExpired(2_000L))
    }

    @Test
    fun solo_401_protegido_vigente_activa_limpieza_local() {
        val contexto = sesion.guardarSesionDeLogin("fixture-a", 900, "a@uttt.edu.mx")!!
        assertFalse(sesion.invalidarPorHttp(contexto, null))
        assertFalse(sesion.invalidarPorHttp(contexto, 403))
        assertTrue(sesion.esVigente(contexto))
        assertEquals(0, almacen.clearLlamado)
        assertTrue(sesion.invalidarPorHttp(contexto, 401))
        assertFalse(sesion.invalidarPorHttp(contexto, 401))
        assertFalse(sesion.esVigente(contexto))
        assertNull(sesion.identidad())
        assertNull(sesion.tokenActual())
        assertEquals(1, almacen.clearLlamado)
    }

    @Test
    fun despacho_de_a_en_vuelo_no_publica_ni_limpia_b_al_responder() {
        val a = sesion.guardarSesionDeLogin("fixture-a", 900, "a@uttt.edu.mx")!!
        val entro = CountDownLatch(1)
        val responder = CountDownLatch(1)
        val hilo = Executors.newSingleThreadExecutor()
        try {
            val resultado = hilo.submit<Int?> {
                val status = sesion.despacharSiVigente(a) { token ->
                    assertEquals("fixture-a", token)
                    entro.countDown()
                    assertTrue(responder.await(5, TimeUnit.SECONDS))
                    401
                }
                assertFalse(sesion.invalidarPorHttp(a, status))
                assertFalse(sesion.cerrarSesionLocal(a))
                assertFalse(sesion.aplicarSiVigente(a) { error("no debe publicar A en B") })
                assertFalse(sesion.hidratarDesdePerfil(
                    a, "Persona A", "a@uttt.edu.mx", "550e8400-e29b-41d4-a716-446655440000"
                ))
                status
            }
            assertTrue(entro.await(5, TimeUnit.SECONDS))
            sesion.cerrarSesionLocal()
            val b = sesion.guardarSesionDeLogin("fixture-b", 900, "b@uttt.edu.mx")!!
            responder.countDown()
            assertEquals(401, resultado.get(5, TimeUnit.SECONDS))
            assertEquals("fixture-b", sesion.despacharSiVigente(b) { it })
            assertEquals(Identidad("", "b@uttt.edu.mx"), sesion.identidad())
            assertEquals(1, almacen.clearLlamado)
        } finally {
            responder.countDown()
            hilo.shutdownNow()
        }
    }
}
