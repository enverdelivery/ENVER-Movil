package com.uttt.enverdelivery.app.data.estadisticas

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import java.util.TimeZone

enum class RolEstadistica(val etiqueta: String) { SOLICITANTE("Solicitante"), REPARTIDOR("Repartidor") }

/** Niveles por operaciones exitosas: 1→10; 2 en 10; luego +15 por nivel; máximo 10. */
object NivelesRol {
    const val MAX = 10
    private const val PRIMER_SALTO = 10
    private const val SALTO = 15

    /** Operaciones acumuladas necesarias para ALCANZAR [nivel] (1 → 0, 2 → 10, 3 → 25 …). */
    fun umbral(nivel: Int): Int = if (nivel <= 1) 0 else PRIMER_SALTO + (nivel - 2) * SALTO

    fun nivel(operacionesExitosas: Int): Int {
        val n = operacionesExitosas.coerceAtLeast(0)
        var nivel = 1
        while (nivel < MAX && n >= umbral(nivel + 1)) nivel++
        return nivel
    }

    fun texto(nivel: Int, rol: RolEstadistica): String = "Nivel ${nivel.coerceIn(1, MAX)} - ${rol.etiqueta}"
}

/**
 * Racha por días con al menos una entrega COMPLETADA (repartidor). Reglas:
 *  - Zona horaria operativa: America/Mexico_City (campus de Tula, Hgo.), no la del teléfono.
 *  - Varias entregas el mismo día = un día. Un inicio de sesión no cuenta.
 *  - Lunes a viernes son «días hábiles»: un día hábil sin entrega congela la racha (no suma);
 *    dos días hábiles consecutivos sin entrega (viernes y lunes cuentan como consecutivos) la rompen.
 *  - Sábado y domingo no penalizan ni congelan; si hay entrega esos días, cuentan como un día activo.
 *  - El día en curso sin entrega todavía no cuenta como omitido.
 */
object RachaEntregas {
    private const val DIA_MS = 86_400_000L

    /** Día local (días desde 1970-01-01) para un instante UTC. */
    fun diaLocal(epochMs: Long, zona: TimeZone): Long = Math.floorDiv(epochMs + zona.getOffset(epochMs), DIA_MS)

    /** 0 = domingo … 6 = sábado. */
    fun diaSemana(epochDia: Long): Int = Math.floorMod(epochDia + 4, 7L).toInt()

    fun esFinDeSemana(epochDia: Long): Boolean = diaSemana(epochDia).let { it == 0 || it == 6 }

    fun calcular(diasActivos: Set<Long>, hoy: Long): Int {
        if (diasActivos.isEmpty()) return 0
        val primero = diasActivos.min()
        var racha = 0
        var omitidosSeguidos = 0
        var d = primero
        while (d <= hoy) {
            val activo = d in diasActivos
            when {
                activo -> { racha++; omitidosSeguidos = 0 }
                esFinDeSemana(d) -> Unit
                d == hoy -> Unit
                else -> {
                    omitidosSeguidos++
                    if (omitidosSeguidos >= 2) { racha = 0 }
                }
            }
            d++
        }
        // Una racha rota sigue rota hasta la próxima entrega.
        return if (omitidosSeguidos >= 2) 0 else racha
    }

    /** Parseo de ISO-8601 UTC «2026-12-04T15:00:00Z» (con o sin fracción) a epoch ms; null si no es válido. */
    fun epochMs(iso: String?): Long? {
        val m = ISO.matchEntire(iso?.trim().orEmpty()) ?: return null
        val (y, mo, d, h, mi, s) = m.destructured
        val year = y.toInt(); val month = mo.toInt(); val day = d.toInt()
        if (month !in 1..12 || day !in 1..31) return null
        val yy = if (month <= 2) year - 1 else year
        val era = Math.floorDiv(yy, 400)
        val yoe = yy - era * 400
        val mp = (month + 9) % 12
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        val dias = era * 146097L + doe - 719468L
        return ((dias * 24 + h.toInt()) * 60 + mi.toInt()) * 60_000L + s.toInt() * 1000L
    }

    private val ISO = Regex("""(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.\d+)?Z""")
}

data class ResumenPerfil(
    val entregasCompletadas: Int,
    val rescatesPedidos: Int,
    val racha: Int,
    val nivelSolicitante: Int,
    val nivelRepartidor: Int,
    val puntosSolicitante: Int = rescatesPedidos,
    val puntosRepartidor: Int = entregasCompletadas,
    val penalizaciones: List<PuntosProgreso.Penalizacion> = emptyList()
)

object EstadisticasPerfil {
    val ZONA_CAMPUS: TimeZone = TimeZone.getTimeZone("America/Mexico_City")

    private fun completados(lista: List<PedidoSolicitante>?): List<PedidoSolicitante> =
        lista.orEmpty().filter { it.etapa == EtapaPedido.COMPLETADO && it.id.isNotBlank() }.distinctBy { it.id }

    /**
     * [solicitados] viene de `orders/mine` y [entregados] de `assigned-to-me` (ambos filtrados por el
     * servidor según la cuenta autenticada). Solo cuenta «Completado»; cancelados, publicados y en
     * curso no suman; un mismo pedido se cuenta una sola vez aunque aparezca repetido.
     */
    fun calcular(
        solicitados: List<PedidoSolicitante>?,
        entregados: List<PedidoSolicitante>?,
        ahoraMs: Long,
        zona: TimeZone = ZONA_CAMPUS,
        penalizaciones: List<PuntosProgreso.Penalizacion> = emptyList()
    ): ResumenPerfil {
        val pedidos = completados(solicitados).size
        val entregas = completados(entregados)
        val dias = entregas.mapNotNull { RachaEntregas.epochMs(it.actualizadoEn) }
            .map { RachaEntregas.diaLocal(it, zona) }.toSet()
        return ResumenPerfil(
            entregasCompletadas = entregas.size,
            rescatesPedidos = pedidos,
            racha = RachaEntregas.calcular(dias, RachaEntregas.diaLocal(ahoraMs, zona)),
            nivelSolicitante = PuntosProgreso.nivel(pedidos, penalizaciones, RolEstadistica.SOLICITANTE),
            nivelRepartidor = PuntosProgreso.nivel(entregas.size, penalizaciones, RolEstadistica.REPARTIDOR),
            puntosSolicitante = PuntosProgreso.puntos(pedidos, penalizaciones, RolEstadistica.SOLICITANTE),
            puntosRepartidor = PuntosProgreso.puntos(entregas.size, penalizaciones, RolEstadistica.REPARTIDOR),
            penalizaciones = penalizaciones
        )
    }

    fun textoRescates(n: Int): String = if (n == 1) "1 obtenido" else "$n obtenidos"
    fun textoEntregas(n: Int): String = if (n == 1) "1 entrega" else "$n entregas"
    fun textoRacha(dias: Int): String = if (dias == 1) "1 día" else "$dias días"
}
