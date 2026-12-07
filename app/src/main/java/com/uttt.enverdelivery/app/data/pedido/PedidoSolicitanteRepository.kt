package com.uttt.enverdelivery.app.data.pedido

import com.uttt.enverdelivery.app.data.ubicacion.EtiquetaUbicacion
import com.uttt.enverdelivery.app.data.session.SessionManager

/**
 * Contrato de repositorio del flujo del solicitante (R17).
 * Capacidades deseadas; DEMO y REAL se implementan por separado.
 *
 * Listados: null = error de carga (503/red/sesión); emptyList = sin
 * pedidos. Nunca se rellena una falla con lista vacía ni con datos DEMO.
 */
interface PedidoSolicitanteRepository {
    /** Publica un pedido. REAL: POST /api/v1/orders. */
    suspend fun publicar(pedido: PedidoSolicitante): ResultadoPedidoSolicitante

    /** Consulta el estado actual de un pedido. REAL: GET /orders/{id}. */
    suspend fun consultarEstado(idPedido: String): ResultadoPedidoSolicitante

    /** Lista los pedidos del solicitante. REAL: GET /orders/mine. null = error. */
    suspend fun listarMisPedidos(idUsuario: String): List<PedidoSolicitante>?

    /**
     * Aumenta la recompensa del pedido.
     * REAL: POST /orders/{id}/increase-reward {incremento} + Idempotency-Key
     * (contrato móvil §Rewards). El parámetro es el INCREMENTO (delta positivo),
     * no el total absoluto; el backend devuelve OrderDetail con el cost actual.
     */
    suspend fun aumentarRecompensa(
        idPedido: String,
        incremento: String,
        contexto: SessionManager.ContextoOperacion? = null
    ): ResultadoRecompensa

    /** Aceptación por repartidor (repartidor). REAL: sin contrato hoy. */
    suspend fun aceptar(idPedido: String, idRepartidor: String): ResultadoRecepcion

    /**
     * Pedidos disponibles para tomar (PUBLICADO). FT-11 R2.
     * REAL: GET /orders (feed). null = error de carga.
     */
    suspend fun listarDisponibles(): List<PedidoSolicitante>?

    /**
     * Pedidos ya aceptados por este repartidor (no PUBLICADO).
     * FT-11 R2 / guía §22. REAL: GET /orders/assigned-to-me.
     * null = error de carga; emptyList = sin pedidos asignados.
     */
    suspend fun listarAsignados(idRepartidor: String): List<PedidoSolicitante>?

    /** Comenzar a conseguir producto (repartidor, ACEPTADO→CONSIGUIENDO). FT-11 R4. */
    suspend fun marcarConsiguiendo(idPedido: String): ResultadoRecepcion

    /** Producto conseguido (repartidor). REAL: sin contrato hoy. */
    suspend fun marcarProductoConseguido(idPedido: String): ResultadoRecepcion

    /** En camino (repartidor). REAL: sin contrato hoy. */
    suspend fun marcarEnCamino(idPedido: String): ResultadoRecepcion

    /** Llegada al punto (repartidor, EN_CAMINO→LLEGUE). REAL: sin contrato hoy. */
    suspend fun marcarLlegada(idPedido: String): ResultadoRecepcion

    /** Entrega solicitada al solicitante (repartidor, LLEGUE→ESPERANDO_CONFIRMACION). FT-11 R4. */
    suspend fun marcarEntregado(idPedido: String): ResultadoRecepcion

    /** Confirmación de recepción (solicitante). REAL: confirm-completion (Fase 4). */
    suspend fun confirmarRecepcion(idPedido: String): ResultadoRecepcion

    /** Calificación. REAL: POST /orders/{id}/rating (Fase 4). */
    suspend fun calificar(idPedido: String, estrellas: Int, etiquetas: Set<String>, comentario: String): ResultadoCalificacion

    /**
     * Reporte de problema.
     * REAL: POST /orders/{id}/reports {category,description} (ReportCategory
     * literal exacto). evidenciaUri NO se envía: el contrato actual no tiene
     * mediaId habilitado en reports (proveedor de evidencia deshabilitado).
     */
    suspend fun reportar(idPedido: String, categoria: String, detalle: String, evidenciaUri: String?): ResultadoReporte

