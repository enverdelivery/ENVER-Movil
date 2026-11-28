package com.uttt.enverdelivery.app.ui.screens.pedidos

import androidx.compose.runtime.mutableStateListOf
import com.uttt.enverdelivery.app.ui.screens.home.OrderItem
import kotlin.collections.listOf

// Estado local en memoria (demo provisional FT-04, sin backend ni persistencia):
// pedidos hechos al pulsar "Pedir" en el detalle. Un pedido por artículo (dedup
// por id de artículo) para bloquear duplicados por pulsaciones accidentales.
// Se pierde al reiniciar el proceso — la UI lo declara como demo provisional.
// Este objeto es compartido en el proceso: al cambiar de sesión (cerrar sesión)
// se limpia para que nunca queden pedidos de una cuenta anterior visibles.
object PedidosLocalState {
    val pedidos = mutableStateListOf<OrderItem>()

    // Idempotente: si el artículo ya fue pedido, no registra nada (devuelve false).
    fun pedir(order: OrderItem): Boolean {
        if (pedidos.any { it.id == order.id }) return false
        pedidos.add(order)
        return true
    }

    // Limpia los pedidos locales de la cuenta actual. Se invoca al cerrar sesión
    // para que nunca quede información del usuario anterior (cambio de cuenta).
    fun limpiar() {
        pedidos.clear()
    }
}
