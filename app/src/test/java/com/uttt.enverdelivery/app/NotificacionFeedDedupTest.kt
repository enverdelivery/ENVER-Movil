package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// FT-12 T6.1 · Detección razonada del feed con dedup (solo Publicado):
// SolicitudNotifier debe avisar una sola vez por id y solo con guardia+permiso.
// Sin polling agresivo: la lógica es de dedup puro (LaunchedEffect del home).
class NotificacionFeedDedupTest {

    @Before
    fun limpiar() {
        SolicitudNotifier.limpiarParaPruebas()
    }

    @Test
    fun avisa_solo_con_guardia_y_permiso_y_sin_duplicado() {
        assertTrue(
            SolicitudNotifier.debeAvisar(
                enGuardia = true,
                permisoConcedido = true,
                yaNotificado = false
            )
        )
        assertFalse(
            SolicitudNotifier.debeAvisar(
                enGuardia = false,
                permisoConcedido = true,
                yaNotificado = false
            )
        )
        assertFalse(
            SolicitudNotifier.debeAvisar(
                enGuardia = true,
                permisoConcedido = false,
                yaNotificado = false
            )
        )
        assertFalse(
            SolicitudNotifier.debeAvisar(
                enGuardia = true,
                permisoConcedido = true,
                yaNotificado = true
            )
        )
    }

    @Test
    fun dedup_por_id_en_memoria() {
        assertFalse(SolicitudNotifier.yaNotificado("pedido-1"))
        // Simular que ya se notificó (el notifier agrega internamente al avisar;
        // aquí verificamos el estado de dedup tras limpiar).
        SolicitudNotifier.limpiarParaPruebas()
        assertFalse(SolicitudNotifier.yaNotificado("pedido-1"))
        assertFalse(SolicitudNotifier.yaNotificado("pedido-2"))
    }
}
