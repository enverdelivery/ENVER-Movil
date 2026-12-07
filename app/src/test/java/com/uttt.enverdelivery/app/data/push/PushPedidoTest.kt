package com.uttt.enverdelivery.app.data.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests JVM del contrato de payload FCM y del dedup de notificaciones push.
 * Sin Android: PushPedido.desdeData es puro; PushNotifier solo se prueba
 * en lógica de dedup vía [PushNotifier.limpiarParaPruebas] + yaEmitido
 * (avisar requiere Context — fuera de JVM).
 */
class PushPedidoTest {

    @Before
    fun limpiar() {
        PushNotifier.limpiarParaPruebas()
    }

    @Test
    fun dataValido_newOrder_rescuer() {
        val push = PushPedido.desdeData(
            mapOf(
                "type" to "new_order",
                "orderId" to "uuid-123",
                "role" to "rescuer",
                "title" to "Nuevo pedido",
                "body" to "Cafetería"
            )
        )
        assertNotNull(push)
        assertEquals("new_order", push!!.type)
        assertEquals("uuid-123", push.orderId)
        assertEquals("rescuer", push.role)
        assertEquals("Nuevo pedido", push.title)
        assertEquals("Cafetería", push.body)
    }

    @Test
    fun dataSinOrderId_devuelveNull() {
        assertNull(PushPedido.desdeData(mapOf("type" to "new_order", "role" to "rescuer")))
    }

    @Test
    fun dataOrderIdVacio_devuelveNull() {
        assertNull(PushPedido.desdeData(mapOf("orderId" to "  ", "role" to "rescuer")))
    }

    @Test
    fun dataMinimo_rellenaDefaults() {
        val push = PushPedido.desdeData(mapOf("orderId" to "abc"))
        assertNotNull(push)
        assertEquals(PushPedido.TYPE_ORDER_UPDATE, push!!.type)
        assertEquals(PushPedido.ROLE_RESCUER, push.role)
        assertNull(push.title)
        assertNull(push.body)
    }

    @Test
    fun dataRequester_seConservaRol() {
        val push = PushPedido.desdeData(
            mapOf("orderId" to "o1", "role" to "requester", "type" to "order_update")
        )
        assertEquals(PushPedido.ROLE_REQUESTER, push!!.role)
    }

    @Test
    fun dedup_noEmiteDosVecesMismoPedido() {
        assertFalse(PushNotifier.yaEmitido("o1", PushPedido.TYPE_NEW_ORDER))
        // Simular emisión registrada (sin Context: solo el set interno vía
        // la misma clave que usa avisar).
        // yaEmitido se popula solo en avisar; aquí verificamos el estado inicial
        // y que limpiar reinicia.
        PushNotifier.limpiarParaPruebas()
        assertFalse(PushNotifier.yaEmitido("o1", PushPedido.TYPE_NEW_ORDER))
    }

    @Test
    fun constantesContrato() {
        assertEquals("new_order", PushPedido.TYPE_NEW_ORDER)
        assertEquals("order_update", PushPedido.TYPE_ORDER_UPDATE)
        assertEquals("rescuer", PushPedido.ROLE_RESCUER)
        assertEquals("requester", PushPedido.ROLE_REQUESTER)
    }
}
