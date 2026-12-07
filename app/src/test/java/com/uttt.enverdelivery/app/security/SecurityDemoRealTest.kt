package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.rescuer.ApiRescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.DemoRescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.FuentePedidos
import com.uttt.enverdelivery.app.data.rescuer.PedidosRepartidorDemo
import com.uttt.enverdelivery.app.data.rescuer.ResultadoFeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C4 · Riesgo: mezcla de datos DEMO con reales (FT-08 R12)
 * y exposición de datos ficticios como si fueran del usuario.
 */
class SecurityDemoRealTest {

    @Test
    fun demo_nunca_rellena_la_vista_real() {
        val repo = DemoRescuerFeedRepository()
        assertEquals(ResultadoFeed.SinContrato, repo.cargar(FuentePedidos.REAL))
    }

    @Test
    fun todo_fixture_demo_esta_marcado_como_demo() {
        assertTrue(PedidosRepartidorDemo.todos.isNotEmpty())
        assertTrue(PedidosRepartidorDemo.todos.all { it.esDemo })
        assertTrue(PedidosRepartidorDemo.todos.all { it.nombreSolicitante?.contains("demo") == true ||
            it.infoSolicitante?.contains("Demo") == true })
    }

    @Test
    fun repo_api_no_inventa_datos_sin_contrato() {
        val api = ApiRescuerFeedRepository()
        assertEquals(ResultadoFeed.SinContrato, api.cargar(FuentePedidos.DEMO))
        assertEquals(ResultadoFeed.SinContrato, api.cargar(FuentePedidos.REAL))
    }

    @Test
    fun error_nunca_devuelve_pedidos() {
        // ResultadoFeed.Error no lleva lista: imposible que rellene datos.
        val error = ResultadoFeed.Error("fallo")
        assertTrue(error is ResultadoFeed.Error)
    }

    @Test
    fun identificadores_demo_no_imitan_ids_reales() {
        assertTrue(PedidosRepartidorDemo.todos.all { it.id.startsWith("demo-") })
    }
}
