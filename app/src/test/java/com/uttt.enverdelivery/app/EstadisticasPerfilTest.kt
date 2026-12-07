package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil
import com.uttt.enverdelivery.app.data.estadisticas.NivelesRol
import com.uttt.enverdelivery.app.data.estadisticas.RachaEntregas
import com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import com.uttt.enverdelivery.app.ui.screens.usuario.ColoresNivel
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.TimeZone

class EstadisticasPerfilTest {
    private val mx = TimeZone.getTimeZone("America/Mexico_City")
    private fun ped(id: String, etapa: EtapaPedido, actualizado: String? = null) =
        PedidoSolicitante(id, "", "c", "t", tarifa = "1.00", etapa = etapa, esDemo = false, actualizadoEn = actualizado)

    // Días de diciembre 2026: lunes = 7 → 2026-12-07 es lunes.
    private fun dia(d: Int): Long = RachaEntregas.diaLocal(RachaEntregas.epochMs("2026-12-%02dT18:00:00Z".format(d))!!, mx)

    @Test fun niveles_siguen_exactamente_los_umbrales() {
        val esperado = mapOf(0 to 1, 9 to 1, 10 to 2, 24 to 2, 25 to 3, 39 to 3, 40 to 4, 54 to 4, 55 to 5, 69 to 5,
            70 to 6, 84 to 6, 85 to 7, 99 to 7, 100 to 8, 114 to 8, 115 to 9, 129 to 9, 130 to 10, 999 to 10, -3 to 1)
        for ((n, nivel) in esperado) assertEquals("ops=$n", nivel, NivelesRol.nivel(n))
        assertEquals(listOf(0, 10, 25, 40, 55, 70, 85, 100, 115, 130), (1..10).map { NivelesRol.umbral(it) })
    }

    @Test fun el_texto_del_nivel_no_lleva_emojis_ni_adornos() {
        assertEquals("Nivel 1 - Solicitante", NivelesRol.texto(1, RolEstadistica.SOLICITANTE))
        assertEquals("Nivel 1 - Repartidor", NivelesRol.texto(1, RolEstadistica.REPARTIDOR))
        assertEquals("Nivel 10 - Repartidor", NivelesRol.texto(99, RolEstadistica.REPARTIDOR))
        assertTrue(NivelesRol.texto(3, RolEstadistica.SOLICITANTE).all { it.code < 128 })
    }

    @Test fun el_verde_se_oscurece_con_el_nivel_y_el_texto_siempre_contrasta() {
        val lum = (1..10).map { ColoresNivel.luminancia(ColoresNivel.fondo(it)) }
        assertTrue("más claro → más oscuro", lum.zipWithNext().all { (a, b) -> b < a })
        for (n in 1..10) {
            val l1 = ColoresNivel.luminancia(ColoresNivel.fondo(n)) + 0.05f
            val l2 = ColoresNivel.luminancia(ColoresNivel.texto(n)) + 0.05f
            val ratio = maxOf(l1, l2) / minOf(l1, l2)
            assertTrue("contraste nivel $n = $ratio", ratio >= 4.5f)
        }
    }

    @Test fun solo_cuentan_los_completados_sin_duplicar_y_por_cuenta() {
        val a = EstadisticasPerfil.calcular(
            solicitados = listOf(ped("1", EtapaPedido.COMPLETADO), ped("1", EtapaPedido.COMPLETADO), ped("2", EtapaPedido.CANCELADO),
                ped("3", EtapaPedido.ESPERANDO_CONFIRMACION), ped("4", EtapaPedido.PUBLICADO), ped("5", EtapaPedido.ACEPTADO)),
            entregados = listOf(ped("9", EtapaPedido.COMPLETADO, "2026-12-07T16:00:00Z"), ped("10", EtapaPedido.CANCELADO, "2026-12-07T16:00:00Z")),
            ahoraMs = RachaEntregas.epochMs("2026-12-07T20:00:00Z")!!
        )
        assertEquals(1, a.rescatesPedidos); assertEquals(1, a.entregasCompletadas); assertEquals(1, a.racha)
        // Otro usuario con otras listas del servidor: resultados independientes (sin estado compartido).
        val b = EstadisticasPerfil.calcular(listOf(ped("7", EtapaPedido.COMPLETADO), ped("8", EtapaPedido.COMPLETADO)), emptyList(),
            RachaEntregas.epochMs("2026-12-07T20:00:00Z")!!)
        assertEquals(2, b.rescatesPedidos); assertEquals(0, b.entregasCompletadas); assertEquals(0, b.racha)
        assertEquals(1, a.rescatesPedidos) // a no cambió
        assertEquals(1, b.nivelRepartidor); assertEquals(1, b.nivelSolicitante)
    }

    @Test fun etiquetas_en_singular_y_plural() {
        assertEquals("1 obtenido", EstadisticasPerfil.textoRescates(1))
        assertEquals("2 obtenidos", EstadisticasPerfil.textoRescates(2))
        assertEquals("0 obtenidos", EstadisticasPerfil.textoRescates(0))
        assertEquals("1 día", EstadisticasPerfil.textoRacha(1))
        assertEquals("3 días", EstadisticasPerfil.textoRacha(3))
    }

    @Test fun fechas_y_dias_de_la_semana_son_correctos() {
        assertEquals(1, RachaEntregas.diaSemana(dia(7)))   // lunes
        assertEquals(0, RachaEntregas.diaSemana(dia(13)))  // domingo
        assertEquals(6, RachaEntregas.diaSemana(dia(12)))  // sábado
        assertEquals(0L, RachaEntregas.epochMs("1970-01-01T00:00:00Z"))
        assertEquals(951782400000L, RachaEntregas.epochMs("2000-02-29T00:00:00Z"))
        assertNull(RachaEntregas.epochMs("no es fecha")); assertNull(RachaEntregas.epochMs(null))
        assertNotNull(RachaEntregas.epochMs("2026-12-04T15:00:00.123Z"))
    }

