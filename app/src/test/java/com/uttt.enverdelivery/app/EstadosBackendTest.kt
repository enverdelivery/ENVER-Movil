package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.EstadosBackend
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// FT-12 T2.2 · Mapeo central de los 7 estados oficiales del backend
// (guía §4) a EtapaPedido y viceversa. Estado desconocido → null (no se
// inventa). Etapas internas sin equivalente no se envían al backend.
class EstadosBackendTest {

    @Test
    fun los_siete_estados_oficiales_mapean_a_etapas() {
        assertEquals(EtapaPedido.PUBLICADO, EstadosBackend.aEtapa("Publicado"))
        assertEquals(EtapaPedido.ACEPTADO, EstadosBackend.aEtapa("Aceptado"))
        assertEquals(EtapaPedido.EN_CAMINO, EstadosBackend.aEtapa("En camino"))
        assertEquals(EtapaPedido.LLEGUE, EstadosBackend.aEtapa("Llegué"))
        assertEquals(
            EtapaPedido.ESPERANDO_CONFIRMACION,
            EstadosBackend.aEtapa("Esperando confirmación")
        )
        assertEquals(EtapaPedido.COMPLETADO, EstadosBackend.aEtapa("Completado"))
        assertEquals(EtapaPedido.CANCELADO, EstadosBackend.aEtapa("Cancelado"))
    }

    @Test
    fun estado_desconocido_o_null_no_inventa_etapa() {
        assertNull(EstadosBackend.aEtapa("CONSIGUIENDO"))
        assertNull(EstadosBackend.aEtapa("PRODUCTO_CONSEGUIDO"))
        assertNull(EstadosBackend.aEtapa("ENTREGA_PENDIENTE"))
        assertNull(EstadosBackend.aEtapa("PUBLISHED"))
        assertNull(EstadosBackend.aEtapa(""))
        assertNull(EstadosBackend.aEtapa(null))
        assertNull(EstadosBackend.aEtapa("publicado"))
    }

    @Test
    fun inverso_mapea_las_siete_etapas_oficiales() {
        assertEquals("Publicado", EstadosBackend.aBackend(EtapaPedido.PUBLICADO))
        assertEquals("Aceptado", EstadosBackend.aBackend(EtapaPedido.ACEPTADO))
        assertEquals("En camino", EstadosBackend.aBackend(EtapaPedido.EN_CAMINO))
        assertEquals("Llegué", EstadosBackend.aBackend(EtapaPedido.LLEGUE))
        assertEquals(
            "Esperando confirmación",
            EstadosBackend.aBackend(EtapaPedido.ESPERANDO_CONFIRMACION)
        )
        assertEquals("Completado", EstadosBackend.aBackend(EtapaPedido.COMPLETADO))
        assertEquals("Cancelado", EstadosBackend.aBackend(EtapaPedido.CANCELADO))
    }

    @Test
    fun etapas_internas_no_producen_estado_backend() {
        // D4: jamás se envían al backend estos valores internos.
        assertNull(EstadosBackend.aBackend(EtapaPedido.CONSIGUIENDO))
        assertNull(EstadosBackend.aBackend(EtapaPedido.PRODUCTO_CONSEGUIDO))
        assertNull(EstadosBackend.aBackend(EtapaPedido.ENTREGA_PENDIENTE))
    }

    @Test
    fun redondo_oficial_ida_y_vuelta_conserva_valor() {
        for (etapa in listOf(
            EtapaPedido.PUBLICADO,
            EtapaPedido.ACEPTADO,
            EtapaPedido.EN_CAMINO,
            EtapaPedido.LLEGUE,
            EtapaPedido.ESPERANDO_CONFIRMACION,
            EtapaPedido.COMPLETADO,
            EtapaPedido.CANCELADO
        )) {
            val backend = EstadosBackend.aBackend(etapa)!!
            assertEquals(etapa, EstadosBackend.aEtapa(backend))
            assertTrue(EstadosBackend.esOficial(backend))
        }
    }

    @Test
    fun es_oficial_rechaza_valores_no_oficiales() {
        assertTrue(EstadosBackend.esOficial("Publicado"))
        assertFalse(EstadosBackend.esOficial("En curso"))
        assertFalse(EstadosBackend.esOficial(null))
        assertFalse(EstadosBackend.esOficial("CONSIGUIENDO"))
    }
}
