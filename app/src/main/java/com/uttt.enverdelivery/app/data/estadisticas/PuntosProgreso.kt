package com.uttt.enverdelivery.app.data.estadisticas

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.RegistroMarcas

/**
 * ÚNICA regla de puntuación de progreso/confiabilidad (no confundir con las estrellas):
 *
 *  - Cada operación EXITOSA (pedido «Completado», por rol) suma 1 punto. Por eso los umbrales de
 *    nivel (10, 25, 40…) son «10 puntos para el nivel 2 y 15 más por cada nivel siguiente».
 *  - Cancelar un pedido DESPUÉS de que fue aceptado resta entre 10 y 20 puntos según la etapa
 *    alcanzada (más tarde = más grave): Aceptado 10 · En camino 15 · Llegué/Esperando 20.
 *  - Cancelar antes de la aceptación (Publicado) NO penaliza. Un error técnico o un rechazo del
 *    servidor NO penaliza (solo se registra tras una cancelación confirmada con 2xx).
 *  - Una penalización se identifica por (pedido, rol): no se aplica dos veces.
 *  - Los puntos nunca bajan de 0; el nivel sale de [NivelesRol] (1..10) y puede subir o bajar.
 *
 * Esta regla es LOCAL: el contrato C2 no expone puntos, penalizaciones ni quién canceló. Ver
 * docs/AUDITORIA_FOTOS_MAPAS_REPUTACION.md (preguntas a Backend).
 */
object PuntosProgreso {
    const val PUNTOS_POR_EXITO = 1
    const val PENALIZACION_MIN = 10
    const val PENALIZACION_MAX = 20

    data class Penalizacion(
        val idPedido: String,
        val rol: RolEstadistica,
        val etapa: EtapaPedido,
        val puntos: Int,
        val motivo: String
    )

    /** null = no sancionable (p. ej. aún Publicado). */
    fun penalizacionPorEtapa(etapa: EtapaPedido): Int? = when (etapa) {
        EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO, EtapaPedido.PRODUCTO_CONSEGUIDO -> 10
        EtapaPedido.EN_CAMINO -> 15
        EtapaPedido.LLEGUE, EtapaPedido.ENTREGA_PENDIENTE, EtapaPedido.ESPERANDO_CONFIRMACION -> 20
        else -> null
    }

    fun nuevaPenalizacion(idPedido: String, rol: RolEstadistica, etapa: EtapaPedido, motivo: String): Penalizacion? {
        val puntos = penalizacionPorEtapa(etapa) ?: return null
        if (idPedido.isBlank()) return null
        return Penalizacion(idPedido, rol, etapa, puntos.coerceIn(PENALIZACION_MIN, PENALIZACION_MAX), motivo)
    }

    /** Puntos = éxitos − penalizaciones del rol (sin duplicar por pedido), mínimo 0. */
    fun puntos(exitosas: Int, penalizaciones: Collection<Penalizacion>, rol: RolEstadistica): Int {
        val perdidos = penalizaciones.filter { it.rol == rol }.distinctBy { it.idPedido }.sumOf { it.puntos }
        return (exitosas.coerceAtLeast(0) * PUNTOS_POR_EXITO - perdidos).coerceAtLeast(0)
    }

    fun nivel(exitosas: Int, penalizaciones: Collection<Penalizacion>, rol: RolEstadistica): Int =
        NivelesRol.nivel(puntos(exitosas, penalizaciones, rol))
}

/** Libro de penalizaciones por cuenta (persistente en el dispositivo; idempotente por pedido+rol). */
class LibroPenalizaciones(private val registro: RegistroMarcas) {
    private companion object { const val TIPO = "penalizacion" }

    fun listar(cuenta: String?): List<PuntosProgreso.Penalizacion> {
        if (cuenta == null) return emptyList()
        return registro.cargar(cuenta, TIPO).mapNotNull(::decodificar)
    }

    /** true si se registró; false si ya existía (no se penaliza dos veces) o no hay cuenta. */
    fun registrar(cuenta: String?, p: PuntosProgreso.Penalizacion): Boolean {
        if (cuenta == null) return false
        if (listar(cuenta).any { it.idPedido == p.idPedido && it.rol == p.rol }) return false
        registro.agregar(cuenta, TIPO, "${p.idPedido}|${p.rol.name}|${p.etapa.name}|${p.puntos}|${p.motivo.replace('|', ' ')}")
        return true
    }

    private fun decodificar(s: String): PuntosProgreso.Penalizacion? {
        val partes = s.split('|', limit = 5)
        if (partes.size < 4) return null
        val rol = runCatching { RolEstadistica.valueOf(partes[1]) }.getOrNull() ?: return null
        val etapa = runCatching { EtapaPedido.valueOf(partes[2]) }.getOrNull() ?: return null
        val puntos = partes[3].toIntOrNull()?.takeIf { it in PuntosProgreso.PENALIZACION_MIN..PuntosProgreso.PENALIZACION_MAX } ?: return null
        return PuntosProgreso.Penalizacion(partes[0], rol, etapa, puntos, partes.getOrElse(4) { "" })
    }
}

/** Punto de unión con la app: registra la penalización SOLO tras una cancelación confirmada (2xx). */
object PenalizacionesCancelacion {
    fun registrar(context: android.content.Context, pedido: com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante,
                  resultado: com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion): Boolean {
        if (resultado != com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion.Ok) return false
        val cuenta = com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey.from(
            com.uttt.enverdelivery.app.data.AuthGraph.tokenActual(context),
            com.uttt.enverdelivery.app.data.AuthGraph.identidad(context))
        val p = PuntosProgreso.nuevaPenalizacion(pedido.id, RolEstadistica.SOLICITANTE, pedido.etapa,
            "Cancelación tras aceptar") ?: return false
        return LibroPenalizaciones(com.uttt.enverdelivery.app.data.pedido.PrefsRegistroMarcas(context)).registrar(cuenta, p)
    }
}
