package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.rescuer.DemoRescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.ApiRescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.FuentePedidos
import com.uttt.enverdelivery.app.data.rescuer.PedidosRepartidorDemo
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidor
import com.uttt.enverdelivery.app.data.rescuer.RescuerFeedSource
import com.uttt.enverdelivery.app.data.rescuer.ResultadoFeed
import com.uttt.enverdelivery.app.ui.screens.rescuer.BannerRuta
import com.uttt.enverdelivery.app.ui.screens.rescuer.FiltroFeed
import com.uttt.enverdelivery.app.ui.screens.rescuer.RescuerFeedFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RescuerFeedFilterTest {

    private val muestra = listOf(
        PedidoRepartidor(
            id = "1",
            categoria = "Cat",
            articulos = "Art",
            ganancia = "$10",
            contextoTiempo = "10:00 AM",
            esUrgente = true,
            cercaEdificio = true,
            esDemo = true
        ),
        PedidoRepartidor(
            id = "2",
            categoria = "Cat",
            articulos = "Art",
            ganancia = "$20",
            esUrgente = false,
            cercaEdificio = true,
            esDemo = true
        ),
        PedidoRepartidor(
            id = "3",
            categoria = "Cat",
            articulos = "Art",
            ganancia = "$30",
            esUrgente = true,
            cercaEdificio = false,
            esDemo = false
        )
    )

    @Test
    fun filtro_todos_devuelve_completo() {
        assertEquals(muestra, RescuerFeedFilter.aplicar(muestra, FiltroFeed.TODOS))
    }

    @Test
    fun filtro_urgentes_solo_flag() {
        val r = RescuerFeedFilter.aplicar(muestra, FiltroFeed.URGENTES)
        assertEquals(listOf("1", "3"), r.map { it.id })
    }

    @Test
    fun filtro_cercanos_solo_flag() {
        val r = RescuerFeedFilter.aplicar(muestra, FiltroFeed.CERCANOS)
        assertEquals(listOf("1", "2"), r.map { it.id })
    }

    @Test
    fun filtro_por_indice_fuera_de_rango_es_todos() {
        assertEquals(FiltroFeed.TODOS, FiltroFeed.porIndice(99))
        assertEquals(FiltroFeed.URGENTES, FiltroFeed.porIndice(1))
    }

    @Test
    fun separar_por_origen_no_mezcla_demo_y_real() {
        val (demo, real) = RescuerFeedFilter.separarPorOrigen(muestra)
        assertEquals(listOf("1", "2"), demo.map { it.id })
        assertTrue(demo.all { it.esDemo })
        assertEquals(listOf("3"), real.map { it.id })
        assertFalse(real.any { it.esDemo })
    }

    @Test
    fun fixtures_demo_todos_marcados_es_demo() {
        assertTrue(PedidosRepartidorDemo.todos.isNotEmpty())
        assertTrue(PedidosRepartidorDemo.todos.all { it.esDemo })
    }

    @Test
    fun demo_repo_devuelve_fixtures_o_sin_contrato() {
        val repo = DemoRescuerFeedRepository()
        val demo = repo.cargar(FuentePedidos.DEMO)
        assertTrue(demo is ResultadoFeed.Disponible)
        (demo as ResultadoFeed.Disponible).let {
            assertTrue(it.esDemo)
            assertEquals(PedidosRepartidorDemo.todos, it.pedidos)
        }
        // Nunca rellena REAL con fixtures.
        assertEquals(ResultadoFeed.SinContrato, repo.cargar(FuentePedidos.REAL))
    }

    @Test
    fun api_repo_sin_contrato_no_inventa_pedidos() {
        assertEquals(ResultadoFeed.SinContrato, ApiRescuerFeedRepository().cargar(FuentePedidos.REAL))
        assertEquals(ResultadoFeed.SinContrato, ApiRescuerFeedRepository().cargar(FuentePedidos.DEMO))
    }

    @Test
    fun fuente_por_defecto_build_demo_es_demo() {
        val repo = RescuerFeedSource.porDefecto(esBuildDemo = true)
        val r = repo.cargar(FuentePedidos.DEMO)
        assertTrue(r is ResultadoFeed.Disponible)
    }

    @Test
    fun banner_ruta_solo_demo_con_contexto_tiempo() {
        val conTiempo = PedidosRepartidorDemo.todos
        assertTrue(BannerRuta.debeMostrar(conTiempo, FuentePedidos.DEMO))
        assertFalse(BannerRuta.debeMostrar(conTiempo, FuentePedidos.REAL))
        assertFalse(BannerRuta.debeMostrar(emptyList(), FuentePedidos.DEMO))
        val sinTiempo = muestra.map { it.copy(contextoTiempo = null) }
        assertFalse(BannerRuta.debeMostrar(sinTiempo, FuentePedidos.DEMO))
    }
}