    /**
     * Cancelación. REAL: POST /orders/{id}/cancel sin body ni motivo (§21);
     * motivo/detalle se ignoran en REAL (el backend no los soporta).
     */
    suspend fun cancelar(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion

    /** Cancelación por repartidor con motivo (frames 226/228). FT-11 R7. */
    suspend fun cancelarRepartidor(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion

    /** Datos bancarios del repartidor. REAL: sin contrato hoy. */
    suspend fun datosBancariosRepartidor(idRepartidor: String): DatosBancarios?
}

/** Resultado de una operación con id de pedido. */
enum class ModoPedidoFlujo { DEMO, REAL }

/** Selector de modo (patrón RescuerFeedSource.porDefecto). */
object PedidoSolicitanteSource {
    fun porDefecto(esBuildDemo: Boolean = true): PedidoSolicitanteRepository =
        if (esBuildDemo) DemoPedidoRepository() else ApiPedidoSolicitanteRepository()
}

/**
 * Convierte un item del feed/mine a PedidoSolicitante.
 * - Feed público: sin status → Publicado (§15).
 * - mine/detalle con status: mapeo obligatorio vía EstadosBackend;
 *   status desconocido o ausente en mine → null (no inventar etapa).
 */
object PedidoRemotoMapper {
    fun desdeFeed(
        id: String,
        category: String?,
        title: String?,
        cost: String?,
        requesterName: String?,
        faculty: String?,
        status: String? = null,
        is100PercentYours: Boolean? = null,
        imageUrl: String? = null,
        rating: String? = null,
        updatedAt: String? = null
    ): PedidoSolicitante? {
        val etapa = if (status == null) {
            EtapaPedido.PUBLICADO
        } else {
            EstadosBackend.aEtapa(status) ?: return null
        }
        return PedidoSolicitante(
            id = id,
            idUsuario = "",
            categoria = category ?: "",
            titulo = title ?: "",
            tarifa = cost ?: "",
            ubicacionEntrega = faculty ?: "",
            nombreSolicitante = requesterName,
            etapa = etapa,
            esDemo = false,
            esGananciaTotal = is100PercentYours == true,
            imageUrl = imageUrl,
            rating = rating,
            faculty = faculty,
            actualizadoEn = updatedAt
        )
    }

    fun desdeDetalle(
        id: String,
        status: String?,
        category: String?,
        title: String?,
        cost: String?,
        deliveryTime: String?,
        specialInstructions: String?,
        locationDetail: String?,
        locationAddressLabel: String?,
        requesterName: String? = null,
        locationLat: Double? = null,
        locationLng: Double? = null,
        imageUrl: String? = null
    ): PedidoSolicitante? {
        val etapa = EstadosBackend.aEtapa(status) ?: return null
        return PedidoSolicitante(
            id = id,
            idUsuario = "",
            categoria = category ?: "",
            titulo = title ?: "",
            detalles = specialInstructions ?: "",
            tarifa = cost ?: "",
            ubicacionEntrega = locationDetail ?: locationAddressLabel ?: "",
            tiempoEntrega = deliveryTime ?: "",
            nombreSolicitante = requesterName,
            etapa = etapa,
            esDemo = false,
            direccionCampus = locationAddressLabel?.takeIf { it.isNotBlank() },
            imageUrl = imageUrl?.takeIf { it.isNotBlank() },
            latitud = locationLat.takeIf { EtiquetaUbicacion.coordenadasValidas(locationLat, locationLng) },
            longitud = locationLng.takeIf { EtiquetaUbicacion.coordenadasValidas(locationLat, locationLng) }
        )
    }

    fun conservarNombreAlRefrescar(
        anterior: PedidoSolicitante,
        detalle: PedidoSolicitante
    ): PedidoSolicitante = if (anterior.id == detalle.id && detalle.nombreSolicitante.isNullOrBlank()) {
        detalle.copy(nombreSolicitante = anterior.nombreSolicitante)
    } else {
        detalle
    }
}
