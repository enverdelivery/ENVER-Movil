package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.remote.MensajesFoto
import com.uttt.enverdelivery.app.data.rescuer.ListaPedidosRepartidor
import com.uttt.enverdelivery.app.data.rescuer.ReputacionEstrellas
import com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import com.uttt.enverdelivery.app.ui.screens.pedido.zoomSeguimiento
import com.uttt.enverdelivery.app.ui.screens.pedidos.HistorialRepartidor
import java.io.File
import org.junit.Assert.*
import org.junit.Test

private fun p(id: String, e: EtapaPedido, nombre: String? = null) =
    PedidoSolicitante(id, "", "c", "t-$id", tarifa = "10", etapa = e, esDemo = false, nombreSolicitante = nombre)

private fun fuente(ruta: String) = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$ruta").readText()

/** Punto 6: un pedido terminal nunca figura como disponible; sigue en el historial. */
class DisponiblesSinTerminalesTest {
    @Test fun completado_o_cancelado_asignado_no_aparece_en_disponibles() {
        val r = ListaPedidosRepartidor.componer(
            disponibles = listOf(p("libre", EtapaPedido.PUBLICADO)),
            asignados = listOf(p("hecho", EtapaPedido.COMPLETADO), p("baja", EtapaPedido.CANCELADO), p("vivo", EtapaPedido.EN_CAMINO))
        )
        assertEquals(listOf("libre", "vivo"), r.map { it.id })
    }

    @Test fun un_terminal_que_aun_aparece_en_el_feed_se_oculta_si_el_servidor_lo_reporta_asignado() {
        val r = ListaPedidosRepartidor.componer(
            disponibles = listOf(p("x", EtapaPedido.PUBLICADO), p("y", EtapaPedido.PUBLICADO)),
            asignados = listOf(p("x", EtapaPedido.COMPLETADO))
        )
        assertEquals(listOf("y"), r.map { it.id })
    }

    @Test fun del_feed_solo_cuentan_los_publicados_y_no_hay_duplicados() {
        val r = ListaPedidosRepartidor.componer(
            listOf(p("a", EtapaPedido.PUBLICADO), p("a", EtapaPedido.PUBLICADO), p("b", EtapaPedido.COMPLETADO), p("c", EtapaPedido.ACEPTADO)),
            emptyList()
        )
        assertEquals(listOf("a"), r.map { it.id })
    }

    @Test fun el_completado_sigue_en_el_historial_del_repartidor_que_lo_hizo() {
        val asignados = listOf(p("hecho", EtapaPedido.COMPLETADO), p("vivo", EtapaPedido.ACEPTADO))
        assertTrue(ListaPedidosRepartidor.componer(emptyList(), asignados).none { it.id == "hecho" })
        assertEquals(listOf("hecho"), HistorialRepartidor.agrupar(asignados).completadas.map { it.id })
    }

    @Test fun ambas_cargas_de_la_pantalla_usan_la_composicion_unica() {
        val s = fuente("ui/screens/rescuer/RescuerHomeScreen.kt")
        assertEquals(2, Regex("ListaPedidosRepartidor\\.componer").findAll(s).count())
        assertFalse(s.contains("disponibles + mios")); assertFalse(s.contains("disponibles + asignados"))
    }
}

/** Punto 7: reputación por estrellas (porcentaje) separada del progreso por puntos. */
class ReputacionEstrellasTest {
    @Test fun escala_de_estrellas_a_porcentaje() {
        assertEquals(listOf(20, 40, 60, 80, 100), (1..5).map { ReputacionEstrellas.porcentaje(it.toDouble()) })
        assertEquals(94, ReputacionEstrellas.porcentaje(4.7))
        assertEquals(50, ReputacionEstrellas.porcentaje(2.5))
    }

