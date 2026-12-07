package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.pedido.ClassificadorActivos
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.LogicaCalificacion
import com.uttt.enverdelivery.app.data.pedido.LogicaCancelacion
import com.uttt.enverdelivery.app.data.pedido.LogicaRecompensa
import com.uttt.enverdelivery.app.data.pedido.LogicaReporte
import com.uttt.enverdelivery.app.data.pedido.ProgresoEtapas
import com.uttt.enverdelivery.app.data.pedido.RolTransicion
import com.uttt.enverdelivery.app.data.pedido.TransicionesPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransicionesPedidoTest {
    @Test
    fun transicion_valida_publicado_a_aceptado_para_repartidor() {
        assertEquals(
            com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.PUBLICADO, EtapaPedido.ACEPTADO, RolTransicion.REPARTIDOR)
        )
    }

    @Test
    fun transicion_invalida_publicado_a_completado() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.PUBLICADO, EtapaPedido.COMPLETADO, RolTransicion.SOLICITANTE) is
                com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Bloqueada
        )
    }

    @Test
    fun transicion_repartidor_bloqueada_para_solicitante() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.PUBLICADO, EtapaPedido.ACEPTADO, RolTransicion.SOLICITANTE) is
                com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Bloqueada
        )
    }

    @Test
    fun transicion_redundante_bloqueada() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.PUBLICADO, EtapaPedido.PUBLICADO, RolTransicion.SOLICITANTE) is
                com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Bloqueada
        )
    }

    @Test
    fun solicitante_puede_cancelar_publicado() {
        assertEquals(
            com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.PUBLICADO, EtapaPedido.CANCELADO, RolTransicion.SOLICITANTE)
        )
    }

    @Test
    fun solicitante_puede_confirmar_recepcion() {
        assertEquals(
            com.uttt.enverdelivery.app.data.pedido.TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.ENTREGA_PENDIENTE, EtapaPedido.COMPLETADO, RolTransicion.SOLICITANTE)
        )
    }
}

class ProgresoEtapasTest {
    @Test
    fun progreso_publicado_es_cero() {
        assertEquals(0, ProgresoEtapas.indice(EtapaPedido.PUBLICADO))
    }

    @Test
    fun progreso_completado_es_cinco() {
        assertEquals(5, ProgresoEtapas.indice(EtapaPedido.COMPLETADO))
    }

    @Test
    fun cancelado_es_menos_uno() {
        assertEquals(-1, ProgresoEtapas.indice(EtapaPedido.CANCELADO))
    }
}

class ClassificadorActivosTest {
    @Test
    fun publicado_es_activo() {
        assertTrue(ClassificadorActivos.esActivo(EtapaPedido.PUBLICADO))
    }

    @Test
    fun completado_no_es_activo() {
        assertFalse(ClassificadorActivos.esActivo(EtapaPedido.COMPLETADO))
    }

    @Test
    fun cancelado_no_es_activo() {
        assertFalse(ClassificadorActivos.esActivo(EtapaPedido.CANCELADO))
    }
}

class LogicaRecompensaTest {
    @Test
    fun incremento_valido() {
        assertEquals("45.00", (LogicaRecompensa.calcular("35.00", "10") as com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa.Ok).nuevoTotal)
    }

    @Test
    fun incremento_cero_invalido() {
        assertTrue(LogicaRecompensa.calcular("35.00", "0") is com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa.Error)
    }

    @Test
    fun incremento_negativo_invalido() {
        assertTrue(LogicaRecompensa.calcular("35.00", "-5") is com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa.Error)
    }

    @Test
    fun total_supera_limite() {
        assertTrue(LogicaRecompensa.calcular("99999.00", "1") is com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa.Error)
    }

    @Test
    fun incremento_no_numerico() {
        assertTrue(LogicaRecompensa.calcular("35.00", "abc") is com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa.Error)
    }
}

class LogicaCalificacionTest {
    @Test
    fun calificacion_valida_con_estrellas() {
        assertTrue(LogicaCalificacion.validar(5, emptySet(), "").isEmpty())
    }

    @Test
    fun calificacion_sin_estrellas_ni_etiquetas_invalida() {
        assertTrue(LogicaCalificacion.validar(0, emptySet(), "").isNotEmpty())
    }

    @Test
    fun comentario_demasiado_largo() {
        assertTrue(LogicaCalificacion.validar(3, emptySet(), "a".repeat(281)).isNotEmpty())
    }

    @Test
    fun estrellas_fuera_de_rango() {
        assertTrue(LogicaCalificacion.validar(6, emptySet(), "").isNotEmpty())
    }
}

class LogicaReporteTest {
    @Test
    fun reporte_valido() {
        assertTrue(LogicaReporte.validar("Llegó tarde", "detalle").isEmpty())
    }

    @Test
    fun categoria_vacia_invalida() {
        assertTrue(LogicaReporte.validar(null, "detalle").isNotEmpty())
    }

    @Test
    fun detalle_vacio_invalido() {
        assertTrue(LogicaReporte.validar("cat", "").isNotEmpty())
    }

    @Test
    fun detalle_demasiado_largo() {
        assertTrue(LogicaReporte.validar("cat", "a".repeat(281)).isNotEmpty())
    }
}

class LogicaCancelacionTest {
    @Test
    fun puede_cancelar_publicado() {
        assertTrue(LogicaCancelacion.puedeCancelar(EtapaPedido.PUBLICADO))
    }

    @Test
    fun puede_cancelar_aceptado_con_confirmacion() {
        assertTrue(LogicaCancelacion.puedeCancelar(EtapaPedido.ACEPTADO))
        assertTrue(LogicaCancelacion.requiereConfirmacion(EtapaPedido.ACEPTADO))
    }

    @Test
    fun no_puede_cancelar_en_camino() {
        assertFalse(LogicaCancelacion.puedeCancelar(EtapaPedido.EN_CAMINO))
    }

    @Test
    fun no_puede_cancelar_completado() {
        assertFalse(LogicaCancelacion.puedeCancelar(EtapaPedido.COMPLETADO))
    }
}