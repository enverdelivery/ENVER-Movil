package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
import com.uttt.enverdelivery.app.data.pedido.ClassificadorActivos
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.LogicaCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.LogicaRecepcion
import com.uttt.enverdelivery.app.data.pedido.MotivosCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ProgresoEtapas
import com.uttt.enverdelivery.app.data.pedido.RolCancelacion
import com.uttt.enverdelivery.app.data.pedido.RolTransicion
import com.uttt.enverdelivery.app.data.pedido.TransicionResultante
import com.uttt.enverdelivery.app.data.pedido.TransicionesPedido
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper
import com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-11 §16: máquina de estados por rol, recepción, cancelación del
 * repartidor, reputación derivada, decisión de notificación y mapper.
 */
class TransicionesRepartidorTest {

    @Test
    fun aceptado_a_consiguiendo_es_del_repartidor() {
        assertEquals(
            TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO, RolTransicion.REPARTIDOR)
        )
    }

    @Test
    fun solicitante_no_puede_marcar_consiguiendo() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO, RolTransicion.SOLICITANTE)
                is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun consiguiendo_a_producto_conseguido_por_repartidor() {
        assertEquals(
            TransicionResultante.Permitida,
            TransicionesPedido.valida(EtapaPedido.CONSIGUIENDO, EtapaPedido.PRODUCTO_CONSEGUIDO, RolTransicion.REPARTIDOR)
        )
    }

    @Test
    fun repartidor_no_puede_completar_esperando_confirmacion() {
        assertTrue(
            TransicionesPedido.valida(
                EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.COMPLETADO, RolTransicion.REPARTIDOR
            ) is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun repartidor_no_puede_completar_entrega_pendiente() {
        assertTrue(
            TransicionesPedido.valida(
                EtapaPedido.ENTREGA_PENDIENTE, EtapaPedido.COMPLETADO, RolTransicion.REPARTIDOR
            ) is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun solicitante_si_puede_completar_esperando_confirmacion() {
        assertEquals(
            TransicionResultante.Permitida,
            TransicionesPedido.valida(
                EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.COMPLETADO, RolTransicion.SOLICITANTE
            )
        )
    }

    @Test
    fun producto_conseguido_a_en_camino_es_del_repartidor() {
        assertEquals(
            TransicionResultante.Permitida,
            TransicionesPedido.valida(
                EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.EN_CAMINO, RolTransicion.REPARTIDOR
            )
        )
        assertTrue(
            TransicionesPedido.valida(
                EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.EN_CAMINO, RolTransicion.SOLICITANTE
            ) is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun fuera_de_orden_consiguiendo_a_en_camino_invalida() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.CONSIGUIENDO, EtapaPedido.EN_CAMINO, RolTransicion.REPARTIDOR)
                is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun fuera_de_orden_aceptado_a_en_camino_invalida() {
        assertTrue(
            TransicionesPedido.valida(EtapaPedido.ACEPTADO, EtapaPedido.EN_CAMINO, RolTransicion.REPARTIDOR)
                is TransicionResultante.Bloqueada
        )
    }

    @Test
    fun progreso_consiguiendo_es_paso_uno() {
        assertEquals(1, ProgresoEtapas.indice(EtapaPedido.CONSIGUIENDO))
    }

    @Test
    fun consiguiendo_es_activo() {
        assertTrue(ClassificadorActivos.esActivo(EtapaPedido.CONSIGUIENDO))
    }
}

class RecepcionLogicaTest {

    @Test
    fun puede_confirmar_en_esperando_confirmacion() {
        assertTrue(LogicaRecepcion.puedeConfirmar(EtapaPedido.ESPERANDO_CONFIRMACION))
    }

    @Test
    fun no_puede_confirmar_en_consiguiendo() {
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.CONSIGUIENDO))
    }
}

class CancelacionRepartidorTest {

    @Test
    fun motivos_del_frame_226_completos() {
        assertEquals(5, MotivosCancelacionRepartidor.OPCIONES.size)
        val registros = MotivosCancelacionRepartidor.OPCIONES.map { it.registro }
        assertEquals(registros.size, registros.toSet().size)
        assertTrue(registros.contains(MotivosCancelacionRepartidor.REGISTRO_PRODUCTO_NO_DISPONIBLE))
    }

    @Test
    fun validar_requiere_motivo() {
        assertTrue(MotivosCancelacionRepartidor.validar("", "").isNotEmpty())
    }

    @Test
    fun validar_otro_motivo_requiere_comentario() {
        assertTrue(
            MotivosCancelacionRepartidor.validar(MotivosCancelacionRepartidor.MOTIVO_OTRO, "").isNotEmpty()
        )
        assertTrue(
            MotivosCancelacionRepartidor.validar(MotivosCancelacionRepartidor.MOTIVO_OTRO, "detalle").isEmpty()
        )
    }

    @Test
    fun validar_comentario_largo() {
        assertTrue(
            MotivosCancelacionRepartidor.validar(
                MotivosCancelacionRepartidor.MOTIVO_OTRO,
                "x".repeat(MotivosCancelacionRepartidor.MAX_COMENTARIO + 1)
            ).isNotEmpty()
        )
    }

    @Test
    fun solo_con_asignacion_y_etapa_en_curso() {
        assertTrue(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.ACEPTADO, tieneAsignacion = true))
        assertTrue(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.CONSIGUIENDO, tieneAsignacion = true))
        assertTrue(
            LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.PRODUCTO_CONSEGUIDO, tieneAsignacion = true)
        )
        assertFalse(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.ACEPTADO, tieneAsignacion = false))
        assertFalse(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.PUBLICADO, tieneAsignacion = true))
        assertFalse(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.EN_CAMINO, tieneAsignacion = true))
        assertFalse(LogicaCancelacionRepartidor.puedeCancelar(EtapaPedido.COMPLETADO, tieneAsignacion = true))
    }

    @Test
    fun motivo_no_disponible_explica_asignacion() {
        assertTrue(
            LogicaCancelacionRepartidor.motivoNoDisponible(EtapaPedido.ACEPTADO, tieneAsignacion = false)
                ?.contains("asignado") == true
        )
    }

    @Test
    fun justificada_es_producto_no_disponible() {
        assertTrue(MotivosCancelacionRepartidor.esJustificada(MotivosCancelacionRepartidor.REGISTRO_PRODUCTO_NO_DISPONIBLE))
        assertFalse(MotivosCancelacionRepartidor.esJustificada("Emergencia personal"))
        assertFalse(MotivosCancelacionRepartidor.esJustificada(null))
    }
}

