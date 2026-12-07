package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAccept
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion
import com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor
import com.uttt.enverdelivery.app.data.rescuer.ElegibilidadAceptar
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pasos del subflujo de un pedido compartido (FT-11). */
enum class RescuerPedidoPaso {
    DETALLE,        // frame 113
    SEGUIMIENTO,    // frames 134/215/216/218/217/219
    CIERRE,         // frame 220
    DETALLE_COMPLETADO, // frame 221
    REPUTACION,     // frame 111
    CANCEL_MOTIVOS, // frame 226
    CANCEL_CONFIRMAR, // frame 228
    CANCEL_EXITO    // frame 227
}

/**
 * Host del flujo del repartidor sobre el MISMO pedido del solicitante
 * (FT-11 R1/R2/R4–R7). Toda mutación pasa por el repo compartido y se
 * sincroniza repo → store → estado local (patrón FT-10).
 */
@Composable
fun RescuerPedidoFlowHost(
    pedidoInicial: PedidoSolicitante,
    idRepartidor: String,
    onVolverAlFeed: () -> Unit,
    rescuerHabilitado: Boolean? = null,
    onElegibilidadActualizada: ((Boolean?) -> Unit)? = null,
    modifier: Modifier = Modifier
) = key(pedidoInicial.id, idRepartidor) {
    DetalleYSeguimiento(pedidoInicial, idRepartidor, onVolverAlFeed, rescuerHabilitado,
        onElegibilidadActualizada, modifier)
}

