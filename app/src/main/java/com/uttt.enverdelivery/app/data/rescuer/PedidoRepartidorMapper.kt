package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante

/**
 * Mapeo puro del pedido compartido (solicitante) a la tarjeta del repartidor
 * (FT-11 R2/T-E.1). Solo se usan campos que existen en el modelo: nada de
 * datos hardcodeados de los frames.
 */
object PedidoRepartidorMapper {
    /** Se invoca dentro de la sesión del detalle visible; nunca toma nombres del store. */
    internal fun conservarNombre(anterior: PedidoSolicitante, detalle: PedidoSolicitante): PedidoSolicitante {
        if (!detalle.nombreSolicitante.isNullOrBlank()) return detalle
        val previo = anterior.nombreSolicitante?.takeIf { anterior.id == detalle.id && it.isNotBlank() }
        return detalle.copy(nombreSolicitante = previo)
    }

    fun desde(pedido: PedidoSolicitante): PedidoRepartidor {
        val articulos = listOf(pedido.titulo, pedido.detalles)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        return PedidoRepartidor(
            id = pedido.id,
            categoria = pedido.categoria.ifBlank { "Solicitud" },
            articulos = articulos.ifBlank { "Sin descripción" },
            ganancia = pedido.tarifa,
            contextoTiempo = pedido.tiempoEntrega.ifBlank { null },
            nombreSolicitante = pedido.nombreSolicitante,
            infoSolicitante = pedido.ubicacionEntrega.ifBlank { null },
            esUrgente = false,
            esDemo = pedido.esDemo
        )
    }
}
