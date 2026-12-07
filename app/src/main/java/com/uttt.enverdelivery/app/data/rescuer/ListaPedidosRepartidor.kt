package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante

/**
 * Composición de la lista de «Pedidos disponibles» del repartidor.
 *
 * Causa confirmada del defecto: la pantalla hacía `disponibles + asignados` y `assigned-to-me`
 * incluye pedidos Completados/Cancelados, que se mostraban como tarjetas disponibles. Aquí:
 *  - del feed solo cuentan los Publicados y que NO figuren como asignados (si el id aparece en
 *    `assigned-to-me`, manda el estado de esa lectura: un terminal nunca vuelve a ser disponible);
 *  - de los asignados solo se conservan los que siguen activos (la entrega en curso);
 *  - los terminales viven únicamente en el historial («Mis pedidos»).
 */
object ListaPedidosRepartidor {
    private val TERMINALES = setOf(EtapaPedido.COMPLETADO, EtapaPedido.CANCELADO)

    fun esTerminal(e: EtapaPedido) = e in TERMINALES

    fun componer(disponibles: List<PedidoSolicitante>, asignados: List<PedidoSolicitante>): List<PedidoSolicitante> {
        val idsAsignados = asignados.map { it.id }.toSet()
        val libres = disponibles.filter { it.etapa == EtapaPedido.PUBLICADO && it.id !in idsAsignados }
        val activos = asignados.filter { !esTerminal(it.etapa) && it.id.isNotBlank() }
        return (libres + activos).distinctBy { it.id }
    }
}