@Composable
private fun DetalleYSeguimiento(
    pedidoInicial: PedidoSolicitante,
    idRepartidor: String,
    onVolverAlFeed: () -> Unit,
    rescuerHabilitado: Boolean?,
    onElegibilidadActualizada: ((Boolean?) -> Unit)?,
    modifier: Modifier
) {
    val context = LocalContext.current
    val repo = remember { AuthGraph.pedidoSolicitanteRepo(context) }
    val store = remember { AuthGraph.pedidoSolicitanteStore(context) }
    // Producción con sesión: SIEMPRE transiciones reales (§23).
    // Transiciones DEMO solo si el pedido viene del repo DEMO y no hay
    // sesión (tests aislados). Nunca fallback DEMO con sesión activa.
    val tieneSesion = AuthGraph.tokenActual(context) != null

    var pedido by remember { mutableStateOf(pedidoInicial) }
    var paso by remember {
        mutableStateOf(
            when (pedidoInicial.etapa) {
                EtapaPedido.PUBLICADO -> RescuerPedidoPaso.DETALLE
                EtapaPedido.COMPLETADO -> RescuerPedidoPaso.CIERRE
                else -> RescuerPedidoPaso.SEGUIMIENTO
            }
        )
    }
    var enVuelo by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var motivoRegistro by remember { mutableStateOf("") }
    var motivoComentario by remember { mutableStateOf("") }
    // Override local: al reconsultar rescuer-status en DETALLE se actualiza aquí
    // sin forzar recomposición del host padre (parámetro rescuerHabilitado).
    var elegibilidadLocal by remember { mutableStateOf(rescuerHabilitado) }
    LaunchedEffect(rescuerHabilitado) { elegibilidadLocal = rescuerHabilitado }
    val sesiones = remember { AuthGraph.sesion(context) }
    // No recapturar: una generación nueva no puede adoptar el detalle recordado.
    val contextoDetalle = remember { sesiones.capturarOperacion() }
    val seleccionActual = rememberUpdatedState(pedidoInicial)
    val actorVisible = rememberUpdatedState(idRepartidor)
    val scopeAccept = rememberCoroutineScope()
    val guardAccept = remember { ElegibilidadAceptar.Guard() }
    var trabajoAccept by remember { mutableStateOf<Job?>(null) }
    var escrituraSinConfirmar by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { guardAccept.invalidar() }
    }

    val revision by store.revision.collectAsState()

    fun aplicarDetalle(detalle: PedidoSolicitante) {
        val sesion = contextoDetalle ?: return
        if (seleccionActual.value.id != pedido.id) return
        store.actualizarProyeccionRepartidor(sesiones, sesion, pedido, detalle) { pedido = it }
    }

    /** Lee solo el pedido abierto en la generación que lo seleccionó. */
    fun refrescar(id: String) {
        val sesion = contextoDetalle ?: return
        if (id != pedido.id || id != seleccionActual.value.id) return
        kotlinx.coroutines.runBlocking {
            repo.refrescarDetalleRepartidor(sesion, id)?.let(::aplicarDetalle)
        }
    }

    /** Anti doble toque: mientras `enVuelo` no se emite otra operación. */
    fun ejecutar(accion: suspend () -> Any, alExito: () -> Unit) {
        if (enVuelo) return
        enVuelo = true
        mensajeError = null
        kotlinx.coroutines.runBlocking {
            when (val r = accion()) {
                ResultadoRecepcion.Ok, ResultadoCancelacion.Ok -> {
                    refrescar(pedido.id)
                    alExito()
                }
                is ResultadoRecepcion.Error -> {
                    mensajeError = r.mensaje
                    // 409 u otro error: re-consultar el estado real del pedido.
                    // Nunca avanzar localmente sin 2xx (aceptación atómica §23).
                    refrescar(pedido.id)
                }
                is ResultadoCancelacion.Error -> {
                    mensajeError = r.mensaje
                    refrescar(pedido.id)
                }
                ResultadoRecepcion.SinContrato, ResultadoCancelacion.SinContrato ->
                    mensajeError = "Operación no disponible sin contrato aprobado."
                else -> Unit
            }
        }
        enVuelo = false
    }

    // Frescura al entrar y cuando el store cambia por el otro rol.
    LaunchedEffect(pedido.id) { refrescar(pedido.id) }

    // REAL: polling razonado mientras el repartidor está en seguimiento
    // (avances del solicitante en otro dispositivo: confirmación, etc.).
    LaunchedEffect(paso, pedido.id, pedido.esDemo, tieneSesion) {
        if (paso != RescuerPedidoPaso.SEGUIMIENTO) return@LaunchedEffect
        if (pedido.esDemo && !tieneSesion) return@LaunchedEffect
        val id = pedido.id
        while (paso == RescuerPedidoPaso.SEGUIMIENTO) {
            delay(4_000L)
            if (paso != RescuerPedidoPaso.SEGUIMIENTO) break
            refrescar(id)
        }
    }

    // El repartidor no completa el pedido: al confirmar el solicitante,
    // el seguimiento se redirige al cierre (frame 220).
    LaunchedEffect(pedido.etapa, paso) {
        if (pedido.etapa == EtapaPedido.COMPLETADO && paso == RescuerPedidoPaso.SEGUIMIENTO) {
            paso = RescuerPedidoPaso.CIERRE
        }
    }

    fun accionPrincipal() {
        val p = pedido
        // Con sesión (producción): solo las 5 transiciones oficiales (§23).
        // CONSIGUIENDO/PRODUCTO_CONSEGUIDO no existen en backend (D4):
        // ACEPTADO → start-delivery (En camino) directo.
        // Transiciones DEMO solo sin sesión + pedido demo (tests aislados).
        val esReal = tieneSesion || !p.esDemo
        when (paso) {
            RescuerPedidoPaso.SEGUIMIENTO -> when {
                esReal && p.etapa == EtapaPedido.ACEPTADO ->
                    ejecutar({ repo.marcarEnCamino(p.id) }) { }
                esReal && p.etapa == EtapaPedido.EN_CAMINO ->
                    ejecutar({ repo.marcarLlegada(p.id) }) { }
                esReal && p.etapa == EtapaPedido.LLEGUE ->
                    ejecutar({ repo.marcarEntregado(p.id) }) { }
                !esReal && p.etapa == EtapaPedido.ACEPTADO ->
                    ejecutar({ repo.marcarConsiguiendo(p.id) }) { }
                !esReal && p.etapa == EtapaPedido.CONSIGUIENDO ->
                    ejecutar({ repo.marcarProductoConseguido(p.id) }) { }
                !esReal && p.etapa == EtapaPedido.PRODUCTO_CONSEGUIDO ->
                    ejecutar({ repo.marcarEnCamino(p.id) }) { }
                !esReal && p.etapa == EtapaPedido.EN_CAMINO ->
                    ejecutar({ repo.marcarLlegada(p.id) }) { }
                !esReal && p.etapa == EtapaPedido.LLEGUE ->
                    ejecutar({ repo.marcarEntregado(p.id) }) { }
                else -> Unit
            }
            else -> Unit
        }
    }

    fun cancelarConfirmado() {
        val p = pedido
        ejecutar({ repo.cancelarRepartidor(p.id, motivoRegistro, motivoComentario) }) {
            paso = RescuerPedidoPaso.CANCEL_EXITO
        }
    }

    fun operarAccept(soloVerificar: Boolean) {
        if (enVuelo || paso != RescuerPedidoPaso.DETALLE) return
        val original = pedido
        if (!soloVerificar && (elegibilidadLocal == false || escrituraSinConfirmar ||
                original.esDemo || original.etapa != EtapaPedido.PUBLICADO)) return
        val sesion = contextoDetalle
        if (sesion == null || !sesiones.esVigente(sesion)) {
            mensajeError = "Vuelve a iniciar sesión para continuar."
            return
        }
        val ticket = guardAccept.adquirir() ?: return
        fun vigente(): Boolean = guardAccept.vigente(ticket) && actorVisible.value == idRepartidor &&
            seleccionActual.value.id == original.id && seleccionActual.value.etapa == EtapaPedido.PUBLICADO &&
            paso == RescuerPedidoPaso.DETALLE && pedido == original && (soloVerificar || elegibilidadLocal != false)
        enVuelo = true
        mensajeError = null
        trabajoAccept = scopeAccept.launch {
            try {
                val r = repo.verificarParaAccept(sesion, original.takeUnless { soloVerificar }, ::vigente) { texto ->
                    withContext(Dispatchers.Main) {
                        sesiones.aplicarSiVigente(sesion) { if (vigente()) mensajeError = texto }
                    }
                }
                if (r == ResultadoAccept.SesionRechazada && vigente() && !sesiones.haySesion()) {
                    mensajeError = "Vuelve a iniciar sesión para continuar."
                }
                sesiones.aplicarSiVigente(sesion) {
                    if (!vigente()) return@aplicarSiVigente
                    when (r) {
                        ResultadoAccept.Descartado, ResultadoAccept.SesionRechazada -> Unit
                        is ResultadoAccept.Elegibilidad -> {
                            elegibilidadLocal = r.habilitada
                            mensajeError = r.mensaje
                            onElegibilidadActualizada?.invoke(r.habilitada)
                        }
                        is ResultadoAccept.Confirmado -> {
                            mensajeError = null
                            aplicarDetalle(r.pedido)
                            paso = RescuerPedidoPaso.SEGUIMIENTO
                        }
                        is ResultadoAccept.NoConfirmado -> {
                            mensajeError = r.mensaje
                            escrituraSinConfirmar = r.bloquearEscritura
                            r.lectura?.let(::aplicarDetalle)
                        }
                    }
                }
            } finally {
                if (guardAccept.vigente(ticket)) enVuelo = false
                guardAccept.liberar(ticket)
            }
        }
    }

    fun salirDelDetalle() {
        guardAccept.invalidar()
        trabajoAccept?.cancel()
        onVolverAlFeed()
    }

    // El back del sistema SIEMPRE está activo: en DETALLE vuelve al feed
    // (nunca cierra la app); en el resto retrocede un paso del subflujo.
    BackHandler {
        when (paso) {
            RescuerPedidoPaso.SEGUIMIENTO,
            RescuerPedidoPaso.CIERRE,
            RescuerPedidoPaso.CANCEL_EXITO -> onVolverAlFeed()
            RescuerPedidoPaso.DETALLE_COMPLETADO -> paso = RescuerPedidoPaso.CIERRE
            RescuerPedidoPaso.REPUTACION -> paso = RescuerPedidoPaso.DETALLE_COMPLETADO
            RescuerPedidoPaso.CANCEL_MOTIVOS -> paso = RescuerPedidoPaso.SEGUIMIENTO
            RescuerPedidoPaso.CANCEL_CONFIRMAR -> paso = RescuerPedidoPaso.CANCEL_MOTIVOS
            RescuerPedidoPaso.DETALLE -> salirDelDetalle()
        }
    }

    when (paso) {
        RescuerPedidoPaso.DETALLE -> RescuerDetallePedidoScreen(
            pedido = pedido,
            enVuelo = enVuelo,
            mensajeError = mensajeError,
            rescuerHabilitado = elegibilidadLocal,
            onAtras = ::salirDelDetalle,
            onAceptar = { operarAccept(soloVerificar = false) },
            onVerificarElegibilidad = { operarAccept(soloVerificar = true) },
            escrituraSinConfirmar = escrituraSinConfirmar,
            modifier = modifier
        )

        RescuerPedidoPaso.SEGUIMIENTO -> RescuerSeguimientoScreen(
            pedido = pedido,
            enVuelo = enVuelo,
            mensajeError = mensajeError,
            onAtras = onVolverAlFeed,
            onAccionPrincipal = { accionPrincipal() },
            onCancelar = {
                mensajeError = null
                paso = RescuerPedidoPaso.CANCEL_MOTIVOS
            },
            modifier = modifier
        )

        RescuerPedidoPaso.CIERRE -> RescuerCierreScreen(
            pedido = pedido,
            onVolverAPedidos = onVolverAlFeed,
            onVerDetalle = { paso = RescuerPedidoPaso.DETALLE_COMPLETADO },
            modifier = modifier
        )

        RescuerPedidoPaso.DETALLE_COMPLETADO -> RescuerDetalleCompletadoScreen(
            pedido = pedido,
            onVolverAPedidos = onVolverAlFeed,
            onVerReputacion = { paso = RescuerPedidoPaso.REPUTACION },
            modifier = modifier
        )

        RescuerPedidoPaso.REPUTACION -> com.uttt.enverdelivery.app.ui.screens.usuario.RescuerReputacionHost(
            valoracion = null,
            onAtras = { paso = RescuerPedidoPaso.DETALLE_COMPLETADO },
            modifier = modifier
        )

        RescuerPedidoPaso.CANCEL_MOTIVOS -> RescuerCancelarMotivosScreen(
            pedido = pedido,
            onAtras = { paso = RescuerPedidoPaso.SEGUIMIENTO },
            onContinuar = { registro, comentario ->
                motivoRegistro = registro
                motivoComentario = comentario
                mensajeError = null
                paso = RescuerPedidoPaso.CANCEL_CONFIRMAR
            },
            modifier = modifier
        )

        RescuerPedidoPaso.CANCEL_CONFIRMAR -> RescuerCancelarConfirmacionScreen(
            pedido = pedido,
            motivoRegistro = motivoRegistro,
            enVuelo = enVuelo,
            mensajeError = mensajeError,
            onAtras = { paso = RescuerPedidoPaso.CANCEL_MOTIVOS },
            onConfirmar = { cancelarConfirmado() },
            modifier = modifier
        )

        RescuerPedidoPaso.CANCEL_EXITO -> RescuerCancelarListoScreen(
            pedido = pedido,
            motivoRegistro = motivoRegistro,
            onVolverAPedidos = onVolverAlFeed,
            onVerDetalle = { paso = RescuerPedidoPaso.SEGUIMIENTO },
            modifier = modifier
        )
    }
}
