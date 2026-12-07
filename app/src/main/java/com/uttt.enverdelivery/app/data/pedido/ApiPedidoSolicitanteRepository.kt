package com.uttt.enverdelivery.app.data.pedido

import com.uttt.enverdelivery.app.data.OrdersRepository
import com.uttt.enverdelivery.app.data.ResultadoPedido
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.remote.ProblemaHttp
import com.uttt.enverdelivery.app.data.remote.ProblemasHttp
import com.uttt.enverdelivery.app.data.remote.RecuperacionHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.math.BigInteger
import java.util.UUID
import kotlin.coroutines.coroutineContext

/**
 * Repositorio REAL del flujo del solicitante (FT-12 Fases 2–4).
 * - publicar → OrdersRepository (Idempotency-Key + response.id + ubicación).
 * - feed/mine/detalle/cancel → OrdersApi (guía §15–§21).
 * - accept/start/arrive/request/confirm → DeliveryApi (guía §23, sin body).
 * - rating → DeliveryApi.calificar (guía §27, score int 1–5).
 * - recompensa → DeliveryApi.aumentarRecompensa (increase-reward + Idempotency-Key).
 * - reporte → DeliveryApi.reportar (ReportCategory literal exacto; sin mediaId).
 * - Operaciones sin endpoint en el contrato (cancel repartidor, estados
 *   internos CONSIGUIENDO/PRODUCTO_CONSEGUIDO D4) → SinContrato.
 * - Listados: null = error (503/red/sesión); emptyList = sin pedidos.
 * - cancelar ignora motivo/detalle: el backend no los acepta (§21).
 */
