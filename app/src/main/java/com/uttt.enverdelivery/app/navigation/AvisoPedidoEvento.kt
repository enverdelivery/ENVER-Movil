package com.uttt.enverdelivery.app.navigation

import java.util.UUID

/** Identidad de una entrega, no del pedido ni del emisor. */
class AvisoPedidoEvento internal constructor(val orderId: String, val rol: Rol) {
    val id: UUID = UUID.randomUUID()

    enum class Rol(internal val extra: String) {
        REPARTIDOR("rescuer"), SOLICITANTE("requester")
    }
}

/** Marcador en memoria. Solo se conserva el último toque, ligado a su generación. */
internal class RecepcionAvisoPedido private constructor(
    private val evento: AvisoPedidoEvento?,
    private val generacion: Any?
) {
    fun recibir(orderId: String?, rol: String?, generacionActual: Any?): RecepcionAvisoPedido {
        val destino = AvisoPedidoEvento.Rol.entries.firstOrNull { it.extra == rol } ?: return this
        if (orderId == null || !FORMATO_ID.matches(orderId) || UUID.fromString(orderId) == UUID_NULO) {
            return this
        }
        val entrega = AvisoPedidoEvento(orderId, destino)
        return if (generacionActual == null) Vacia else RecepcionAvisoPedido(entrega, generacionActual)
    }

    fun pendiente(generacionActual: Any?): AvisoPedidoEvento? =
        evento.takeIf { generacionActual != null && generacionActual === generacion }

    /** Tanto éxito como fallo son terminales. Un ack obsoleto no cambia el marcador. */
    fun confirmar(id: UUID): RecepcionAvisoPedido = if (evento?.id == id) Vacia else this

    companion object {
        val Vacia = RecepcionAvisoPedido(null, null)
        private val FORMATO_ID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        private val UUID_NULO = UUID(0, 0)

        fun alCrear(
            esRecreacion: Boolean,
            retenida: RecepcionAvisoPedido?,
            generacionActual: Any?,
            leerIntentInicial: () -> RecepcionAvisoPedido
        ): RecepcionAvisoPedido = when {
            retenida != null -> if (retenida.pendiente(generacionActual) != null) retenida else Vacia
            esRecreacion -> Vacia // No se puede vincular el Intent restaurado con una entrega viva.
            else -> leerIntentInicial()
        }
    }
}
