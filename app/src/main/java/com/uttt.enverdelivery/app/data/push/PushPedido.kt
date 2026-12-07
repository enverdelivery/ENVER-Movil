package com.uttt.enverdelivery.app.data.push

/**
 * Payload `data` mínimo esperado del backend hacia el dispositivo vía FCM.
 *
 * CONTRATO PROPUESTO (la guía vigente NO lo documenta aún — no se llama a
 * ningún endpoint inventado; esto es solo el shape que el servicio Android
 * interpreta cuando un mensaje llega):
 *
 * ```
 * data:
 *   type: "new_order" | "order_update"
 *   orderId: "<uuid>"          // obligatorio para deep link
 *   role: "rescuer" | "requester"
 *   title?: string
 *   body?: string
 * ```
 *
 * Notificación visible (notification payload) usa `title`/`body` de FCM;
 * el tap navega según [role] + [orderId].
 */
data class PushPedido(
    val type: String,
    val orderId: String,
    val role: String,
    val title: String?,
    val body: String?
) {
    companion object {
        const val TYPE_NEW_ORDER = "new_order"
        const val TYPE_ORDER_UPDATE = "order_update"
        const val ROLE_RESCUER = "rescuer"
        const val ROLE_REQUESTER = "requester"

        /**
         * Parsea el mapa `data` de un RemoteMessage. Devuelve null si falta
         * orderId o el mapa es inválido (nunca inventa campos).
         */
        fun desdeData(data: Map<String, String>): PushPedido? {
            val orderId = data["orderId"]?.takeIf { it.isNotBlank() } ?: return null
            val type = data["type"]?.takeIf { it.isNotBlank() } ?: TYPE_ORDER_UPDATE
            val role = data["role"]?.takeIf { it.isNotBlank() } ?: ROLE_RESCUER
            return PushPedido(
                type = type,
                orderId = orderId,
                role = role,
                title = data["title"],
                body = data["body"]
            )
        }
    }
}
