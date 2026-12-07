package com.uttt.enverdelivery.app.data.pedido

import kotlinx.coroutines.delay

/**
 * Repositorio DEMO en memoria por cuenta (FT-10). Sin red, sin endpoints.
 * Los pedidos persisten en memoria mientras vive el proceso y se aíslan por
 * cuenta mediante la clave que le pasa el store.
 */
class DemoPedidoRepository : PedidoSolicitanteRepository {

    private val pedidos = mutableMapOf<String, PedidoSolicitante>()
    private val calificacionesEnviadas = mutableSetOf<String>()
    private val reportesEnviados = mutableSetOf<String>()

    companion object {
        /** Datos DEMO claramente ficticios: nunca son datos reales de una persona. */
        const val NOMBRE_REPARTIDOR_DEMO = "Compañero Demo"
        const val TELEFONO_DEMO = "5500000000"
        const val CLABE_DEMO = "012345678901234567"
    }

    override suspend fun publicar(pedido: PedidoSolicitante): ResultadoPedidoSolicitante {
        delay(150) // simulación honesta de latencia, no de éxito de servidor
        val publicado = pedido.copy(
            id = pedido.id.ifBlank { "demo-${System.currentTimeMillis()}" },
            esDemo = true
        )
        pedidos[publicado.id] = publicado
        return ResultadoPedidoSolicitante.Publicado(publicado)
    }

    override suspend fun consultarEstado(idPedido: String): ResultadoPedidoSolicitante {
        val p = pedidos[idPedido] ?: return ResultadoPedidoSolicitante.Error("Pedido no encontrado.")
        return ResultadoPedidoSolicitante.Publicado(p)
    }

    override suspend fun listarMisPedidos(idUsuario: String): List<PedidoSolicitante>? =
        pedidos.values.filter { it.idUsuario == idUsuario }.sortedByDescending { it.id }

    override suspend fun listarDisponibles(): List<PedidoSolicitante>? =
        pedidos.values.filter { it.etapa == EtapaPedido.PUBLICADO }.sortedByDescending { it.id }

    override suspend fun listarAsignados(idRepartidor: String): List<PedidoSolicitante>? =
        pedidos.values.filter {
            it.idRepartidor == idRepartidor &&
                it.etapa != EtapaPedido.PUBLICADO &&
                ClassificadorActivos.esActivo(it.etapa)
        }.sortedByDescending { it.id }

    override suspend fun aumentarRecompensa(
        idPedido: String,
        incremento: String,
        contexto: com.uttt.enverdelivery.app.data.session.SessionManager.ContextoOperacion?
    ): ResultadoRecompensa {
        val p = pedidos[idPedido] ?: return ResultadoRecompensa.Error("Pedido no encontrado.")
        // Mismo semántica que el contrato: el parámetro es un delta positivo.
        when (val r = LogicaRecompensa.calcular(p.tarifa, incremento)) {
            is ResultadoRecompensa.Error -> return r
            is ResultadoRecompensa.Ok -> {
                pedidos[idPedido] = p.copy(tarifa = r.nuevoTotal)
                return r
            }
            ResultadoRecompensa.SinContrato -> return ResultadoRecompensa.SinContrato
        }
    }

    /**
     * Aplica una transición validando máquina + rol (FT-11 R1).
     * Un segundo toque llega con la etapa ya avanzada → transición inválida/redundante.
     */
    private fun aplicar(
        idPedido: String,
        a: EtapaPedido,
        rol: RolTransicion,
        extra: (PedidoSolicitante) -> PedidoSolicitante = { it }
    ): ResultadoRecepcion {
        val p = pedidos[idPedido] ?: return ResultadoRecepcion.Error("Pedido no encontrado.")
        when (val v = TransicionesPedido.valida(p.etapa, a, rol)) {
            is TransicionResultante.Bloqueada -> return ResultadoRecepcion.Error(v.motivo)
            TransicionResultante.Permitida -> Unit
        }
        pedidos[idPedido] = extra(p.copy(etapa = a))
        return ResultadoRecepcion.Ok
    }

    override suspend fun aceptar(idPedido: String, idRepartidor: String): ResultadoRecepcion {
        val p = pedidos[idPedido] ?: return ResultadoRecepcion.Error("Pedido no encontrado.")
        val id = idRepartidor.ifBlank { NOMBRE_REPARTIDOR_DEMO }
        if (p.idRepartidor != null && p.idRepartidor != id) {
            return ResultadoRecepcion.Error("Este pedido ya fue tomado por otro repartidor.")
        }
        return aplicar(idPedido, EtapaPedido.ACEPTADO, RolTransicion.REPARTIDOR) {
            it.copy(
                idRepartidor = id,
                nombreRepartidor = NOMBRE_REPARTIDOR_DEMO,
                telefonoRepartidor = TELEFONO_DEMO,
                datosBancariosRepartidor = DatosBancarios(
                    titular = NOMBRE_REPARTIDOR_DEMO,
                    clabe = CLABE_DEMO,
                    tarjeta = null,
                    cuenta = null
                )
            )
        }
    }

    override suspend fun marcarConsiguiendo(idPedido: String): ResultadoRecepcion =
        aplicar(idPedido, EtapaPedido.CONSIGUIENDO, RolTransicion.REPARTIDOR)