    @Test fun valores_invalidos_o_ausentes_no_inventan_porcentaje() {
        for (v in listOf<Double?>(null, 0.0, 0.9, 5.1, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) assertNull("$v", ReputacionEstrellas.porcentaje(v))
        assertNull(ReputacionEstrellas.desdeTexto(null)); assertNull(ReputacionEstrellas.desdeTexto("null")); assertNull(ReputacionEstrellas.desdeTexto(""))
        assertEquals(4.7, ReputacionEstrellas.desdeTexto(" 4,7 ")!!, 0.0)
        assertEquals("4.7 de 5", ReputacionEstrellas.textoPromedio(4.7))
    }

    @Test fun estado_vacio_real_sin_valoraciones() {
        val r = ReputacionRepartidor.resumir(emptyList(), emptyList(), null, cantidadValoraciones = 7)
        assertNull(r.valoracion); assertNull(r.porcentajeEstrellas)
        assertNull("sin promedio tampoco se muestra un conteo", r.cantidadValoraciones)
    }

    @Test fun con_valoracion_el_resumen_trae_promedio_porcentaje_y_conteo() {
        val r = ReputacionRepartidor.resumir(emptyList(), emptyList(), 4.7, cantidadValoraciones = 12)
        assertEquals(94, r.porcentajeEstrellas); assertEquals(12, r.cantidadValoraciones)
        assertNull("el conteo no se inventa", ReputacionRepartidor.resumir(emptyList(), emptyList(), 4.7).cantidadValoraciones)
    }

    @Test fun los_puntos_de_progreso_no_alteran_la_reputacion_ni_viceversa() {
        val muchas = (1..30).map { p("e$it", EtapaPedido.COMPLETADO) }
        val sinEstrellas = ReputacionRepartidor.resumir(muchas, emptyList(), null)
        assertEquals(30, sinEstrellas.puntos); assertNull(sinEstrellas.porcentajeEstrellas)
        val conEstrellas = ReputacionRepartidor.resumir(muchas, emptyList(), 2.0)
        assertEquals(sinEstrellas.puntos, conEstrellas.puntos); assertEquals(sinEstrellas.nivel, conEstrellas.nivel)
        assertEquals(40, conEstrellas.porcentajeEstrellas)
    }

    @Test fun la_pantalla_usa_el_anillo_para_estrellas_y_una_barra_aparte_para_el_progreso() {
        val s = fuente("ui/screens/rescuer/RescuerReputacionScreen.kt")
        assertTrue(s.contains("resumen.porcentajeEstrellas")); assertTrue(s.contains("LinearProgressIndicator"))
        assertFalse("el anillo ya no representa el avance de nivel", s.contains("AnilloPuntos(progreso = progresoNivel"))
    }
}

/** Punto 5: historial del repartidor. */
class HistorialDetalleTest {
    @Test fun el_detalle_del_servidor_completa_el_resumen_y_conserva_el_nombre() {
        val resumen = p("1", EtapaPedido.COMPLETADO, "Pancho López")
        val detalle = p("1", EtapaPedido.COMPLETADO).copy(detalles = "Cartulinas", ubicacionEntrega = "Edificio B")
        val r = HistorialRepartidor.combinar(resumen, detalle)
        assertEquals("Cartulinas", r.detalles); assertEquals("Edificio B", r.ubicacionEntrega); assertEquals("Pancho López", r.nombreSolicitante)
    }

    @Test fun sin_detalle_o_con_detalle_ajeno_o_no_completado_se_conserva_el_resumen() {
        val resumen = p("1", EtapaPedido.COMPLETADO)
        assertSame(resumen, HistorialRepartidor.combinar(resumen, null))
        assertSame(resumen, HistorialRepartidor.combinar(resumen, p("2", EtapaPedido.COMPLETADO)))
        assertSame(resumen, HistorialRepartidor.combinar(resumen, p("1", EtapaPedido.PUBLICADO)))
    }
}

/** Punto 1: privacidad de errores y zoom del mapa. */
class ErroresPrivadosTest {
    @Test fun la_interfaz_no_expone_detalle_tecnico_de_fotos() {
        for (archivo in listOf("data/OrdersRepository.kt", "ui/components/navigation/MainScaffold.kt", "data/remote/MensajesFoto.kt"))
            assertFalse(archivo, fuente(archivo).contains("Detalle técnico"))
        val todos = listOf(MensajesFoto.REINTENTAR, MensajesFoto.INESPERADA, MensajesFoto.NO_DISPONIBLE, MensajesFoto.VENCIDA, MensajesFoto.RECHAZADA)
        for (m in todos) for (t in listOf("HTTP", "503", "bytes", "etapa", "MIME", "ms)")) assertFalse("$m / $t", m.contains(t, ignoreCase = false))
        assertTrue(MensajesFoto.REINTENTAR.contains("publicar sin foto"))
    }

    @Test fun zoom_acotado_para_puntos_cercanos() {
        assertEquals(17.0, zoomSeguimiento(21.5), 0.0); assertEquals(14.2, zoomSeguimiento(14.2), 0.0)
        assertEquals(16.0, zoomSeguimiento(Double.NaN), 0.0)
    }

}
