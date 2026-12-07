package com.uttt.enverdelivery.app.data.ubicacion

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Posición con marca de tiempo del dispositivo que la midió. Nunca se inventa ni se interpola. */
data class PosicionMedida(
    val lat: Double,
    val lng: Double,
    val precisionMetros: Float?,
    val marcaMs: Long
)

enum class VigenciaUbicacion { SIN_DATO, VIGENTE, OBSOLETA, IMPRECISA }

object SeguimientoUbicacion {
    /** Intervalo de actualización (equilibrio batería/precisión) y umbrales. */
    const val INTERVALO_MS = 10_000L
    const val INTERVALO_MIN_MS = 5_000L
    const val DESPLAZAMIENTO_MIN_M = 10f
    const val OBSOLETA_TRAS_MS = 45_000L
    const val PRECISION_MAX_M = 150f

    fun vigencia(p: PosicionMedida?, ahoraMs: Long): VigenciaUbicacion = when {
        p == null -> VigenciaUbicacion.SIN_DATO
        ahoraMs - p.marcaMs > OBSOLETA_TRAS_MS -> VigenciaUbicacion.OBSOLETA
        p.precisionMetros != null && p.precisionMetros > PRECISION_MAX_M -> VigenciaUbicacion.IMPRECISA
        else -> VigenciaUbicacion.VIGENTE
    }

    /** Solo se comparte/rastrea durante la entrega autorizada (pasos 2–4: aceptado, en camino, llegué). */
    fun rastreoPermitido(etapa: com.uttt.enverdelivery.app.data.pedido.EtapaPedido, asignadoAMi: Boolean): Boolean =
        asignadoAMi && etapa in setOf(
            com.uttt.enverdelivery.app.data.pedido.EtapaPedido.ACEPTADO,
            com.uttt.enverdelivery.app.data.pedido.EtapaPedido.EN_CAMINO,
            com.uttt.enverdelivery.app.data.pedido.EtapaPedido.LLEGUE
        )

    /** Distancia en línea recta (haversine) en metros. No es una ruta. */
    fun distanciaMetros(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    fun textoDistancia(m: Double): String = when {
        m < 1000 -> "${(Math.round(m / 10.0) * 10).coerceAtLeast(10)} m"
        else -> String.format(java.util.Locale.US, "%.1f km", m / 1000.0)
    }

    /** Espera hasta el siguiente ciclo de sondeo contando el tiempo que ya tardó la lectura. */
    fun esperaHastaProximoCiclo(intervaloMs: Long, duracionLecturaMs: Long): Long =
        (intervaloMs - duracionLecturaMs).coerceAtLeast(0L)
}