class ReputacionDerivadaTest {

    private fun pedido(
        id: String,
        etapa: EtapaPedido,
        idRepartidor: String? = "rep-1",
        estrellas: Int? = null,
        motivo: String? = null,
        canceladoPor: RolCancelacion? = null
    ) = PedidoSolicitante(
        id = id,
        idUsuario = "u1",
        categoria = "Papelería",
        titulo = "Cartulina",
        tarifa = "40",
        etapa = etapa,
        idRepartidor = idRepartidor,
        estrellas = estrellas,
        motivoCancelacion = motivo,
        canceladoPor = canceladoPor
    )

    @Test
    fun vacio_da_cero_y_tasa_null() {
        val r = ReputacionRepartidor.resumir(emptyList(), emptyList())
        assertEquals(0, r.puntos)
        assertNull(r.tasaCumplimiento)
        assertTrue(r.ultimosRescates.isEmpty())
    }

    @Test
    fun entrega_completada_suma_un_punto_y_cancelada_no() {
        val r = ReputacionRepartidor.resumir(
            listOf(pedido("a", EtapaPedido.COMPLETADO), pedido("b", EtapaPedido.CANCELADO)), emptyList()
        )
        assertEquals(1, r.puntos)
        assertEquals(1, r.entregasCompletadas)
        assertEquals("+1", r.ultimosRescates.single().puntosTexto)
    }

