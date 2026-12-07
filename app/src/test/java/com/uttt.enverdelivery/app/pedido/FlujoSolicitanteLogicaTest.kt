package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.pedido.CategoriasReporte
import com.uttt.enverdelivery.app.data.pedido.DatosBancarios
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.EtiquetasCalificacion
import com.uttt.enverdelivery.app.data.pedido.LogicaPago
import com.uttt.enverdelivery.app.data.pedido.LogicaRecepcion
import com.uttt.enverdelivery.app.data.pedido.ProgresoEtapas
import com.uttt.enverdelivery.app.data.pedido.RolTransicion
import com.uttt.enverdelivery.app.data.pedido.TransicionesPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgresoEtapasIntermedioTest {
    @Test
    fun progreso_aceptado_es_uno() {
        assertEquals(1, ProgresoEtapas.indice(EtapaPedido.ACEPTADO))
    }

    @Test
    fun progreso_producto_conseguido_es_dos() {
        assertEquals(2, ProgresoEtapas.indice(EtapaPedido.PRODUCTO_CONSEGUIDO))
    }

    @Test
    fun progreso_en_camino_es_tres() {
        assertEquals(3, ProgresoEtapas.indice(EtapaPedido.EN_CAMINO))
    }

    @Test
    fun progreso_llegue_es_cuatro() {
        assertEquals(4, ProgresoEtapas.indice(EtapaPedido.LLEGUE))
    }

    @Test
    fun progreso_esperando_confirmacion_es_cuatro() {
        assertEquals(4, ProgresoEtapas.indice(EtapaPedido.ESPERANDO_CONFIRMACION))
    }

    @Test
    fun progreso_entrega_pendiente_es_cuatro() {
        assertEquals(4, ProgresoEtapas.indice(EtapaPedido.ENTREGA_PENDIENTE))
    }
}

class TransicionEntregaPendienteTest {
    @Test
    fun repartidor_puede_marcar_entrega_pendiente_desde_en_camino() {
        assertEquals(
            com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Permitida,
            TransicionesPedido.valida(
                EtapaPedido.EN_CAMINO,
                EtapaPedido.ENTREGA_PENDIENTE,
                RolTransicion.REPARTIDOR
            )
        )
    }

    @Test
    fun solicitante_no_puede_avanzar_etapa_a_entrega_pendiente() {
        assertTrue(
            TransicionesPedido.valida(
                EtapaPedido.EN_CAMINO,
                EtapaPedido.ENTREGA_PENDIENTE,
                RolTransicion.SOLICITANTE
            ) is com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Bloqueada
        )
    }

    @Test
    fun repartidor_puede_marcar_llegue_desde_en_camino() {
        assertEquals(
            com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.EN_CAMINO, EtapaPedido.LLEGUE, RolTransicion.REPARTIDOR)
        )
    }
}

class LogicaRecepcionTest {
    @Test
    fun puede_confirmar_solo_en_entrega_pendiente() {
        assertTrue(LogicaRecepcion.puedeConfirmar(EtapaPedido.ENTREGA_PENDIENTE))
    }

    @Test
    fun no_puede_confirmar_en_en_camino() {
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.EN_CAMINO))
        assertNotNull(LogicaRecepcion.motivoNoDisponible(EtapaPedido.EN_CAMINO))
    }

    @Test
    fun no_puede_confirmar_completado() {
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.COMPLETADO))
        assertNotNull(LogicaRecepcion.motivoNoDisponible(EtapaPedido.COMPLETADO))
    }

    @Test
    fun sin_motivo_cuando_si_puede_confirmar() {
        assertNull(LogicaRecepcion.motivoNoDisponible(EtapaPedido.ENTREGA_PENDIENTE))
    }
}

class LogicaPagoTest {
    @Test
    fun sin_datos_no_hay_transferencia() {
        assertFalse(LogicaPago.puedeUsarTransferencia(null))
    }

    @Test
    fun clabe_en_blanco_no_hay_transferencia() {
        assertFalse(
            LogicaPago.puedeUsarTransferencia(DatosBancarios(titular = "Compañero Demo", clabe = "  "))
        )
    }

    @Test
    fun clabe_presente_habilita_transferencia() {
        assertTrue(
            LogicaPago.puedeUsarTransferencia(
                DatosBancarios(titular = "Compañero Demo", clabe = "012345678901234567")
            )
        )
    }
}

class TextosFrameTest {
    @Test
    fun calificacion_tiene_cinco_meritos_del_frame() {
        assertEquals(5, EtiquetasCalificacion.OPCIONES.size)
        assertTrue(EtiquetasCalificacion.OPCIONES.contains("Salvó mi examen 🔥"))
        assertEquals(EtiquetasCalificacion.OPCIONES.size, EtiquetasCalificacion.OPCIONES.toSet().size)
    }

    @Test
    fun reporte_tiene_seis_categorias_del_frame() {
        assertEquals(6, CategoriasReporte.OPCIONES.size)
        assertTrue(CategoriasReporte.OPCIONES.contains("Otro motivo"))
        assertEquals(CategoriasReporte.OPCIONES.size, CategoriasReporte.OPCIONES.toSet().size)
    }

    @Test
    fun motivo_de_alta_prioridad_es_categoria_existente() {
        assertTrue(CategoriasReporte.OPCIONES.contains(CategoriasReporte.MOTIVO_ALTA_PRIORIDAD))
    }
}
