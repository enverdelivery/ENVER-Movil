package com.uttt.enverdelivery.app.data.pedido

import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Store en memoria por cuenta del flujo del solicitante (FT-10).
 * Aislamiento por cuenta siguiendo el patrón de RescuerAccountKey.
 * `revision` permite a la UI observar cambios sin polling.
 */
class PedidoSolicitanteStore(
    private val claveCuenta: String?,
    private val registro: RegistroMarcas? = null
) {

    private val pedidos = mutableListOf<PedidoSolicitante>()
    private val calificacionesEnviadas = mutableSetOf<String>().also { s ->
        if (claveCuenta != null) registro?.cargar(claveCuenta, TIPO_CALIFICACION)?.let(s::addAll)
    }
    private val reportesEnviados = mutableSetOf<String>()

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private fun notificar() { _revision.value = _revision.value + 1 }

    fun clave(): String? = claveCuenta

    fun pedidosActivos(): List<PedidoSolicitante> =
        pedidos.filter { ClassificadorActivos.esActivo(it.etapa) }

    fun todos(): List<PedidoSolicitante> = pedidos.toList()

    fun agregar(pedido: PedidoSolicitante) {
        if (pedidos.none { it.id == pedido.id }) {
            pedidos.add(pedido)
            notificar()
        }
    }

    fun actualizar(pedido: PedidoSolicitante) {
        val idx = pedidos.indexOfFirst { it.id == pedido.id }
        if (idx >= 0) pedidos[idx] = pedido else pedidos.add(pedido)
        notificar()
    }

    /** El anterior pertenece al detalle visible, ligado a este contexto desde su apertura. */
    internal fun actualizarProyeccionRepartidor(
        sesiones: SessionManager,
        contexto: SessionManager.ContextoOperacion,
        anterior: PedidoSolicitante,
        detalle: PedidoSolicitante,
        mostrar: (PedidoSolicitante) -> Unit
    ) {
        if (anterior.id != detalle.id) return
        sesiones.aplicarSiVigente(contexto) {
            val actualizado = PedidoRepartidorMapper.conservarNombre(anterior, detalle)
            actualizar(actualizado)
            mostrar(actualizado)
        }
    }

    fun obtener(idPedido: String): PedidoSolicitante? = pedidos.firstOrNull { it.id == idPedido }

    fun calificacionYaEnviada(idPedido: String): Boolean = idPedido in calificacionesEnviadas
    fun marcarCalificacionEnviada(idPedido: String) {
        if (calificacionesEnviadas.add(idPedido)) {
            if (claveCuenta != null) registro?.agregar(claveCuenta, TIPO_CALIFICACION, idPedido)
            notificar()
        }
    }

    fun reporteYaEnviado(idPedido: String): Boolean = idPedido in reportesEnviados
    fun marcarReporteEnviado(idPedido: String) {
        if (reportesEnviados.add(idPedido)) notificar()
    }

    fun limpiar() {
        pedidos.clear()
        calificacionesEnviadas.clear()
        reportesEnviados.clear()
        notificar()
    }
}

internal const val TIPO_CALIFICACION = "calificacion"

object PedidoSolicitanteStoreFactory {
    fun crear(token: String?, identidad: Identidad?, registro: RegistroMarcas? = null): PedidoSolicitanteStore {
        val clave = RescuerAccountKey.from(token, identidad)
        return PedidoSolicitanteStore(clave, registro)
    }
}