    @Test
    fun las_estrellas_no_cambian_los_puntos() {
        val r = ReputacionRepartidor.resumir(listOf(pedido("a", EtapaPedido.COMPLETADO, estrellas = 5)), emptyList(), 5.0)
        assertEquals(1, r.puntos)
        assertEquals(5.0, r.valoracion!!, 0.0)
    }

    @Test
    fun la_penalizacion_resta_y_el_puntaje_no_baja_de_cero() {
        val pen = com.uttt.enverdelivery.app.data.estadisticas.PuntosProgreso.nuevaPenalizacion(
            "z", com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.REPARTIDOR, EtapaPedido.EN_CAMINO, "x"
        )!!
        val r = ReputacionRepartidor.resumir(listOf(pedido("a", EtapaPedido.COMPLETADO)), listOf(pen))
        assertEquals(0, r.puntos)
        assertEquals(1, r.cancelacionesPenalizadas)
        assertEquals(0.5, r.tasaCumplimiento!!, 0.0001)
    }

    @Test
    fun derivacion_es_idempotente() {
        val pedidos = listOf(pedido("a", EtapaPedido.COMPLETADO, estrellas = 5), pedido("a", EtapaPedido.COMPLETADO))
        assertEquals(ReputacionRepartidor.resumir(pedidos, emptyList()), ReputacionRepartidor.resumir(pedidos, emptyList()))
        assertEquals(1, ReputacionRepartidor.resumir(pedidos, emptyList()).entregasCompletadas)
    }

    @Test
    fun las_reglas_visibles_coinciden_con_la_regla_unica() {
        assertEquals(3, ReputacionRepartidor.REGLAS.size)
        assertEquals(2, ReputacionRepartidor.REGLAS.count { it.calculable })
        assertTrue(ReputacionRepartidor.REGLAS.any { it.puntos == "−10 a −20" })
    }
}


class NotificacionDecisionTest {

    @Test
    fun avisa_solo_con_guardia_permiso_y_primera_vez() {
        assertTrue(SolicitudNotifier.debeAvisar(enGuardia = true, permisoConcedido = true, yaNotificado = false))
    }

    @Test
    fun no_avisa_sin_guardia() {
        assertFalse(SolicitudNotifier.debeAvisar(enGuardia = false, permisoConcedido = true, yaNotificado = false))
    }

    @Test
    fun no_avisa_sin_permiso() {
        assertFalse(SolicitudNotifier.debeAvisar(enGuardia = true, permisoConcedido = false, yaNotificado = false))
    }

    @Test
    fun no_avisa_dos_veces_el_mismo_pedido() {
        assertFalse(SolicitudNotifier.debeAvisar(enGuardia = true, permisoConcedido = true, yaNotificado = true))
    }
}

class MapperCompartidoTest {

    @Test
    fun mapea_campos_reales() {
        val p = PedidoSolicitante(
            id = "demo-1",
            idUsuario = "u1",
            categoria = "Papelería",
            titulo = "Cartulina",
            detalles = "50x70",
            tarifa = "40.00",
            ubicacionEntrega = "Aula 302",
            tiempoEntrega = "11:30",
            nombreSolicitante = "Valeria M."
        )
        val r = PedidoRepartidorMapper.desde(p)
        assertEquals("demo-1", r.id)
        assertEquals("Papelería", r.categoria)
        assertEquals("Cartulina · 50x70", r.articulos)
        assertEquals("40.00", r.ganancia)
        assertEquals("11:30", r.contextoTiempo)
        assertEquals("Valeria M.", r.nombreSolicitante)
        assertEquals("Aula 302", r.infoSolicitante)
        assertTrue(r.esDemo)
        assertFalse(r.esUrgente)
    }

    @Test
    fun sin_datos_en_blanco_no_inventa() {
        val r = PedidoRepartidorMapper.desde(
            PedidoSolicitante(
                id = "demo-2",
                idUsuario = "u1",
                categoria = "",
                titulo = "",
                tarifa = "35"
            )
        )
        assertEquals("Solicitud", r.categoria)
        assertEquals("Sin descripción", r.articulos)
        assertNull(r.contextoTiempo)
        assertNull(r.nombreSolicitante)
        assertNull(r.infoSolicitante)
    }
}
