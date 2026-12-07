package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.pedido.PedidoRemotoMapper
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Mapeo de OrderDetail → PedidoSolicitante (corrección del nombre del
 * solicitante en el detalle del repartidor).
 * PedidoRemotoMapper.desdeDetalle debe propagar requesterName; el mapper
 * de repartidor debe mostrarlo y el refresco no debe borrarlo.
 */
class PedidoDetalleSolicitanteMapperTest {

    @Test
    fun desde_detalle_propaga_requester_name() {
        val p = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-1",
            status = "Publicado",
            category = "Comida",
            title = "Torta",
            cost = "30.00",
            deliveryTime = "Ahora",
            specialInstructions = "Sin cebolla",
            locationDetail = "Edificio A",
            locationAddressLabel = "Campus",
            requesterName = "Ana López"
        )
        requireNotNull(p)
        assertEquals("Ana López", p.nombreSolicitante)
        assertEquals(EtapaPedido.PUBLICADO, p.etapa)
        assertFalse(p.esDemo)
    }

    @Test
    fun desde_detalle_sin_requester_name_no_inventa() {
        val p = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-2",
            status = "En camino",
            category = "Papelería",
            title = "Cartulina",
            cost = "40.00",
            deliveryTime = "11:30",
            specialInstructions = null,
            locationDetail = null,
            locationAddressLabel = null,
            requesterName = null
        )
        requireNotNull(p)
        assertNull(p.nombreSolicitante)
        assertEquals(EtapaPedido.EN_CAMINO, p.etapa)
    }

    @Test
    fun desde_detalle_status_desconocido_devuelve_null() {
        val p = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-3",
            status = "EstadoInventado",
            category = null,
            title = null,
            cost = null,
            deliveryTime = null,
            specialInstructions = null,
            locationDetail = null,
            locationAddressLabel = null,
            requesterName = "Ana"
        )
        assertNull(p)
    }

    @Test
    fun refresco_sin_nombre_en_detalle_conserva_el_del_feed() {
        val delFeed = PedidoSolicitante(
            id = "uuid-1",
            idUsuario = "",
            categoria = "Comida",
            titulo = "Torta",
            detalles = "",
            tarifa = "30.00",
            ubicacionEntrega = "Edificio A",
            tiempoEntrega = "Ahora",
            nombreSolicitante = "Ana López",
            etapa = EtapaPedido.PUBLICADO
        )
        val detalleSinNombre = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-1",
            status = "En camino",
            category = "Comida",
            title = "Torta",
            cost = "30.00",
            deliveryTime = "Ahora",
            specialInstructions = null,
            locationDetail = "Edificio A",
            locationAddressLabel = null,
            requesterName = null
        )!!
        val merge = PedidoRemotoMapper.conservarNombreAlRefrescar(delFeed, detalleSinNombre)
        assertEquals("Ana López", merge.nombreSolicitante)
        assertEquals(EtapaPedido.EN_CAMINO, merge.etapa)
        assertNull(PedidoRemotoMapper.conservarNombreAlRefrescar(delFeed, detalleSinNombre.copy(id = "otro")).nombreSolicitante)
    }

    @Test
    fun refresco_con_nombre_en_detalle_lo_prefiere() {
        val delFeed = PedidoSolicitante(
            id = "uuid-1",
            idUsuario = "",
            categoria = "Comida",
            titulo = "Torta",
            detalles = "",
            tarifa = "30.00",
            ubicacionEntrega = "Edificio A",
            tiempoEntrega = "Ahora",
            nombreSolicitante = "Nombre viejo",
            etapa = EtapaPedido.PUBLICADO
        )
        val detalle = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-1",
            status = "En camino",
            category = "Comida",
            title = "Torta",
            cost = "30.00",
            deliveryTime = "Ahora",
            specialInstructions = null,
            locationDetail = "Edificio A",
            locationAddressLabel = null,
            requesterName = "Ana López"
        )!!
        val merge = PedidoRemotoMapper.conservarNombreAlRefrescar(delFeed, detalle)
        assertEquals("Ana López", merge.nombreSolicitante)
    }

    @Test
    fun mapper_repartidor_muestra_nombre_del_solicitante() {
        val p = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-1",
            status = "Publicado",
            category = "Comida",
            title = "Torta",
            cost = "30.00",
            deliveryTime = "Ahora",
            specialInstructions = "Sin cebolla",
            locationDetail = "Edificio A",
            locationAddressLabel = null,
            requesterName = "Ana López"
        )!!
        val r = com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper.desde(p)
        assertEquals("Ana López", r.nombreSolicitante)
    }

    @Test
    fun mapper_repartidor_sin_nombre_no_inventa_placeholder_en_modelo() {
        val p = PedidoRemotoMapper.desdeDetalle(
            id = "uuid-2",
            status = "Publicado",
            category = "Comida",
            title = "Torta",
            cost = "30.00",
            deliveryTime = "Ahora",
            specialInstructions = null,
            locationDetail = null,
            locationAddressLabel = null,
            requesterName = null
        )!!
        val r = com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper.desde(p)
        assertNull(r.nombreSolicitante)
    }

    @Test fun proyeccionConservaSoloElUltimoNombreValidoDelMismoPedido() {
        val a = checkNotNull(PedidoRemotoMapper.desdeDetalle(
            "pedido-a", "Aceptado", null, null, null, null, null, null, null, "Nombre inicial"
        ))
        val nuevo = a.copy(nombreSolicitante = "Nombre nuevo", etapa = EtapaPedido.EN_CAMINO)
        val proyectado = PedidoRepartidorMapper.conservarNombre(a, nuevo)
        assertEquals(nuevo, proyectado)
        for (ausente in listOf(null, "", " \t ")) {
            val detalle = nuevo.copy(nombreSolicitante = ausente, etapa = EtapaPedido.LLEGUE)
            val retenido = PedidoRepartidorMapper.conservarNombre(proyectado, detalle)
            assertEquals(detalle.copy(nombreSolicitante = "Nombre nuevo"), retenido)
            assertNull(PedidoRepartidorMapper.conservarNombre(proyectado, detalle.copy(id = "pedido-b")).nombreSolicitante)
            assertNull(PedidoRepartidorMapper.conservarNombre(a.copy(nombreSolicitante = " "), detalle).nombreSolicitante)
            assertEquals("Nombre nuevo", PedidoRepartidorMapper.desde(retenido).nombreSolicitante)
        }
    }
}