    override suspend fun marcarProductoConseguido(idPedido: String): ResultadoRecepcion =
        aplicar(idPedido, EtapaPedido.PRODUCTO_CONSEGUIDO, RolTransicion.REPARTIDOR)

    override suspend fun marcarEnCamino(idPedido: String): ResultadoRecepcion =
        aplicar(idPedido, EtapaPedido.EN_CAMINO, RolTransicion.REPARTIDOR)

    override suspend fun marcarLlegada(idPedido: String): ResultadoRecepcion =
        aplicar(idPedido, EtapaPedido.LLEGUE, RolTransicion.REPARTIDOR)

    override suspend fun marcarEntregado(idPedido: String): ResultadoRecepcion =
        aplicar(idPedido, EtapaPedido.ESPERANDO_CONFIRMACION, RolTransicion.REPARTIDOR)

    override suspend fun confirmarRecepcion(idPedido: String): ResultadoRecepcion {
        val p = pedidos[idPedido] ?: return ResultadoRecepcion.Error("Pedido no encontrado.")
        if (!LogicaRecepcion.puedeConfirmar(p.etapa)) {
            return ResultadoRecepcion.Error("El pedido no está listo para confirmar recepción.")
        }
        // FT-11 R1: la confirmación es SIEMPRE del solicitante.
        return aplicar(idPedido, EtapaPedido.COMPLETADO, RolTransicion.SOLICITANTE)
    }

    override suspend fun calificar(
        idPedido: String,
        estrellas: Int,
        etiquetas: Set<String>,
        comentario: String
    ): ResultadoCalificacion {
        if (idPedido in calificacionesEnviadas) return ResultadoCalificacion.Ok
        val errores = LogicaCalificacion.validar(estrellas, etiquetas, comentario)
        if (errores.isNotEmpty()) return ResultadoCalificacion.Error(errores.first())
        pedidos[idPedido]?.let { pedidos[idPedido] = it.copy(estrellas = estrellas) }
        calificacionesEnviadas.add(idPedido)
        return ResultadoCalificacion.Ok
    }

    override suspend fun reportar(
        idPedido: String,
        categoria: String,
        detalle: String,
        evidenciaUri: String?
    ): ResultadoReporte {
        val errores = LogicaReporte.validar(categoria, detalle)
        if (errores.isNotEmpty()) return ResultadoReporte.Error(errores.first())
        reportesEnviados.add(idPedido)
        return ResultadoReporte.Ok
    }

    override suspend fun cancelar(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion {
        val p = pedidos[idPedido] ?: return ResultadoCancelacion.Error("Pedido no encontrado.")
        if (!LogicaCancelacion.puedeCancelar(p.etapa)) {
            return ResultadoCancelacion.Error(LogicaCancelacion.motivoNoDisponible(p.etapa) ?: "No se puede cancelar.")
        }
        val v = TransicionesPedido.valida(p.etapa, EtapaPedido.CANCELADO, RolTransicion.SOLICITANTE)
        if (v is TransicionResultante.Bloqueada) return ResultadoCancelacion.Error(v.motivo)
        pedidos[idPedido] = p.copy(
            etapa = EtapaPedido.CANCELADO,
            motivoCancelacion = motivo,
            canceladoPor = RolCancelacion.SOLICITANTE
        )
        return ResultadoCancelacion.Ok
    }

    override suspend fun cancelarRepartidor(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion {
        val p = pedidos[idPedido] ?: return ResultadoCancelacion.Error("Pedido no encontrado.")
        val asignado = p.idRepartidor != null
        if (!LogicaCancelacionRepartidor.puedeCancelar(p.etapa, asignado)) {
            return ResultadoCancelacion.Error(
                LogicaCancelacionRepartidor.motivoNoDisponible(p.etapa, asignado) ?: "No se puede cancelar."
            )
        }
        val erroresMotivo = MotivosCancelacionRepartidor.validar(motivo, detalle)
        if (erroresMotivo.isNotEmpty()) return ResultadoCancelacion.Error(erroresMotivo.first())
        val v = TransicionesPedido.valida(p.etapa, EtapaPedido.CANCELADO, RolTransicion.REPARTIDOR)
        if (v is TransicionResultante.Bloqueada) return ResultadoCancelacion.Error(v.motivo)
        pedidos[idPedido] = p.copy(
            etapa = EtapaPedido.CANCELADO,
            motivoCancelacion = motivo,
            canceladoPor = RolCancelacion.REPARTIDOR
        )
        return ResultadoCancelacion.Ok
    }

    override suspend fun datosBancariosRepartidor(idRepartidor: String): DatosBancarios? =
        DatosBancarios(
            titular = NOMBRE_REPARTIDOR_DEMO,
            clabe = CLABE_DEMO,
            tarjeta = null,
            cuenta = null
        )

    /** Driver de escenario (solo DEMO): avanza etapas para probar el flujo. */
    fun escenarioAvanzar(idPedido: String, hasta: EtapaPedido): Boolean {
        val p = pedidos[idPedido] ?: return false
        pedidos[idPedido] = p.copy(etapa = hasta)
        return true
    }

    fun obtener(idPedido: String): PedidoSolicitante? = pedidos[idPedido]
}
