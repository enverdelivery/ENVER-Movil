package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.estadisticas.NivelesRol
import com.uttt.enverdelivery.app.data.estadisticas.PuntosProgreso
import com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante

// «Mi calidad de repartidor». Puro y JVM-testable. Toda la puntuación sale de PuntosProgreso (única
// regla): ya NO existe el esquema anterior +30/+20/−10 que contradecía a los niveles. Las ESTRELLAS
// (valoración de los alumnos) son un dato aparte y solo se muestran si el servidor las entrega.

/** Regla visible para el usuario. [calculable]=false → informativa. */
data class ReglaReputacion(
    val titulo: String,
    val descripcion: String,
    val puntos: String,
    val calculable: Boolean,
    val detalle: String
)

/** Una entrega completada, con datos reales. */
data class RescateResumen(
    val idPedido: String,
    val titulo: String,
    val ubicacion: String,
    val puntosTexto: String
)

data class ResumenReputacion(
    val entregasCompletadas: Int,
    val cancelacionesPenalizadas: Int,
    val puntos: Int,
    val nivel: Int,
    /** Puntos necesarios para el siguiente nivel; null en el nivel máximo. */
    val puntosSiguienteNivel: Int?,
    /** Promedio de estrellas del servidor; null = el servidor no lo entrega todavía. */
    val valoracion: Double?,
    /** Promedio/5 en porcentaje entero (1★=20 … 5★=100); null si el servidor no entrega valoración. */
    val porcentajeEstrellas: Int? = null,
    /** Número de valoraciones; null mientras el contrato no lo exponga (no se inventa). */
    val cantidadValoraciones: Int? = null,
    /** null = sin denominador (no se muestra un porcentaje inventado). */
    val tasaCumplimiento: Double?,
    val penalizaciones: List<PuntosProgreso.Penalizacion>,
    val ultimosRescates: List<RescateResumen>
)

/**
 * Reputación por ESTRELLAS (independiente de los puntos de progreso). Escala: 1★=20 %, 2★=40 %,
 * 3★=60 %, 4★=80 %, 5★=100 %; con varias valoraciones se usa el promedio real / 5 (4.7 → 94 %).
 */
object ReputacionEstrellas {
    fun promedioValido(promedio: Double?): Double? = promedio?.takeIf { !it.isNaN() && it in 1.0..5.0 }

    fun porcentaje(promedio: Double?): Int? = promedioValido(promedio)?.let { Math.round(it / 5.0 * 100.0).toInt() }

    fun textoPromedio(promedio: Double): String = String.format(java.util.Locale.US, "%.1f de 5", promedio)

    /** Convierte el texto del servidor (p. ej. "4.7") en promedio; null si no es un número válido. */
    fun desdeTexto(texto: String?): Double? = promedioValido(texto?.trim()?.replace(',', '.')?.toDoubleOrNull())
}

object ReputacionRepartidor {
    val REGLAS = listOf(
        ReglaReputacion(
            titulo = "Entrega completada",
            descripcion = "El solicitante confirmó la entrega",
            puntos = "+${PuntosProgreso.PUNTOS_POR_EXITO}",
            calculable = true,
            detalle = "Cada entrega finalizada con éxito suma ${PuntosProgreso.PUNTOS_POR_EXITO} punto. " +
                "Con 10 puntos subes al nivel 2 y necesitas 15 más por cada nivel siguiente."
        ),
        ReglaReputacion(
            titulo = "Cancelar después de aceptar",
            descripcion = "Afecta el tiempo del solicitante",
            puntos = "−10 a −20",
            calculable = true,
            detalle = "Aceptado: −10 · En camino: −15 · Llegué o esperando confirmación: −20. " +
                "No se penaliza cancelar antes de aceptar, ni los errores técnicos, y nunca dos veces el mismo pedido."
        ),
        ReglaReputacion(
            titulo = "Valoración de los alumnos",
            descripcion = "Estrellas que recibes",
            puntos = "★",
            calculable = false,
            detalle = "Las estrellas son tu reputación y no cambian tus puntos de nivel. Se muestran cuando el servidor las entrega."
        )
    )

    /** [entregas] = lista `assigned-to-me` del servidor; [penalizaciones] = las del rol repartidor. */
    fun resumir(
        entregas: List<PedidoSolicitante>,
        penalizaciones: List<PuntosProgreso.Penalizacion>,
        valoracion: Double? = null,
        cantidadValoraciones: Int? = null
    ): ResumenReputacion {
        val completadas = entregas.filter { it.etapa == EtapaPedido.COMPLETADO && it.id.isNotBlank() }.distinctBy { it.id }
        val mias = penalizaciones.filter { it.rol == RolEstadistica.REPARTIDOR }.distinctBy { it.idPedido }
        val puntos = PuntosProgreso.puntos(completadas.size, mias, RolEstadistica.REPARTIDOR)
        val nivel = NivelesRol.nivel(puntos)
        val total = completadas.size + mias.size
        return ResumenReputacion(
            entregasCompletadas = completadas.size,
            cancelacionesPenalizadas = mias.size,
            puntos = puntos,
            nivel = nivel,
            puntosSiguienteNivel = if (nivel >= NivelesRol.MAX) null else NivelesRol.umbral(nivel + 1),
            valoracion = ReputacionEstrellas.promedioValido(valoracion),
            porcentajeEstrellas = ReputacionEstrellas.porcentaje(valoracion),
            cantidadValoraciones = cantidadValoraciones?.takeIf { it >= 0 && ReputacionEstrellas.promedioValido(valoracion) != null },
            tasaCumplimiento = if (total == 0) null else completadas.size.toDouble() / total,
            penalizaciones = mias,
            ultimosRescates = completadas.sortedByDescending { it.actualizadoEn.orEmpty() }.take(3).map {
                RescateResumen(it.id, it.titulo.ifBlank { it.categoria }, it.ubicacionEntrega, "+${PuntosProgreso.PUNTOS_POR_EXITO}")
            }
        )
    }
}
