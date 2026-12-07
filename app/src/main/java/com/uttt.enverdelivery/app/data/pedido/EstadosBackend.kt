package com.uttt.enverdelivery.app.data.pedido

/**
 * Mapeo central entre los 7 estados oficiales del backend (guía §4) y
 * las etapas del dominio. Un estado desconocido NO se inventa: se
 * devuelve null para que el llamador trate la respuesta como inválida.
 *
 * Estados internos del flujo (CONSIGUIENDO, PRODUCTO_CONSEGUIDO,
 * ENTREGA_PENDIENTE) no existen en el backend (D4): jamás se envían.
 */
object EstadosBackend {

    /** JSON exacto del backend → etapa de dominio. null = desconocido. */
    fun aEtapa(statusBackend: String?): EtapaPedido? = when (statusBackend) {
        "Publicado" -> EtapaPedido.PUBLICADO
        "Aceptado" -> EtapaPedido.ACEPTADO
        "En camino" -> EtapaPedido.EN_CAMINO
        "Llegué" -> EtapaPedido.LLEGUE
        "Esperando confirmación" -> EtapaPedido.ESPERANDO_CONFIRMACION
        "Completado" -> EtapaPedido.COMPLETADO
        "Cancelado" -> EtapaPedido.CANCELADO
        else -> null
    }

    /**
     * Etapa de dominio → JSON oficial. Solo las 7 etapas con equivalente;
     * etapas internas (sin equivalente 1:1) devuelven null para no
     * enviar valores inventados al backend.
     */
    fun aBackend(etapa: EtapaPedido): String? = when (etapa) {
        EtapaPedido.PUBLICADO -> "Publicado"
        EtapaPedido.ACEPTADO -> "Aceptado"
        EtapaPedido.EN_CAMINO -> "En camino"
        EtapaPedido.LLEGUE -> "Llegué"
        EtapaPedido.ESPERANDO_CONFIRMACION -> "Esperando confirmación"
        EtapaPedido.COMPLETADO -> "Completado"
        EtapaPedido.CANCELADO -> "Cancelado"
        EtapaPedido.CONSIGUIENDO -> null
        EtapaPedido.PRODUCTO_CONSEGUIDO -> null
        EtapaPedido.ENTREGA_PENDIENTE -> null
    }

    /** true si el string es uno de los 7 estados oficiales del backend. */
    fun esOficial(statusBackend: String?): Boolean = aEtapa(statusBackend) != null
}