    @Test fun la_zona_de_la_operacion_decide_el_dia_no_el_servidor() {
        // 2026-12-08T03:00Z = lunes 7 a las 21:00 en CDMX → cuenta como lunes.
        val epoch = RachaEntregas.epochMs("2026-12-08T03:00:00Z")!!
        assertEquals(dia(7), RachaEntregas.diaLocal(epoch, mx))
        assertNotEquals(dia(7), RachaEntregas.diaLocal(epoch, TimeZone.getTimeZone("UTC")))
    }

    @Test fun ejemplo_lunes_a_viernes_de_la_especificacion() {
        val lun = dia(7); val mar = dia(8); val mie = dia(9); val jue = dia(10); val vie = dia(11)
        assertEquals(1, RachaEntregas.calcular(setOf(lun), lun))
        assertEquals(2, RachaEntregas.calcular(setOf(lun, mar), mar))
        assertEquals("miércoles sin entrega: congelada", 2, RachaEntregas.calcular(setOf(lun, mar), mie))
        assertEquals("jueves: 3, no 4", 3, RachaEntregas.calcular(setOf(lun, mar, jue), jue))
        assertEquals("viernes sin entrega, pausa", 3, RachaEntregas.calcular(setOf(lun, mar, jue), vie))
    }

    @Test fun dos_dias_habiles_seguidos_sin_entrega_rompen_la_racha() {
        val lun = dia(7); val mar = dia(8); val jue = dia(10)
        // mié y jue sin entrega; hoy es viernes → rota.
        assertEquals(0, RachaEntregas.calcular(setOf(lun, mar), dia(11)))
        // nueva entrega después de romperse: empieza en 1.
        assertEquals(1, RachaEntregas.calcular(setOf(lun, mar, dia(15)), dia(15)))
        assertEquals("martes y miércoles omitidos: reinicia en 1", 1, RachaEntregas.calcular(setOf(lun, jue), jue))
    }

    @Test fun el_fin_de_semana_no_penaliza_ni_congela() {
        val jue = dia(10); val vie = dia(11); val lun = dia(14)
        // jue y vie con entrega, sábado y domingo sin entrega, lunes con entrega → 3 días, sin penalización.
        assertEquals(3, RachaEntregas.calcular(setOf(jue, vie, lun), lun))
        // viernes sin entrega + fin de semana + lunes con entrega: el viernes congela (1), fin de semana no cuenta → no se rompe.
        assertEquals(2, RachaEntregas.calcular(setOf(jue, lun), lun))
        // Hoy lunes sin entrega todavía: no se castiga el día en curso.
        assertEquals(1, RachaEntregas.calcular(setOf(jue), lun))
    }

    @Test fun una_entrega_en_fin_de_semana_cuenta_como_dia_activo_y_varias_el_mismo_dia_cuentan_uno() {
        val vie = dia(11); val sab = dia(12); val lun = dia(14)
        assertEquals(3, RachaEntregas.calcular(setOf(vie, sab, lun), lun))
        val d = RachaEntregas.diaLocal(RachaEntregas.epochMs("2026-12-07T16:00:00Z")!!, mx)
        val r = EstadisticasPerfil.calcular(emptyList(),
            listOf(ped("1", EtapaPedido.COMPLETADO, "2026-12-07T16:00:00Z"), ped("2", EtapaPedido.COMPLETADO, "2026-12-07T19:00:00Z")),
            RachaEntregas.epochMs("2026-12-07T20:00:00Z")!!)
        assertEquals(2, r.entregasCompletadas); assertEquals(1, r.racha); assertTrue(d > 0)
    }

    @Test fun cambio_de_mes_y_de_anio_no_rompen_la_racha() {
        fun d(iso: String) = RachaEntregas.diaLocal(RachaEntregas.epochMs(iso)!!, mx)
        val dic31 = d("2026-12-31T18:00:00Z"); val ene04 = d("2027-01-04T18:00:00Z") // jueves → lunes
        assertEquals(1, RachaEntregas.diaSemana(ene04)); assertEquals(4, RachaEntregas.diaSemana(dic31))
        assertEquals(2, RachaEntregas.calcular(setOf(dic31, ene04), ene04))
    }

    @Test fun sin_entregas_no_hay_racha_ni_inicio_de_sesion_la_activa() {
        assertEquals(0, RachaEntregas.calcular(emptySet(), dia(7)))
        assertTrue(File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/data/estadisticas/EstadisticasPerfil.kt")
            .readText().contains("EtapaPedido.COMPLETADO"))
    }

    @Test fun pantallas_usan_datos_reales_y_el_chip_no_lleva_emoji() {
        fun f(r: String) = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$r").readText()
        val perfil = f("ui/screens/perfil/PerfilScreen.kt")
        for (viejo in listOf("ValoresPerfil.ENTREGAS", "ValoresPerfil.FAVORES", "ValoresPerfil.RESCATES", "ValoresPerfil.VALORACIONES", "ValoresPerfil.NIVEL"))
            assertFalse(viejo, perfil.contains(viejo))
        assertTrue(perfil.contains("rememberResumenPerfil"))
        assertFalse(f("ui/screens/home/HomeScreen.kt").contains("NIVEL_HOME"))
        assertFalse(f("ui/screens/usuario/UsuarioUi.kt").contains("Rescatista"))
    }
}