class ApiPedidoSolicitanteRepository(
    private val ordersRepository: OrdersRepository? = null,
    private val ordersApi: OrdersApi? = null,
    private val deliveryApi: DeliveryApi? = null,
    private val tokenProvider: () -> String? = { null },
    private val sesiones: SessionManager? = null,
    private val usuarios: UsersApi? = null
) : PedidoSolicitanteRepository {

    companion object {
        /** Tope defensivo de páginas por listado (cursor opaco §16). */
        private const val MAX_PAGINAS = 10
        private val ID_ACCEPT = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    }

    internal fun nuevaPublicacion(contexto: SessionManager.ContextoOperacion): OrdersRepository.Publicacion? =
        ordersRepository?.nuevaPublicacion(contexto)

    private val publicacionHeredadaGuard = Mutex()
    private var publicacionHeredada: OrdersRepository.Publicacion? = null
    private var generacionPublicacionHeredada: Any? = null

    // Compatibilidad hasta T5.3: la llamada existente publica sin foto. No
    // convierte un segundo toque en reenvío ni permite sustituir un POST incierto.
    override suspend fun publicar(pedido: PedidoSolicitante): ResultadoPedidoSolicitante {
        val gestor = sesiones ?: return ResultadoPedidoSolicitante.SinContrato
        val contexto = gestor.capturarOperacion()
            ?: return ResultadoPedidoSolicitante.Error("Inicia sesión para publicar tu pedido.")
        if (!publicacionHeredadaGuard.tryLock()) {
            return ResultadoPedidoSolicitante.Error("Espera a que termine la publicación anterior.")
        }
        try {
            if (generacionPublicacionHeredada !== contexto.generacion) {
                publicacionHeredada = null
                generacionPublicacionHeredada = contexto.generacion
            }
            val flujo = publicacionHeredada ?: nuevaPublicacion(contexto)?.also { publicacionHeredada = it }
                ?: return ResultadoPedidoSolicitante.SinContrato
            val r = flujo.publicar(pedido, AdjuntoPublicacion.SinFoto, adjuntoRevisado = true)
            if (!gestor.esVigente(contexto)) {
                return ResultadoPedidoSolicitante.Error("Inicia sesión para publicar tu pedido.")
            }
            return when (r) {
                is ResultadoPedido.Exito -> {
                    publicacionHeredada = null
                    ResultadoPedidoSolicitante.Publicado(pedido.copy(id = r.id, esDemo = false))
                }
                is ResultadoPedido.Rechazado -> ResultadoPedidoSolicitante.Error(r.mensaje)
                ResultadoPedido.Conflicto, is ResultadoPedido.Incierto ->
                    ResultadoPedidoSolicitante.Error("No pudimos confirmar el pedido. Revisa tus pedidos antes de volver a publicar.")
                else -> ResultadoPedidoSolicitante.Error("No pudimos publicar el pedido.")
            }
        } finally {
            publicacionHeredadaGuard.unlock()
        }
    }

    override suspend fun consultarEstado(idPedido: String): ResultadoPedidoSolicitante =
        withContext(Dispatchers.IO) {
            val api = ordersApi ?: return@withContext ResultadoPedidoSolicitante.SinContrato
            val token = tokenProvider()
                ?: return@withContext ResultadoPedidoSolicitante.Error(
                    "Inicia sesión para ver el pedido."
                )
            when (val r = api.detalle(token, idPedido)) {
                is OrdersApi.ResultadoDetalle.Ok -> {
                    val mapeado = PedidoRemotoMapper.desdeDetalle(
                        id = r.detalle.id ?: idPedido,
                        status = r.detalle.status,
                        category = r.detalle.category,
                        title = r.detalle.title,
                        cost = r.detalle.cost,
                        deliveryTime = r.detalle.deliveryTime,
                        specialInstructions = r.detalle.specialInstructions,
                        locationDetail = r.detalle.locationDetail,
                        locationAddressLabel = r.detalle.locationAddressLabel,
                        requesterName = r.detalle.requesterName,
                        locationLat = r.detalle.locationLat,
                        locationLng = r.detalle.locationLng,
                        imageUrl = r.detalle.imageUrl
                    )
                    if (mapeado != null) {
                        ResultadoPedidoSolicitante.Publicado(mapeado)
                    } else {
                        // Estado desconocido: no inventar etapa (§4).
                        ResultadoPedidoSolicitante.Error(
                            mensajeDeProblema(null, r.detalle.status)
                        )
                    }
                }
                is OrdersApi.ResultadoDetalle.Error ->
                    ResultadoPedidoSolicitante.Error(mensajeDeProblema(r.problema, null))
                is OrdersApi.ResultadoDetalle.Red ->
                    ResultadoPedidoSolicitante.Error(mensajeDeRed(r.tipo))
            }
        }

    /** Lectura del pedido ya abierto, sin cambiar de credencial ni de destino. */
    internal suspend fun refrescarDetalleRepartidor(
        contexto: SessionManager.ContextoOperacion,
        id: String
    ): PedidoSolicitante? = withContext(Dispatchers.IO) {
        val gestor = sesiones ?: return@withContext null
        val api = ordersApi ?: return@withContext null
        if (!ID_ACCEPT.matches(id) || id == "00000000-0000-0000-0000-000000000000") return@withContext null
        val respuesta = gestor.despacharSiVigente(contexto) { api.leerDetalleExacto(it, id) }
            ?: return@withContext null
        if (!gestor.esVigente(contexto)) return@withContext null
        val d = api.detalleExacto(respuesta, id) ?: return@withContext null
        PedidoRemotoMapper.desdeDetalle(
            id, d.status, d.category, d.title, d.cost, d.deliveryTime,
            d.specialInstructions, d.locationDetail, d.locationAddressLabel, d.requesterName, d.locationLat, d.locationLng, d.imageUrl
        )
    }

    internal sealed interface ResultadoAviso {
        data class Abierto(val pedido: PedidoSolicitante) : ResultadoAviso
        data object NoDisponible : ResultadoAviso
        data object NoAutenticado : ResultadoAviso
        data object Descartado : ResultadoAviso
    }

    internal suspend fun resolverAviso(
        contexto: SessionManager.ContextoOperacion,
        id: String,
        delSolicitante: Boolean,
        eventoVigente: () -> Boolean
    ): ResultadoAviso = withContext(Dispatchers.IO) {
        val gestor = sesiones ?: return@withContext ResultadoAviso.Descartado
        val api = ordersApi ?: return@withContext ResultadoAviso.NoDisponible
        if (!ID_ACCEPT.matches(id) || id == "00000000-0000-0000-0000-000000000000") {
            return@withContext ResultadoAviso.NoDisponible
        }
        val trabajo = coroutineContext
        fun vigente(): Boolean {
            trabajo.ensureActive()
            return eventoVigente() && gestor.esVigente(contexto)
        }
        fun leer(peticion: (String) -> EnverHttp.Respuesta): EnverHttp.Respuesta? {
            if (!vigente()) return null
            return gestor.despacharSiVigente(contexto, peticion)?.takeIf { vigente() }
        }
        fun fallo(r: EnverHttp.Respuesta) = if (r.httpStatus == 401) ResultadoAviso.NoAutenticado
            else ResultadoAviso.NoDisponible

        val detalle = leer { api.leerDetalleAviso(it, id) } ?: return@withContext ResultadoAviso.Descartado
        val d = api.detalleDeAviso(detalle, id) ?: return@withContext fallo(detalle)
        val pedido = PedidoRemotoMapper.desdeDetalle(
            checkNotNull(d.id), d.status, d.category, d.title, d.cost, d.deliveryTime,
            d.specialInstructions, d.locationDetail, d.locationAddressLabel, d.requesterName, d.locationLat, d.locationLng, d.imageUrl
        ) ?: return@withContext ResultadoAviso.NoDisponible

        if (!delSolicitante && pedido.etapa == EtapaPedido.CANCELADO) return@withContext ResultadoAviso.NoDisponible
        if (delSolicitante || pedido.etapa != EtapaPedido.PUBLICADO) {
            var cursor: String? = null
            val visitados = mutableSetOf<String>()
            var encontrado = false
            for (pagina in 1..MAX_PAGINAS) {
                val r = leer { api.leerVinculoAviso(it, delSolicitante, cursor) }
                    ?: return@withContext ResultadoAviso.Descartado
                val vinculo = api.vinculoDeAviso(r, id) ?: return@withContext fallo(r)
                if (vinculo.encontrado) {
                    encontrado = true
                    break
                }
                cursor = vinculo.cursor?.takeIf { visitados.add(it) }
                    ?: return@withContext ResultadoAviso.NoDisponible
            }
            if (!encontrado) return@withContext ResultadoAviso.NoDisponible
        }
        if (vigente()) ResultadoAviso.Abierto(pedido) else ResultadoAviso.Descartado
    }

    override suspend fun listarMisPedidos(idUsuario: String): List<PedidoSolicitante>? =
        withContext(Dispatchers.IO) {
            val api = ordersApi ?: return@withContext emptyList()
            val token = tokenProvider() ?: return@withContext null
            // Paginación por cursor (§16/§20): sigue nextCursor hasta agotar
            // o un tope defensivo. null = error en cualquier página.
            val acumulados = mutableListOf<PedidoSolicitante>()
            var cursor: String? = null
            var paginas = 0
            do {
                when (val r = api.mine(token, cursor = cursor)) {
                    is OrdersApi.ResultadoPagina.Ok -> {
                        r.pagina.items.mapNotNull { item ->
                            item.id?.let { id ->
                                PedidoRemotoMapper.desdeFeed(
                                    id = id,
                                    category = item.category,
                                    title = item.title,
                                    cost = item.cost,
                                    requesterName = item.requesterName,
                                    faculty = item.faculty,
                                    status = item.status,
                                    is100PercentYours = item.is100PercentYours,
                                    imageUrl = item.imageUrl,
                                    rating = item.rating,
                                    updatedAt = item.updatedAt
                                )
                            }
                        }.forEach { acumulados.add(it) }
                        cursor = r.pagina.nextCursor
                        paginas++
                    }
                    is OrdersApi.ResultadoPagina.Error -> return@withContext null
                    is OrdersApi.ResultadoPagina.Red -> return@withContext null
                }
            } while (!cursor.isNullOrEmpty() && paginas < MAX_PAGINAS)
            acumulados
        }

    override suspend fun listarDisponibles(): List<PedidoSolicitante>? =
        withContext(Dispatchers.IO) {
            val api = ordersApi ?: return@withContext emptyList()
            val token = tokenProvider() ?: return@withContext null
            val acumulados = mutableListOf<PedidoSolicitante>()
            var cursor: String? = null
            var paginas = 0
            do {
                when (val r = api.feed(token, cursor = cursor)) {
                    is OrdersApi.ResultadoPagina.Ok -> {
                        r.pagina.items.mapNotNull { item ->
                            item.id?.let { id ->
                                // Feed sin status (§15): todos son Publicados.
                                PedidoRemotoMapper.desdeFeed(
                                    id = id,
                                    category = item.category,
                                    title = item.title,
                                    cost = item.cost,
                                    requesterName = item.requesterName,
                                    faculty = item.faculty,
                                    status = null,
                                    is100PercentYours = item.is100PercentYours,
                                    imageUrl = item.imageUrl,
                                    rating = item.rating,
                                    updatedAt = item.updatedAt
                                )
                            }
                        }.forEach { acumulados.add(it) }
                        cursor = r.pagina.nextCursor
                        paginas++
                    }
                    is OrdersApi.ResultadoPagina.Error -> return@withContext null
                    is OrdersApi.ResultadoPagina.Red -> return@withContext null
                }
            } while (!cursor.isNullOrEmpty() && paginas < MAX_PAGINAS)
            // Dedup defensivo por id entre páginas (§16 cursor opaco).
            acumulados.distinctBy { it.id }
        }

    // Guía §22: pedidos aceptados por mí (asignados). null = error.
    override suspend fun listarAsignados(idRepartidor: String): List<PedidoSolicitante>? =
        withContext(Dispatchers.IO) {
            val api = deliveryApi ?: return@withContext emptyList()
            val token = tokenProvider() ?: return@withContext null
            val acumulados = mutableListOf<PedidoSolicitante>()
            var cursor: String? = null
            var paginas = 0
            do {
                when (val r = api.assignedToMe(token, cursor = cursor)) {
                    is DeliveryApi.ResultadoPagina.Ok -> {
                        r.items.mapNotNull { item ->
                            item.id?.let { id ->
                                PedidoRemotoMapper.desdeFeed(
                                    id = id,
                                    category = item.category,
                                    title = item.title,
                                    cost = item.cost,
                                    requesterName = item.requesterName,
                                    faculty = item.faculty,
                                    status = item.status,
                                    is100PercentYours = item.is100PercentYours,
                                    imageUrl = item.imageUrl,
                                    rating = item.rating,
                                    updatedAt = item.updatedAt
                                )
                            }
                        }.forEach { acumulados.add(it) }
                        cursor = r.nextCursor
                        paginas++
                    }
                    is DeliveryApi.ResultadoPagina.Error -> return@withContext null
                    is DeliveryApi.ResultadoPagina.Red -> return@withContext null
                }
            } while (!cursor.isNullOrEmpty() && paginas < MAX_PAGINAS)
            acumulados.distinctBy { it.id }
        }

    private val recompensaEnCurso = Mutex()
    private var generacionRecompensa: Any? = null
    private val recompensasPendientes = mutableMapOf<Pair<String, String>, String>()

    override suspend fun aumentarRecompensa(
        idPedido: String,
        incremento: String,
        contexto: SessionManager.ContextoOperacion?
    ): ResultadoRecompensa {
        val api = deliveryApi ?: return ResultadoRecompensa.SinContrato
        val pedidos = ordersApi ?: return ResultadoRecompensa.SinContrato
        val gestor = sesiones ?: return ResultadoRecompensa.SinContrato
        val sinSesion = ResultadoRecompensa.Error("Inicia sesión para actualizar la recompensa.")
        val actor = contexto ?: return sinSesion
        val id = idPedido.lowercase()
        if (!DeliveryApi.uuidRecompensaValido(id)) return ResultadoRecompensa.Error("Pedido no válido.")
        val inc = DeliveryApi.normalizarIncremento(incremento)
            ?: return ResultadoRecompensa.Error("El incremento debe ser un importe válido mayor a 0, con hasta dos decimales.")

        return withContext(Dispatchers.IO) {
            if (!recompensaEnCurso.tryLock()) return@withContext ResultadoRecompensa.Error(
                "Espera a que termine la actualización anterior."
            )
            try {
                val trabajo = coroutineContext
                fun <T : Any> enviar(llamada: (String) -> T): T? {
                    trabajo.ensureActive()
                    return gestor.despacharSiVigente(actor, llamada)
                }
                if (!gestor.esVigente(actor)) return@withContext sinSesion
                if (generacionRecompensa !== actor.generacion) {
                    recompensasPendientes.clear()
                    generacionRecompensa = actor.generacion
                }

                // C2: mine solo devuelve pedidos del solicitante autenticado. Publicado
                // es anterior a la asignación; el servidor arbitra cualquier carrera con accept.
                var cursor: String? = null
                var publicadoPropio = false
                for (pagina in 1..MAX_PAGINAS) {
                    val r = enviar { pedidos.mine(it, limit = 50, cursor = cursor) }
                        ?: return@withContext sinSesion
                    when (r) {
                        is OrdersApi.ResultadoPagina.Ok -> {
                            val propio = r.pagina.items.firstOrNull { it.id.equals(id, ignoreCase = true) }
                            if (propio?.status == "Publicado") publicadoPropio = true
                            cursor = r.pagina.nextCursor?.takeIf { it.isNotEmpty() }
                            if (propio != null || cursor == null) break
                        }
                        is OrdersApi.ResultadoPagina.Error -> {
                            gestor.invalidarPorHttp(actor, r.problema.httpStatus)
                            return@withContext if (gestor.esVigente(actor)) {
                                ResultadoRecompensa.Error(mensajeDeProblema(r.problema, null))
                            } else sinSesion
                        }
                        is OrdersApi.ResultadoPagina.Red -> return@withContext ResultadoRecompensa.Error(mensajeDeRed(r.tipo))
                    }
                }
                if (!publicadoPropio) return@withContext ResultadoRecompensa.Error(
                    "Solo se puede aumentar la recompensa de un pedido propio publicado y sin repartidor asignado."
                )

                val intencion = id to inc
                val r = enviar { credencial ->
                    val clave = recompensasPendientes.getOrPut(intencion) { UUID.randomUUID().toString() }
                    api.aumentarRecompensa(credencial, id, inc, clave)
                } ?: return@withContext sinSesion
                if (r is DeliveryApi.ResultadoEntrega.Error) gestor.invalidarPorHttp(actor, r.problema.httpStatus)
                if (!gestor.esVigente(actor)) return@withContext sinSesion
                trabajo.ensureActive()
                when (r) {
                    is DeliveryApi.ResultadoEntrega.Ok -> {
                        val total = r.detalle.cost ?: return@withContext ResultadoRecompensa.Error(
                            "No pudimos confirmar el total de la recompensa."
                        )
                        recompensasPendientes.remove(intencion)
                        ResultadoRecompensa.Ok(total)
                    }
                    is DeliveryApi.ResultadoEntrega.Error -> ResultadoRecompensa.Error(mensajeDeRecompensa(r.problema))
                    is DeliveryApi.ResultadoEntrega.Red -> ResultadoRecompensa.Error(mensajeDeRed(r.tipo))
                }
            } finally {
                recompensaEnCurso.unlock()
            }
        }
    }

    // Mensajes específicos de increase-reward (códigos del contrato §Rewards).
    private fun mensajeDeRecompensa(p: ProblemaHttp): String {
        val code = p.code
        return when {
            p.httpStatus == 409 && code == "reward_limit_exceeded" ->
                "El total de la recompensa no puede superar 99999.99."
            p.httpStatus == 409 && code == "idempotency_conflict" ->
                "Esta actualización ya se procesó con otros datos. " +
                    "Actualiza el pedido e intenta de nuevo."
            p.httpStatus == 409 && code == "order_state_conflict" ->
                "Solo se puede aumentar la recompensa mientras el pedido " +
                    "esté publicado y sin repartidor asignado."
            code == "recompensa_no_confirmada" -> "No pudimos confirmar el total de la recompensa."
            else -> mensajeDeProblema(p, null)
        }
    }

    // Firma local heredada: nunca es un camino alternativo al accept real.
    override suspend fun aceptar(idPedido: String, idRepartidor: String): ResultadoRecepcion =
        ResultadoRecepcion.Error("Revisa tu elegibilidad desde el detalle del rescate.")

    internal sealed interface ResultadoAccept {
        data object Descartado : ResultadoAccept
        data object SesionRechazada : ResultadoAccept
        data class Elegibilidad(val habilitada: Boolean?, val mensaje: String? = null) : ResultadoAccept
        data class Confirmado(val pedido: PedidoSolicitante) : ResultadoAccept
        data class NoConfirmado(
            val mensaje: String,
            val lectura: PedidoSolicitante? = null,
            val bloquearEscritura: Boolean = false
        ) : ResultadoAccept
    }

    private class RecuperacionAccept(val espera: RecuperacionHttp, val mensaje: String)
    // Serializa también dos instancias sucesivas del detalle. Conserva solo incertidumbre
    // efímera de la generación vigente si el usuario sale con el POST ya despachado.
    private val aceptacionEnCurso = Mutex()
    private val recuperaciones = mutableMapOf<String, RecuperacionAccept>()
    private var generacionAccept: Any? = null

    // pedido == null significa verificación independiente: ni siquiera entra en la rama de escritura.
    internal suspend fun verificarParaAccept(
        contexto: SessionManager.ContextoOperacion,
        pedido: PedidoSolicitante?,
        intencionVigente: () -> Boolean,
        mostrarEspera: (suspend (String) -> Unit)? = null
    ): ResultadoAccept = withContext(Dispatchers.IO) {
        val gestor = sesiones ?: return@withContext ResultadoAccept.Descartado
        val api = usuarios ?: return@withContext ResultadoAccept.Descartado
        if (!aceptacionEnCurso.tryLock()) return@withContext ResultadoAccept.NoConfirmado(
            "Espera a que termine la consulta anterior."
        )
        try {
            verificarParaAcceptEnCurso(gestor, api, contexto, pedido, intencionVigente, mostrarEspera)
        } finally {
            aceptacionEnCurso.unlock()
        }
    }

    private suspend fun verificarParaAcceptEnCurso(
        gestor: SessionManager,
        api: UsersApi,
        contexto: SessionManager.ContextoOperacion,
        pedido: PedidoSolicitante?,
        intencionVigente: () -> Boolean,
        mostrarEspera: (suspend (String) -> Unit)?
    ): ResultadoAccept {
        val descartado = ResultadoAccept.Descartado
        var actor = contexto
        val cancelacion = coroutineContext
        fun vigente(): Boolean {
            cancelacion.ensureActive()
            return intencionVigente() && gestor.esVigente(actor)
        }
        fun <T : Any> enviar(llamada: (String) -> T): T? =
            if (vigente()) gestor.despacharSiVigente(actor, llamada) else null
        fun rechazo(r: EnverHttp.Respuesta): ResultadoAccept? = when {
            gestor.invalidarPorHttp(actor, r.httpStatus) -> ResultadoAccept.SesionRechazada
            !vigente() -> descartado
            else -> null
        }
        suspend fun esperar(espera: RecuperacionHttp, ambito: RecuperacionHttp.Ambito): Boolean {
            while (vigente()) {
                val s = espera.segundosRestantes(ambito) ?: return false
                if (s.signum() == 0) return true
                mostrarEspera?.invoke("Espera $s s antes de volver a intentarlo.")
                delay(s.min(BigInteger.ONE).toLong() * 1000L)
            }
            return false
        }

        if (!vigente()) return descartado
        if (generacionAccept !== contexto.generacion) {
            recuperaciones.clear()
            generacionAccept = contexto.generacion
        }
        val delivery = deliveryApi
        fun proyectar(r: EnverHttp.Respuesta, id: String): PedidoSolicitante? {
            val d = delivery?.detalleDeAccept(r, id) ?: return null
            return PedidoRemotoMapper.desdeDetalle(
                id, d.status, d.category, d.title, d.cost, d.deliveryTime,
                d.specialInstructions, d.locationDetail, d.locationAddressLabel, d.requesterName, d.locationLat, d.locationLng, d.imageUrl
            )
        }
        suspend fun conciliar(id: String, pendiente: RecuperacionAccept): ResultadoAccept {
            val ambito = RecuperacionHttp.Ambito(actor, OperacionHttp.ACEPTAR, id)
            if (!esperar(pendiente.espera, ambito)) return descartado
            if (!pendiente.espera.tomarGetDiferido(ambito)) {
                return ResultadoAccept.NoConfirmado(pendiente.mensaje, bloquearEscritura = true)
            }
            val detalle = enviar { checkNotNull(delivery).leerTrasAccept(it, id) } ?: return descartado
            rechazo(detalle)?.let { return it }
            val lectura = proyectar(detalle, id)
            if (lectura?.etapa == EtapaPedido.PUBLICADO) recuperaciones.remove(id)
            val mensajeFinal = if (lectura?.etapa == EtapaPedido.CANCELADO && pendiente.mensaje == com.uttt.enverdelivery.app.data.remote.MENSAJE_PEDIDO_NO_DISPONIBLE) {
                "Este pedido fue cancelado por el solicitante y ya no está disponible."
            } else pendiente.mensaje
            return ResultadoAccept.NoConfirmado(mensajeFinal, lectura, bloquearEscritura = lectura == null)
        }

        if (pedido != null) {
            if (pedido.esDemo || pedido.etapa != EtapaPedido.PUBLICADO || pedido.idRepartidor != null ||
                !ID_ACCEPT.matches(pedido.id) || pedido.id == "00000000-0000-0000-0000-000000000000") return descartado
            recuperaciones[pedido.id]?.let { return conciliar(pedido.id, it) }
            // Perfil verificado de esta generación; al restaurar una sesión puede faltar.
            if (actor.perfilId == null) {
                val perfil = enviar(api::leerPerfilAlta) ?: return descartado
                rechazo(perfil)?.let { return it }
                actor = gestor.vincularPerfilAutenticado(actor, api.titularYTelefono(perfil)?.first)
                    ?: return ResultadoAccept.NoConfirmado("No pudimos verificar tu cuenta para tomar el rescate.")
            }
            if (pedido.idUsuario.equals(actor.perfilId.toString(), ignoreCase = true)) {
                return ResultadoAccept.NoConfirmado("No puedes tomar un rescate que tú solicitaste.")
            }
        }

        val status = enviar(api::leerElegibilidadAlta) ?: return descartado
        rechazo(status)?.let { return it }
        val habilitado = api.elegibilidadConfirmada(status)
        if (habilitado != true || pedido == null) {
            val problema = ProblemasHttp.de(status, OperacionHttp.ELEGIBILIDAD)
            val ambito = RecuperacionHttp.Ambito(actor, OperacionHttp.ELEGIBILIDAD)
            if (problema != null && !esperar(RecuperacionHttp(gestor, ambito, status, false), ambito)) return descartado
            return ResultadoAccept.Elegibilidad(habilitado, problema?.mensaje)
        }

        delivery ?: return descartado
        val post = enviar { delivery.enviarAccept(it, pedido.id) } ?: return descartado
        val confirmado = proyectar(post, pedido.id)
        if (confirmado?.etapa in setOf(EtapaPedido.ACEPTADO, EtapaPedido.EN_CAMINO, EtapaPedido.LLEGUE,
                EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.COMPLETADO)) {
            return rechazo(post) ?: ResultadoAccept.Confirmado(checkNotNull(confirmado))
        }
        val problema = ProblemasHttp.de(post, OperacionHttp.ACEPTAR)
        val mensaje = problema?.mensaje ?: "No pudimos confirmar que tomaste el rescate."
        val releer = post.httpStatus == null || post.httpStatus == 409 ||
            post.httpStatus in 200..299 || (post.httpStatus ?: 0) in 500..599
        val ambito = RecuperacionHttp.Ambito(actor, OperacionHttp.ACEPTAR, pedido.id)
        val espera = RecuperacionHttp(gestor, ambito, post, releer)
        val pendiente = if (releer) RecuperacionAccept(espera, mensaje).also { recuperaciones[pedido.id] = it } else null
        rechazo(post)?.let { return it }
        if (pendiente != null) return conciliar(pedido.id, pendiente)
        if (!esperar(espera, ambito)) return descartado
        return ResultadoAccept.NoConfirmado(mensaje)
    }

    override suspend fun marcarConsiguiendo(idPedido: String): ResultadoRecepcion =
        ResultadoRecepcion.SinContrato

    override suspend fun marcarProductoConseguido(idPedido: String): ResultadoRecepcion =
        ResultadoRecepcion.SinContrato

    // Aceptado → En camino (start-delivery).
    override suspend fun marcarEnCamino(idPedido: String): ResultadoRecepcion =
        conEntrega { api, token -> api.startDelivery(token, idPedido) }

    // En camino → Llegué (arrive).
    override suspend fun marcarLlegada(idPedido: String): ResultadoRecepcion =
        conEntrega { api, token -> api.arrive(token, idPedido) }

    // Llegué → Esperando confirmación (request-completion).
    override suspend fun marcarEntregado(idPedido: String): ResultadoRecepcion =
        conEntrega { api, token -> api.requestCompletion(token, idPedido) }

    // Esperando → Completado (confirm-completion, actor solicitante).
    override suspend fun confirmarRecepcion(idPedido: String): ResultadoRecepcion =
        conEntrega { api, token -> api.confirmCompletion(token, idPedido) }

    // Guía §27: score int 1–5; éxito solo 2xx; 409 → conflicto honesto.
    override suspend fun calificar(
        idPedido: String,
        estrellas: Int,
        etiquetas: Set<String>,
        comentario: String
    ): ResultadoCalificacion = withContext(Dispatchers.IO) {
        val api = deliveryApi ?: return@withContext ResultadoCalificacion.SinContrato
        val token = tokenProvider()
            ?: return@withContext ResultadoCalificacion.Error(
                "Inicia sesión para calificar."
            )
        // El contrato backend usa score 1–5; la UI DEMO admite 0 + etiquetas.
        if (estrellas !in 1..5) {
            return@withContext ResultadoCalificacion.Error(
                "La puntuación debe estar entre 1 y 5 estrellas."
            )
        }
        when (val r = api.calificar(token, idPedido, estrellas, comentario)) {
            is DeliveryApi.ResultadoCalificacion.Ok -> ResultadoCalificacion.Ok
            is DeliveryApi.ResultadoCalificacion.Error ->
                if (r.problema.code == "rating_already_exists") ResultadoCalificacion.YaRegistrada
                else ResultadoCalificacion.Error(mensajeDeProblema(r.problema, null))
            is DeliveryApi.ResultadoCalificacion.Red ->
                ResultadoCalificacion.Error(mensajeDeRed(r.tipo))
        }
    }

    // POST /orders/{id}/reports {category,description} → 201.
    // category debe ser un literal exacto de ReportCategory; la opción de UI
    // se traduce en CategoriasReporte. evidenciaUri se ignora (sin mediaId).
    override suspend fun reportar(
        idPedido: String,
        categoria: String,
        detalle: String,
        evidenciaUri: String?
    ): ResultadoReporte = withContext(Dispatchers.IO) {
        val api = deliveryApi ?: return@withContext ResultadoReporte.SinContrato
        val token = tokenProvider()
            ?: return@withContext ResultadoReporte.Error("Inicia sesión para enviar el reporte.")
        val literal = CategoriasReporte.aLiteralContrato(categoria)
            ?: return@withContext ResultadoReporte.Error(
                "Selecciona una categoría de reporte válida."
            )
        val errores = LogicaReporte.validar(literal, detalle)
        if (errores.isNotEmpty()) return@withContext ResultadoReporte.Error(errores.first())
        when (val r = api.reportar(token, idPedido, literal, detalle)) {
            is DeliveryApi.ResultadoReporte.Ok -> ResultadoReporte.Ok
            is DeliveryApi.ResultadoReporte.Error ->
                ResultadoReporte.Error(mensajeDeProblema(r.problema, null))
            is DeliveryApi.ResultadoReporte.Red ->
                ResultadoReporte.Error(mensajeDeRed(r.tipo))
        }
    }

    // Guía §21: body vacío; motivo/detalle del contrato DEMO se ignoran.
    // Solo Publicado en el backend; 409 order_state_conflict → conflicto.
    override suspend fun cancelar(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion =
        withContext(Dispatchers.IO) {
            val api = ordersApi ?: return@withContext ResultadoCancelacion.SinContrato
            val token = tokenProvider()
                ?: return@withContext ResultadoCancelacion.Error(
                    "Inicia sesión para cancelar el pedido."
                )
            when (val r = api.cancelar(token, idPedido)) {
                is OrdersApi.ResultadoCancelacion.Ok -> ResultadoCancelacion.Ok
                is OrdersApi.ResultadoCancelacion.Error ->
                    ResultadoCancelacion.Error(mensajeDeProblema(r.problema, null))
                is OrdersApi.ResultadoCancelacion.Red ->
                    ResultadoCancelacion.Error(mensajeDeRed(r.tipo))
            }
        }

    override suspend fun cancelarRepartidor(idPedido: String, motivo: String, detalle: String): ResultadoCancelacion =
        ResultadoCancelacion.SinContrato

    override suspend fun datosBancariosRepartidor(idRepartidor: String): DatosBancarios? = null

    /** Ejecuta una transición de DeliveryApi y la mapea a ResultadoRecepcion. */
    private suspend fun conEntrega(
        accion: (DeliveryApi, String) -> DeliveryApi.ResultadoEntrega
    ): ResultadoRecepcion = withContext(Dispatchers.IO) {
        val api = deliveryApi ?: return@withContext ResultadoRecepcion.SinContrato
        val token = tokenProvider()
            ?: return@withContext ResultadoRecepcion.Error(
                "Inicia sesión para actualizar el pedido."
            )
        when (val r = accion(api, token)) {
            is DeliveryApi.ResultadoEntrega.Ok -> ResultadoRecepcion.Ok
            is DeliveryApi.ResultadoEntrega.Error ->
                ResultadoRecepcion.Error(mensajeDeProblema(r.problema, null))
            is DeliveryApi.ResultadoEntrega.Red ->
                ResultadoRecepcion.Error(mensajeDeRed(r.tipo))
        }
    }

    private fun mensajeDeProblema(problema: ProblemaHttp?, statusDesconocido: String?): String {
        if (statusDesconocido != null) {
            return "El servidor reportó un estado del pedido que la app no reconoce."
        }
        val p = problema ?: return "No se pudo completar la operación."
        // Sin códigos HTTP ni nombres técnicos en la UI (§6 guía).
        // El detalle del servidor solo va al Logcat interno ya redactado.
        return when (p.tipo) {
            TipoProblema.SESION_INVALIDA -> "Tu sesión no es válida. Inicia sesión de nuevo."
            TipoProblema.DENEGADO ->
                if (p.httpStatus == 403) {
                    // §12/§28: 403 = autorización del backend (no sesión).
                    // Mensaje funcional sin jerga (rescuerEnabled / HTTP).
                    "Tu cuenta todavía no está habilitada para aceptar pedidos. " +
                        "Revisa tu elegibilidad en Inicio o envía tu inscripción."
                } else {
                    "No tienes permiso para esta operación."
                }
            TipoProblema.NO_ENCONTRADO -> "Pedido no encontrado."
            TipoProblema.CONFLICTO ->
                p.detail?.takeIf { it.isNotBlank() && !it.contains("HTTP") }?.take(120)
                    ?: "El pedido cambió de estado. Actualiza e intenta de nuevo."
            TipoProblema.LIMITE -> "Demasiados intentos. Espera un momento."
            TipoProblema.INDISPONIBLE, TipoProblema.SERVIDOR ->
                "No pudimos actualizar el estado ahora. " +
                    "Conservamos el último estado disponible; vuelve a intentarlo en unos momentos."
            TipoProblema.VALIDACION ->
                p.detail?.takeIf { it.isNotBlank() && !it.contains("HTTP") }?.take(160)
                    ?: "Revisa los datos e intenta de nuevo."
            TipoProblema.RED -> mensajeDeRed(null)
            TipoProblema.OTRO ->
                "Respuesta inesperada del servidor. Intenta de nuevo."
        }
    }

    private fun mensajeDeRed(tipo: AuthApi.TipoRed?): String = when (tipo) {
        AuthApi.TipoRed.TIMEOUT -> "El servidor tardó demasiado en responder."
        AuthApi.TipoRed.TLS -> "No se pudo establecer una conexión segura."
        AuthApi.TipoRed.CONEXION, AuthApi.TipoRed.OTRO, null ->
            "No se pudo conectar con el servidor. Revisa tu conexión."
    }
}
