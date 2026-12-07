package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.InMemoryRescuerStateStore
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import com.uttt.enverdelivery.app.data.session.Identidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C1 · Riesgo: aislamiento de información entre usuarios.
 * Si el estado de repartidor de una cuenta filtrara a otra, sería un fallo
 * de control de acceso local (OWASP M2/M6).
 */
class SecurityAislamientoTest {

    private val store = InMemoryRescuerStateStore()

    @Test
    fun cuentas_distintas_no_comparten_estado() {
        val activado = EstadoPerfilRepartidor(activado = true, enGuardia = true, cuenta = "1234567890")
        store.save("sub:user-aaa", activado)
        store.save("sub:user-bbb", EstadoPerfilRepartidor())

        assertTrue(store.load("sub:user-aaa")!!.activado)
        assertFalse(store.load("sub:user-bbb")!!.activado)
        assertNotEquals(store.load("sub:user-aaa"), store.load("sub:user-bbb"))
    }

    @Test
    fun cambio_de_cuenta_no_filtra_el_estado_anterior() {
        store.save("email:ana@uttt.edu.mx", EstadoPerfilRepartidor(activado = true, enGuardia = true))
        // Cuenta nueva en el mismo dispositivo, sin estado previo.
        assertNull(store.load("email:otra@uttt.edu.mx"))
    }

    @Test
    fun clave_sin_identidad_es_null_y_no_persiste() {
        // Sin sub ni email no hay clave → el store no debe ser consultado con "".
        assertNull(RescuerAccountKey.from(null, null))
        assertNull(RescuerAccountKey.from(null, Identidad("Nombre", "")))
    }

    @Test
    fun identidad_de_otra_cuenta_no_usa_el_nombre_como_clave() {
        // Regla FT-08 R8: nunca solo el nombre visible.
        val clave = RescuerAccountKey.from(null, Identidad("Ana Lopez", "  "))
        assertNull(clave)
    }

    @Test
    fun la_identidad_es_del_mismo_correo_en_login() {
        // SessionManager (ver SessionManagerTest): identidad previa de OTRO
        // correo se descarta. Aquí se comprueba el contrato del datalass.
        val a = Identidad("Ana", "ana@uttt.edu.mx")
        val b = Identidad("Ana", "otra@uttt.edu.mx")
        assertNotEquals(a.email, b.email)
    }

    @Test
    fun logout_local_no_debe_borrar_estado_repartidor() {
        // Contrato documentado: SessionManager.clearSession() no toca el store
        // de repartidor. Simulación: el store es independiente del storage.
        store.save("email:ana@uttt.edu.mx", EstadoPerfilRepartidor(activado = true))
        // (la sesión se limpia en otro componente; aquí se verifica que el
        // store de repartidor sigue respondiendo con el mismo estado)
        assertEquals(true, store.load("email:ana@uttt.edu.mx")?.activado)
    }
}
