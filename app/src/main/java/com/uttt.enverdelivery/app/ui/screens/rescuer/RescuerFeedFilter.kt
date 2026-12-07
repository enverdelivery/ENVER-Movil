package com.uttt.enverdelivery.app.ui.screens.rescuer

import com.uttt.enverdelivery.app.data.rescuer.FuentePedidos
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidor

/** Filtros del feed demo del Frame213 (puro, JVM-testable). */
enum class FiltroFeed(val indice: Int) {
    TODOS(0),
    URGENTES(1),
    CERCANOS(2);

    companion object {
        fun porIndice(i: Int): FiltroFeed =
            entries.firstOrNull { it.indice == i } ?: TODOS
    }
}

/**
 * Aplica el filtro al dataset. "Cercanos" usa el flag [PedidoRepartidor.cercaEdificio]
 * del dataset demo; si en datos reales el campo no existe, el filtro no se
 * ofrecerá con precisión geográfica falsa (documentado en spec R14).
 */
object RescuerFeedFilter {
    fun aplicar(pedidos: List<PedidoRepartidor>, filtro: FiltroFeed): List<PedidoRepartidor> =
        when (filtro) {
            FiltroFeed.TODOS -> pedidos
            FiltroFeed.URGENTES -> pedidos.filter { it.esUrgente }
            FiltroFeed.CERCANOS -> pedidos.filter { it.cercaEdificio }
        }

    /** Separa por origen para que la UI nunca mezcle listas sin etiqueta. */
    fun separarPorOrigen(pedidos: List<PedidoRepartidor>): Pair<List<PedidoRepartidor>, List<PedidoRepartidor>> =
        pedidos.partition { it.esDemo }
}

/** Banner de ruta: solo si el dataset demo aporta contexto de tiempo/válido. */
object BannerRuta {
    fun debeMostrar(pedidosVisibles: List<PedidoRepartidor>, fuente: FuentePedidos): Boolean =
        fuente == FuentePedidos.DEMO &&
            pedidosVisibles.any { !it.contextoTiempo.isNullOrBlank() }

    const val TEXTO_DEMO =
        "¿Vas a la cafetería? · Avisa a tu campus y recibe hasta 2 pedidos en ruta (demo)"
}
