package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Reglas de la sesión central: expiración respetada, limpieza fail-safe y
// encabezado Authorization. Sin Keystore (doble en memoria) ni red.
class SessionManagerTest {

    private class AlmacenFalso : TokenStorage {
        var guardado: Session? = null
        var identidad: Identidad? = null
        var limpiezas = 0
        var limpiezasSesion = 0
        override fun save(session: Session) {
            guardado = session
        }
        override fun load(): Session? = guardado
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
            identidad = Identidad(fullName, email, id)
        }
        override fun loadIdentity(): Identidad? = identidad
        override fun clearIdentity() {
            identidad = null
        }
    }

    @Test
    fun guardar_sesion_conserva_token_y_calcula_expiracion() {
        var ahora = 5_000L
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { ahora }

        manager.guardarSesion("jwt.abc", 900)

        assertEquals("jwt.abc", manager.tokenActual())
        assertEquals(5_000L + 900_000L, almacen.guardado!!.expiresAtMillis)
        assertTrue(manager.haySesion())
    }

    @Test
    fun token_vigente_justo_antes_de_expirar() {
        var ahora = 0L
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { ahora }

        manager.guardarSesion("jwt.abc", 1) // expira en 1000 ms
        ahora = 999L

        assertEquals("jwt.abc", manager.tokenActual())
    }

    @Test
    fun token_expirado_se_limpia_y_no_se_entrega() {
        var ahora = 0L
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { ahora }

        manager.guardarSesion("jwt.abc", 1) // expira en 1000 ms
        ahora = 1_000L                       // now >= expiresAt → caducado

        assertNull(manager.tokenActual())
        assertNull(almacen.guardado)
        assertFalse(manager.haySesion())
        assertEquals(0, almacen.limpiezas)
        assertEquals(1, almacen.limpiezasSesion)
    }

    @Test
    fun authorization_bearer_con_token_vigente() {
        var ahora = 0L
        val manager = SessionManager(AlmacenFalso()) { ahora }
        manager.guardarSesion("jwt.abc", 900)

        assertEquals("Bearer jwt.abc", manager.authorizationBearer())
    }

    @Test
    fun authorization_bearer_nulo_sin_sesion() {
        val manager = SessionManager(AlmacenFalso()) { 0L }

        assertNull(manager.authorizationBearer())
    }

    @Test
    fun cerrar_sesion_local_limpia_todo() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarSesion("jwt.abc", 900)

        manager.cerrarSesionLocal()

        assertNull(almacen.guardado)
        assertNull(manager.tokenActual())
        assertEquals(1, almacen.limpiezas)
    }

    @Test
    fun expiracion_negativa_o_cero_no_deja_sesion_viva() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 1_000L }

        manager.guardarSesion("jwt.abc", 0) // expira de inmediato

        assertNull(manager.tokenActual())
        assertNull(almacen.guardado)
    }

    @Test
    fun guardar_identidad_de_registro_y_lectura() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }

        manager.guardarIdentidadDeRegistro("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx")

        assertEquals(
            Identidad("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx"),
            almacen.identidad
        )
        assertEquals(Identidad("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx"), manager.identidad())
        // Sin sesión todavía: el registro no crea token.
        assertNull(almacen.guardado)
        assertNull(manager.tokenActual())
    }

    @Test
    fun guardar_identidad_conserva_uuid_de_registro() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        val uuid = "550e8400-e29b-41d4-a716-446655440000"

        manager.guardarIdentidadDeRegistro("Ana López", "ana@uttt.edu.mx", id = uuid)

        assertEquals(
            Identidad("Ana López", "ana@uttt.edu.mx", id = uuid),
            manager.identidad()
        )
        assertEquals(uuid, manager.identidad()?.id)
    }

    @Test
    fun cerrar_sesion_local_limpia_identidad_también() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarSesion("jwt.abc", 900)
        manager.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")

        manager.cerrarSesionLocal()

        assertNull(almacen.guardado)
        assertNull(almacen.identidad)
        assertNull(manager.identidad())
        assertEquals(1, almacen.limpiezas)
    }

    @Test
    fun expiracion_de_token_no_borra_identidad_para_relogin() {
        var ahora = 0L
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { ahora }
        manager.guardarSesion("jwt.abc", 1) // expira en 1000 ms
        manager.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")

        ahora = 2_000L                          // ya expiró
        manager.sesionActual()                  // limpia sólo el token

        assertNull(almacen.guardado)
        assertEquals(Identidad("Aleks", "aleks@uttt.edu.mx"), almacen.identidad)
        assertEquals(1, almacen.limpiezasSesion)
        assertEquals(0, almacen.limpiezas)
    }

    @Test
    fun login_con_correo_distinto_descarta_identidad_de_otra_cuenta() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")

        manager.guardarSesionDeLogin("jwt.abc", 900, "otro@uttt.edu.mx")

        // Se descarta el nombre de la cuenta anterior; queda SOLO el correo
        // real del login (sin fullName inventado).
        assertEquals(Identidad("", "otro@uttt.edu.mx"), almacen.identidad)
        assertEquals("jwt.abc", manager.tokenActual())
    }

    @Test
    fun login_con_correo_igual_conserva_identidad_del_registro() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarIdentidadDeRegistro("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx")

        manager.guardarSesionDeLogin("jwt.abc", 900, "aleks@uttt.edu.mx")

        assertEquals(
            Identidad("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx"),
            almacen.identidad
        )
        assertEquals("jwt.abc", manager.tokenActual())
    }

    @Test
    fun login_sin_identidad_previa_guarda_solo_el_correo_del_login() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }

        manager.guardarSesionDeLogin("jwt.abc", 900, "aleks@uttt.edu.mx")

        assertEquals(Identidad("", "aleks@uttt.edu.mx"), almacen.identidad)
        assertEquals("jwt.abc", manager.tokenActual())
    }
    @Test
    fun login_con_el_mismo_correo_en_mayusculas_conserva_identidad() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")

        manager.guardarSesionDeLogin("jwt.abc", 900, "  ALEKS@UTTT.EDU.MX ")

        assertEquals(Identidad("Aleks", "aleks@uttt.edu.mx"), almacen.identidad)
        assertEquals("jwt.abc", manager.tokenActual())
    }

    @Test
    fun sesion_e_identidad_sobreviven_a_un_nuevo_gestor_tras_reinicio() {
        val almacen = AlmacenFalso()
        SessionManager(almacen) { 0L }.apply {
            guardarSesion("jwt.abc", 900)
            guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")
        }

        val trasReinicio = SessionManager(almacen) { 0L }

        assertEquals(Identidad("Aleks", "aleks@uttt.edu.mx"), trasReinicio.identidad())
        assertEquals("jwt.abc", trasReinicio.tokenActual())
    }

    @Test
    fun hidratar_desde_perfil_completa_nombre_tras_relogin() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        val contexto = manager.guardarSesionDeLogin("jwt.abc", 900, "ana@uttt.edu.mx")!!

        val ok = manager.hidratarDesdePerfil(
            contexto,
            fullName = "Ana López",
            email = "ana@uttt.edu.mx",
            id = "550e8400-e29b-41d4-a716-446655440000"
        )

        assertTrue(ok)
        assertEquals(
            Identidad("Ana López", "ana@uttt.edu.mx", "550e8400-e29b-41d4-a716-446655440000"),
            manager.identidad()
        )
    }

    @Test
    fun hidratar_desde_perfil_no_mezcla_cuentas_distintas() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarIdentidadDeRegistro("Aleks", "aleks@uttt.edu.mx")
        val contexto = manager.guardarSesionDeLogin("jwt.abc", 900, "otro@uttt.edu.mx")!!
        // Identidad ya se descartó por correo distinto en el login.
        manager.guardarIdentidadDeRegistro("Otro", "otro@uttt.edu.mx")

        val ok = manager.hidratarDesdePerfil(
            contexto,
            fullName = "Ana López",
            email = "ana@uttt.edu.mx", // perfil de otra cuenta
            id = "550e8400-e29b-41d4-a716-446655440000"
        )

        assertFalse("no debe hidratar identidad de otra cuenta", ok)
        assertEquals(
            Identidad("Otro", "otro@uttt.edu.mx"),
            manager.identidad()
        )
    }

    @Test
    fun hidratar_desde_perfil_sin_sesion_no_deja_identidad_huerfana() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        manager.guardarSesion("fixture-a", 900)
        val contexto = manager.capturarOperacion()!!
        manager.cerrarSesionLocal()

        val ok = manager.hidratarDesdePerfil(
            contexto,
            fullName = "Ana López",
            email = "ana@uttt.edu.mx",
            id = "550e8400-e29b-41d4-a716-446655440000"
        )

        assertFalse(ok)
        assertNull(manager.identidad())
        assertNull(manager.tokenActual())
    }

    @Test
    fun hidratar_desde_perfil_ignora_nombre_vacio() {
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { 0L }
        val contexto = manager.guardarSesionDeLogin("jwt.abc", 900, "ana@uttt.edu.mx")!!

        val ok = manager.hidratarDesdePerfil(
            contexto,
            fullName = "   ",
            email = "ana@uttt.edu.mx",
            id = "550e8400-e29b-41d4-a716-446655440000"
        )

        assertFalse(ok)
        assertEquals(Identidad("", "ana@uttt.edu.mx"), manager.identidad())
    }

    @Test
    fun uuid_local_no_acredita_perfil_y_uuid_autenticado_no_se_puede_sustituir() {
        val manager = SessionManager(AlmacenFalso()) { 0L }
        val id = "550e8400-e29b-41d4-a716-446655440000"
        manager.guardarIdentidadDeRegistro("Persona A", "a@uttt.edu.mx", id)
        val contexto = manager.guardarSesionDeLogin("fixture-a", 900, "a@uttt.edu.mx")!!
        assertNull(contexto.perfilId)
        assertNull(manager.capturarOperacion(requierePerfil = true))
        for (invalido in listOf(null, "1-1-1-1-1", "00000000-0000-0000-0000-000000000000")) {
            assertNull(manager.vincularPerfilAutenticado(contexto, invalido))
        }
        val verificado = manager.vincularPerfilAutenticado(contexto, id)!!
        assertEquals(UUID.fromString(id), verificado.perfilId)
        assertTrue(manager.esVigente(verificado))
        assertEquals(verificado.perfilId, manager.capturarOperacion(requierePerfil = true)?.perfilId)
        assertNull(manager.vincularPerfilAutenticado(contexto, "550e8400-e29b-41d4-a716-446655440001"))
        assertFalse(verificado.toString().contains(id))
        assertFalse(verificado.toString().contains("fixture-a"))
    }

    @Test
    fun relogin_misma_cuenta_y_mismo_token_invalida_contexto_anterior() {
        val manager = SessionManager(AlmacenFalso()) { 0L }
        val id = "550e8400-e29b-41d4-a716-446655440000"
        val anterior = manager.guardarSesionDeLogin("fixture-a", 900, "a@uttt.edu.mx")!!
        val nuevo = manager.guardarSesionDeLogin("fixture-a", 900, "a@uttt.edu.mx")!!
        assertNull(manager.despacharSiVigente(anterior) { error("no debe despachar") })
        assertFalse(manager.hidratarDesdePerfil(anterior, "Dato anterior", "a@uttt.edu.mx", id))
        assertFalse(manager.invalidarPorHttp(anterior, 401))
        assertFalse(manager.cerrarSesionLocal(anterior))
        assertEquals("fixture-a", manager.despacharSiVigente(nuevo) { it })
        assertTrue(manager.hidratarDesdePerfil(nuevo, "Persona A", "a@uttt.edu.mx", id))
    }

    @Test
    fun al_expirar_se_descarta_resultado_sin_borrar_identidad_ni_usar_token() {
        var ahora = 0L
        val almacen = AlmacenFalso()
        val manager = SessionManager(almacen) { ahora }
        val contexto = manager.guardarSesionDeLogin("fixture-a", 1, "a@uttt.edu.mx")!!
        assertEquals("fixture-a", manager.despacharSiVigente(contexto) { it })
        ahora = 1_000L
        assertFalse(manager.aplicarSiVigente(contexto) { error("no debe aplicar") })
        assertNull(manager.despacharSiVigente(contexto) { error("no debe despachar") })
        assertFalse(manager.invalidarPorHttp(contexto, 401))
        assertEquals(1, almacen.limpiezasSesion)
        assertEquals(0, almacen.limpiezas)
        assertEquals(Identidad("", "a@uttt.edu.mx"), manager.identidad())
    }
}
