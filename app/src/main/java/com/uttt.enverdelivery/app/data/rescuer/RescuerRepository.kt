package com.uttt.enverdelivery.app.data.rescuer

/**
 * Contrato del feed de pedidos del repartidor.
 * La UI solo conoce esta interfaz: cambiar demo → API no reescribe pantallas.
 * El feed REAL de producción no pasa por aquí: usa
 * PedidoSolicitanteRepository.listarDisponibles (GET /orders).
 */
interface RescuerFeedRepository {
    fun cargar(fuente: FuentePedidos): ResultadoFeed
}

/** Fixtures del diseño Frame213 — SIEMPRE marcadas esDemo=true. */
object PedidosRepartidorDemo {
    val todos: List<PedidoRepartidor> = listOf(
        PedidoRepartidor(
            id = "demo-1",
            categoria = "Papelería · Campus Central (Edificio D)",
            articulos = "Cartulina blanca + plumón negro",
            ganancia = "$40 MXN",
            bonoTexto = "Bono exprés: +$10 MXN extra",
            bonoDetalle = "Llegando antes de las 10:15 AM ($50 MXN total).",
            tiempoRestante = "15m restantes",
            contextoTiempo = "10:00 AM · Edificio A · Salón A-203",
            nombreSolicitante = "Estudiante demo",
            infoSolicitante = "4.9 · 14 rescates · Demo",
            esUrgente = true,
            cercaEdificio = true,
            esDemo = true
        ),
        PedidoRepartidor(
            id = "demo-2",
            categoria = "Préstamo rápido · Casillero Edificio C",
            articulos = "Calculadora científica Casio fx-991",
            ganancia = "$45 MXN",
            bonoTexto = "Bono exprés: +$10 MXN extra",
            bonoDetalle = "Llegando antes de las 11:25 AM ($55 MXN total).",
            tiempoRestante = "14m restantes",
            contextoTiempo = "11:30 AM · En Aula 302 (Edificio B)",
            nombreSolicitante = "Estudiante demo",
            infoSolicitante = "4.8 · Ingeniería · Demo",
            esUrgente = true,
            cercaEdificio = false,
            esDemo = true
        ),
        PedidoRepartidor(
            id = "demo-3",
            categoria = "Papelería y copias · Biblioteca Central",
            articulos = "Paquete de hojas blancas + grapadora",
            ganancia = "$35 MXN",
            bonoTexto = "Bono de puntualidad: +$8 MXN extra",
            bonoDetalle = "Llegando antes de las 11:50 AM ($43 MXN total).",
            tiempoRestante = "35m restantes",
            contextoTiempo = "Para las 12:00 PM · Biblioteca Central",
            nombreSolicitante = "Estudiante demo",
            infoSolicitante = "4.9 · Administración · Demo",
            esUrgente = false,
            cercaEdificio = true,
            esDemo = true
        )
    )
}

/** Modo demo: fixtures locales siempre etiquetados. */
class DemoRescuerFeedRepository : RescuerFeedRepository {
    override fun cargar(fuente: FuentePedidos): ResultadoFeed = when (fuente) {
        FuentePedidos.DEMO ->
            ResultadoFeed.Disponible(PedidosRepartidorDemo.todos, esDemo = true)
        // Nunca rellena la vista real con fixtures.
        FuentePedidos.REAL -> ResultadoFeed.SinContrato
    }
}

/**
 * Stub sin red. GET /orders ya está en el contrato vivo y se consume vía
 * ApiPedidoSolicitanteRepository (RescuerHomeScreen); esta clase se conserva
 * solo para tests de no-inventar-datos ante la fuente REAL.
 */
class ApiRescuerFeedRepository : RescuerFeedRepository {
    override fun cargar(fuente: FuentePedidos): ResultadoFeed =
        ResultadoFeed.SinContrato
}

/** Selección del origen de datos (variante de desarrollo). */
object RescuerFeedSource {
    fun porDefecto(esBuildDemo: Boolean = true): RescuerFeedRepository =
        if (esBuildDemo) DemoRescuerFeedRepository() else ApiRescuerFeedRepository()
}
