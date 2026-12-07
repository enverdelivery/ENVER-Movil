package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.rescuer.ElegibilidadAceptar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Gate de accept §23 (P0 2026-12-04): decisión pura sin UI.
 * Cubre el bug de mensaje duplicado y el bloqueo con elegibilidad null.
 */
class ElegibilidadAceptarTest {

    @Test
    fun doble_toque_solo_obtiene_un_ticket_y_el_anterior_no_libera_el_nuevo() {
        val guard = ElegibilidadAceptar.Guard()
        val primera = checkNotNull(guard.adquirir())
        assertNull(guard.adquirir())
        guard.invalidar()
        val segunda = checkNotNull(guard.adquirir())
        guard.liberar(primera)
        assertFalse(guard.vigente(primera))
        assertTrue(guard.vigente(segunda))
        assertNull(guard.adquirir())
        guard.liberar(segunda)
        assertNotNull(guard.adquirir())
    }

    @Test
    fun true_previo_solo_permite_iniciar_una_nueva_consulta() {
        assertEquals(
            ElegibilidadAceptar.Decision.Reconsultar,
            ElegibilidadAceptar.decidir(rescuerEnabled = true, esDemo = false)
        )
        assertTrue(ElegibilidadAceptar.botonHabilitado(true, esDemo = false))
        assertNull(ElegibilidadAceptar.mensajeElegibilidad(true, esDemo = false))
    }

    @Test
    fun false_deshabilita_boton_y_muestra_un_solo_mensaje() {
        assertEquals(
            ElegibilidadAceptar.Decision.Deshabilitado,
            ElegibilidadAceptar.decidir(rescuerEnabled = false, esDemo = false)
        )
        assertFalse(ElegibilidadAceptar.botonHabilitado(false, esDemo = false))
        val msg = ElegibilidadAceptar.mensajeElegibilidad(false, esDemo = false)
        assertNotNull(msg)
        assertTrue(msg!!.contains("no está habilitada"))
    }

    @Test
    fun null_reconsulta_sin_aceptar_localmente() {
        assertEquals(
            ElegibilidadAceptar.Decision.Reconsultar,
            ElegibilidadAceptar.decidir(rescuerEnabled = null, esDemo = false)
        )
        // Botón habilitado para poder reconsultar (no confundir con false).
        assertTrue(ElegibilidadAceptar.botonHabilitado(null, esDemo = false))
        val msg = ElegibilidadAceptar.mensajeElegibilidad(null, esDemo = false)
        assertNotNull(msg)
        assertTrue(msg!!.contains("No se pudo confirmar"))
        assertFalse(msg.contains("no está habilitada"))
    }

    @Test
    fun demo_acepta_sin_elegibilidad() {
        assertEquals(
            ElegibilidadAceptar.Decision.Aceptar,
            ElegibilidadAceptar.decidir(rescuerEnabled = null, esDemo = true)
        )
        assertTrue(ElegibilidadAceptar.botonHabilitado(null, esDemo = true))
        assertNull(ElegibilidadAceptar.mensajeElegibilidad(null, esDemo = true))
        assertNull(ElegibilidadAceptar.mensajeElegibilidad(false, esDemo = true))
    }

    @Test
    fun mensaje_estatico_no_se_duplica_en_operacion() {
        val estatico = ElegibilidadAceptar.mensajeElegibilidad(null, esDemo = false)!!
        // mismo texto → no se renderiza dos veces
        assertNull(
            ElegibilidadAceptar.mensajeOperacionVisible(estatico, null, esDemo = false)
        )
        // error HTTP distinto (p. ej. 403 del backend) → sí se muestra
        val http = "Tu cuenta todavía no está habilitada para aceptar pedidos."
        assertEquals(
            http,
            ElegibilidadAceptar.mensajeOperacionVisible(http, null, esDemo = false)
        )
        // sin elegibilidad estática (true) → mensaje de operación pasa tal cual
        assertEquals(
            http,
            ElegibilidadAceptar.mensajeOperacionVisible(http, true, esDemo = false)
        )
    }

    @Test
    fun mensajes_de_elegibilidad_son_distintos_false_vs_null() {
        val falso = ElegibilidadAceptar.mensajeElegibilidad(false, esDemo = false)!!
        val desconocido = ElegibilidadAceptar.mensajeElegibilidad(null, esDemo = false)!!
        assertTrue(falso != desconocido)
    }
}
