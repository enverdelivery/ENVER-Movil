package com.uttt.enverdelivery.app.ui.components.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.ui.components.common.EnverGlobalHeader
import com.uttt.enverdelivery.app.ui.screens.createorder.CreateOrderFlowScreen
import com.uttt.enverdelivery.app.ui.screens.createorder.CreateOrderUiState
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.OrdersRepository
import com.uttt.enverdelivery.app.data.ResultadoPedido
import com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
import com.uttt.enverdelivery.app.data.pedido.AdjuntoPublicacion
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAviso
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.remote.PlazoHttp
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento
import com.uttt.enverdelivery.app.ui.screens.home.HomeScreen
import com.uttt.enverdelivery.app.ui.screens.pedido.ExitoPublicacionScreen
import com.uttt.enverdelivery.app.ui.screens.pedido.PedidoFlowHost
import com.uttt.enverdelivery.app.ui.screens.pedidos.PedidosScreen
import com.uttt.enverdelivery.app.ui.screens.perfil.PerfilScreen
import com.uttt.enverdelivery.app.ui.screens.rescuer.RescuerFlowHost
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.math.BigInteger
import kotlin.coroutines.coroutineContext
import java.util.UUID

// Secciones que comparten la barra inferior fija (según los destinos del diseño de Home)
enum class MainSection(val label: String) {
    INICIO("Inicio"),
    NUEVO("Nuevo"),
    PEDIDOS("Pedidos"),
    PERFIL("Perfil");

    companion object {
        fun fromLabel(label: String): MainSection? = entries.firstOrNull { it.label == label }
    }
}

/** Submodo de Inicio: Home solicitante vs subflujo repartidor (sin 5º tab). */
private enum class ModoInicio { SOLICITANTE, REPARTIDOR }

// Contenedor principal de la app: mantiene fijos el encabezado global y la barra
// de navegación inferior, cambiando únicamente el contenido de la sección activa.
// SeccionSolicitada: sección pedida desde fuera (p. ej. "Pedir" en FT-04 marca
// PEDIDOS); se consume una vez vía LaunchedEffect para permitir usos repetidos.
@Composable
fun MainScaffold(
    onArticleClick: (String) -> Unit = {},
    seccionSolicitada: MainSection? = null,
    onSeccionConsumida: () -> Unit = {},
    avisoPedido: AvisoPedidoEvento? = null,
    esAvisoVigente: (UUID) -> Boolean = { false },
    onAvisoConfirmado: (UUID) -> Unit = {},
    onCerrarSesion: () -> Unit = {},
    modifier: Modifier = Modifier,
    onSesionAltaRechazada: () -> Unit = {}
) {
    var selectedSection by remember { mutableStateOf(MainSection.INICIO) }
    var modoInicio by remember { mutableStateOf(ModoInicio.SOLICITANTE) }
    var reputacionAbierta by remember { mutableStateOf<Pair<Double?, Boolean>?>(null) }

    LaunchedEffect(seccionSolicitada) {
        if (seccionSolicitada != null) {
            selectedSection = seccionSolicitada
            onSeccionConsumida()
        }
    }

    val scope = rememberCoroutineScope()
    var pedidoSeleccionado by remember { mutableStateOf<PedidoSolicitante?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // El plazo de verificación pertenece a la sesión, no a la pestaña visible.
    val altaRescatista = remember(ctx) { AuthGraph.altaRescatista(ctx) }
    val reglasAlta = remember(ctx) { AuthGraph.reglasAlta(ctx) }
    val telefonoPerfil = remember(ctx) { AuthGraph.telefonoPerfil(ctx) }
    var mensajeAviso by remember { mutableStateOf<String?>(null) }
    var entregaDelDetalle by remember { mutableStateOf<UUID?>(null) }
    val sesiones = remember(ctx) { AuthGraph.sesion(ctx) }
    val contexto = remember(sesiones, selectedSection, avisoPedido?.id) { sesiones.capturarOperacion() }
    val generacion = contexto?.generacion
    var createOrderState by remember(generacion) { mutableStateOf(CreateOrderUiState()) }
    val publicacion = remember(generacion) { PublicacionWizard() }
    val publicacionActual by rememberUpdatedState(publicacion)
    val recuperarSesion by rememberUpdatedState(onSesionAltaRechazada)
    // Solo una advertencia, no se restaura sesión, foto, pedido, clave ni payload.
    var escrituraPosible by rememberSaveable { mutableStateOf(false) }
    var abrioPedidosParaRevisar by remember(generacion) { mutableStateOf(false) }
    var pedidoPublicado by remember(generacion) { mutableStateOf<PedidoSolicitante?>(null) }
    var mostrarExito by remember(generacion) { mutableStateOf(false) }
    val contextoPerdido = escrituraPosible && publicacion.flujo == null
    var segundos by remember(publicacion.plazo) { mutableStateOf(publicacion.segundosRestantes()) }
    LaunchedEffect(publicacion.plazo) {
        while (segundos.signum() > 0) {
            delay(1_000)
            segundos = publicacion.segundosRestantes()
        }
    }

    fun ejecutarPublicacion(accion: AccionPublicacion) {
        if (selectedSection != MainSection.NUEVO || mostrarExito || publicacionActual !== publicacion) return
        val sesion = contexto
        if (sesion == null || !sesiones.esVigente(sesion)) {
            recuperarSesion()
            return
        }
        val ruta = createOrderState.photoPath
        if (accion !in publicacion.acciones(ruta, contextoPerdido = escrituraPosible && publicacion.flujo == null)) return
        val repo = AuthGraph.pedidoSolicitanteRepo(ctx)
        val flujo = publicacion.flujo ?: repo.nuevaPublicacion(sesion)?.also { publicacion.flujo = it }
        if (flujo == null) {
            publicacion.resultado = ResultadoPedido.NoDisponible
            return
        }
        val inicial = accion == AccionPublicacion.CON_FOTO || accion == AccionPublicacion.SIN_FOTO
        val captura = if (inicial) {
            val identidad = sesiones.identidad()
            CapturaPublicacion(createOrderState.aPedido(identidad?.email.orEmpty(), identidad?.fullName), ruta)
                .also { publicacion.captura = it }
        } else publicacion.captura ?: return
        val revisado = publicacion.resultado is ResultadoPedido.Rechazado
        publicacion.enCurso = true
        // Se adquiere antes de lanzar; dejar la sección no cancela ni libera el guard.
        scope.launch {
            try {
                val adjunto = when (accion) {
                    AccionPublicacion.SIN_FOTO -> AdjuntoPublicacion.SinFoto
                    AccionPublicacion.CON_FOTO -> {
                        publicacion.fotoInvalida = null
                        var etapa: PreparadorFoto.Etapa? = null
                        val foto = withContext(Dispatchers.IO) {
                            val temporal = temporalDeCaptura(ctx.cacheDir, captura.ruta)
                            when (val prep = PreparadorFoto.preparar(temporal)) {
                                is PreparadorFoto.Resultado.Ok -> FotoPublicacion.leer(FotoPublicacion.MIME_JPEG) { prep.bytes.inputStream() }
                                    ?: run { etapa = PreparadorFoto.Etapa.COMPRESION; null }
                                is PreparadorFoto.Resultado.Fallo -> { etapa = prep.etapa; null }
                            }
                        }
                        if (foto == null) {
                            if (publicacionActual === publicacion && sesiones.esVigente(sesion) &&
                                createOrderState.photoPath == captura.ruta) {
                                publicacion.fotoEtapa = etapa
                                publicacion.fotoInvalida = captura.ruta
                            }
                            return@launch
                        }
                        AdjuntoPublicacion.ConFoto(foto)
                    }
                    else -> null
                }
                if (publicacionActual !== publicacion || !sesiones.esVigente(sesion)) return@launch
                if (inicial && (createOrderState.photoPath != captura.ruta ||
                        createOrderState.aPedido(captura.pedido.idUsuario, captura.pedido.nombreSolicitante) != captura.pedido)) return@launch
                escrituraPosible = true
                // Si se cancela desde aquí, conservar el flujo y bloquear una nueva intención.
                publicacion.sinResultado = true
                val resultado = when (accion) {
                    AccionPublicacion.CON_FOTO, AccionPublicacion.SIN_FOTO ->
                        flujo.publicar(captura.pedido, checkNotNull(adjunto), adjuntoRevisado = revisado)
                    AccionPublicacion.REENVIAR -> flujo.reenviar()
                    AccionPublicacion.CONCILIAR -> flujo.conciliar()
                }
                coroutineContext.ensureActive()
                if (publicacionActual !== publicacion) return@launch
                val publicado = (resultado as? ResultadoPedido.Exito)?.let { captura.pedido.copy(id = it.id, esDemo = false) }
                val aplicado = sesiones.aplicarSiVigente(sesion) {
                    publicacion.registrar(resultado)
                    if (resultado is ResultadoPedido.Rechazado || publicado != null) escrituraPosible = false
                    if (publicado != null) {
                        AuthGraph.pedidoSolicitanteStore(ctx).agregar(publicado)
                        pedidoPublicado = publicado
                        mostrarExito = true
                        createOrderState = CreateOrderUiState()
                        publicacion.reiniciarTrasExito()
                    }
                }
                if (!aplicado) {
                    if (!sesiones.haySesion()) recuperarSesion()
                    return@launch
                }
                if (publicado != null) withContext(Dispatchers.IO) {
                    // Solo este temporal; no se limpia el directorio ni fotos de otros borradores.
                    try {
                        temporalDeCaptura(ctx.cacheDir, captura.ruta)?.delete()
                    } catch (_: IOException) {
                        // Cache temporal: la limpieza no altera un pedido ya confirmado.
                    } catch (_: SecurityException) {
                        // El archivo dejó de estar accesible.
                    }
                    if (!sesiones.esVigente(sesion)) return@withContext
                    val cuenta = RescuerAccountKey.from(sesion.credencial, sesiones.identidad())
                    val marcaGuardia = cuenta?.let { AuthGraph.rescuerStore(ctx).load(it)?.enGuardia }
                    val enGuardia = altaRescatista?.guardiaConfirmada(marcaGuardia) == true
                    if (sesiones.esVigente(sesion)) SolicitudNotifier.avisarNuevaSolicitud(
                        context = ctx, enGuardia = enGuardia, idPedido = publicado.id,
                        titulo = publicado.titulo, tarifa = publicado.tarifa
                    )
                }
            } finally {
                publicacion.enCurso = false
            }
        }
    }

    LaunchedEffect(avisoPedido?.id) {
        val evento = avisoPedido ?: return@LaunchedEffect
        val sesion = sesiones.capturarOperacion() ?: return@LaunchedEffect
        if (!esAvisoVigente(evento.id)) return@LaunchedEffect
        pedidoSeleccionado = null
        mensajeAviso = null
        if (evento.rol == AvisoPedidoEvento.Rol.REPARTIDOR) {
            modoInicio = ModoInicio.REPARTIDOR
            selectedSection = MainSection.INICIO
        } else {
            selectedSection = MainSection.PEDIDOS
            procesarAvisoPedido(
                evento, sesiones, sesion, esAvisoVigente, onAvisoConfirmado, onSesionAltaRechazada,
                AuthGraph.pedidoSolicitanteRepo(ctx)::resolverAviso
            ) { pedido ->
                entregaDelDetalle = evento.id
                pedidoSeleccionado = pedido
                mensajeAviso = MENSAJE_AVISO_NO_DISPONIBLE.takeIf { pedido == null }
                selectedSection = MainSection.PEDIDOS
            }
        }
    }

    // Avisos locales del repartidor EN GUARDIA mientras ENVER está en primer plano y NO está en
    // «Inicio» (allí ya sondea RescuerHomeScreen). No es push: no funciona con la app cerrada ni en
    // segundo plano (eso exige FCM + emisor del Backend; ver docs/AUDITORIA_NOTIFICACIONES.md).
    val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(modoInicio, selectedSection) {
        if (modoInicio != ModoInicio.REPARTIDOR || selectedSection == MainSection.INICIO) return@LaunchedEffect
        run {
            while (true) {
                val sesion = if (ciclo.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) sesiones.capturarOperacion() else null
                if (sesion != null) {
                    val cuenta = RescuerAccountKey.from(sesion.credencial, sesiones.identidad())
                    val marca = withContext(Dispatchers.IO) { cuenta?.let { AuthGraph.rescuerStore(ctx).load(it)?.enGuardia } }
                    if (altaRescatista?.guardiaConfirmada(marca) == true) {
                        val libres = AuthGraph.pedidoSolicitanteRepo(ctx).listarDisponibles()
                            ?.filter { it.etapa == com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO }
                        if (libres != null && sesiones.esVigente(sesion)) {
                            SolicitudNotifier.sembrarIds(ctx, libres.map { it.id })
                            libres.forEach {
                                SolicitudNotifier.avisarNuevaSolicitud(ctx, true, it.id, it.titulo, it.tarifa)
                            }
                        }
                    }
                }
                delay(15_000L)
            }
        }
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            EnverBottomNavigationBar(
                activeTab = selectedSection.label,
                onTabSelected = { label ->
                    MainSection.fromLabel(label)?.let { selectedSection = it }
                }
            )
        },
        containerColor = EnverBackground
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Encabezado global compartido: una sola instancia para todas las secciones
            EnverGlobalHeader()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f, fill = true)
            ) {
                when (selectedSection) {
                    MainSection.INICIO -> when (modoInicio) {
                        ModoInicio.SOLICITANTE -> key("solicitante") {
                            HomeScreen(
                                onEmergencyClick = { selectedSection = MainSection.NUEVO },
                                onArticleClick = onArticleClick,
                                onQuieroRepartir = { modoInicio = ModoInicio.REPARTIDOR },
                                onPedidoClick = { pedido ->
                                    pedidoSeleccionado = pedido
                                    selectedSection = MainSection.PEDIDOS
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        ModoInicio.REPARTIDOR -> key("repartidor") {
                            RescuerFlowHost(
                                onNecesitoAlgo = { modoInicio = ModoInicio.SOLICITANTE },
                                onAbrirPerfil = { selectedSection = MainSection.PERFIL },
                                onSesionRechazada = onSesionAltaRechazada,
                                altaDeSesion = altaRescatista,
                                reglas = reglasAlta,
                                telefonoPerfil = telefonoPerfil,
                                avisoPedido = avisoPedido?.takeIf { it.rol == AvisoPedidoEvento.Rol.REPARTIDOR },
                                esAvisoVigente = esAvisoVigente,
                                onAvisoConfirmado = onAvisoConfirmado,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    MainSection.NUEVO -> {
                        if (mostrarExito && pedidoPublicado != null) {
                            ExitoPublicacionScreen(
                                esDemo = pedidoPublicado?.esDemo != false,
                                onContinuar = {
                                    if (contexto != null) sesiones.aplicarSiVigente(contexto) {
                                        mostrarExito = false
                                        pedidoSeleccionado = pedidoPublicado
                                        selectedSection = MainSection.PEDIDOS
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CreateOrderFlowScreen(
                                uiState = createOrderState,
                                publicando = publicacion.enCurso,
                                fijarConfirmacion = publicacion.requiereResolver || contextoPerdido,
                                puedeEditar = { !publicacion.requiereResolver && !contextoPerdido },
                                mensajePublicacion = publicacion.mensaje(createOrderState.photoPath, segundos, contextoPerdido),
                                acciones = publicacion.acciones(createOrderState.photoPath, contextoPerdido, segundos),
                                adjuntoRechazado = publicacion.resultado is ResultadoPedido.Rechazado,
                                onAccion = ::ejecutarPublicacion,
                                onRevisarPedidos = if (contextoPerdido || publicacion.requiereResolver && !publicacion.enCurso) ({
                                    pedidoSeleccionado = null
                                    abrioPedidosParaRevisar = true
                                    selectedSection = MainSection.PEDIDOS
                                }) else null,
                                onRevisionTerminada = if (contextoPerdido && abrioPedidosParaRevisar) ({
                                    if (contexto != null) sesiones.aplicarSiVigente(contexto) {
                                        escrituraPosible = false
                                        abrioPedidosParaRevisar = false
                                    }
                                }) else null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    MainSection.PEDIDOS -> if (modoInicio == ModoInicio.REPARTIDOR && pedidoSeleccionado == null) {
                        // El repartidor ve SUS entregas (assigned-to-me) y la vista de su rol, no la del solicitante.
                        key("pedidos-repartidor") {
                            com.uttt.enverdelivery.app.ui.screens.pedidos.PedidosRepartidorScreen(
                                onIrAEntregaActiva = { selectedSection = MainSection.INICIO },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        val sel = pedidoSeleccionado
                        if (sel != null) key(entregaDelDetalle) {
                            PedidoFlowHost(
                                pedidoInicial = sel,
                                onVolverALista = {
                                    pedidoSeleccionado = null
                                    mensajeAviso = null
                                },
                                onIrAHome = {
                                    pedidoSeleccionado = null
                                    mensajeAviso = null
                                    selectedSection = MainSection.INICIO
                                    modoInicio = ModoInicio.SOLICITANTE
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                // No usar mensajeExterno: se usaría también como error propio de mine.
                                mensajeAviso?.let { mensaje ->
                                    Surface(
                                        color = Color(0xFFFFF7ED),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
                                    ) {
                                        Text(mensaje, fontSize = 12.sp, color = Color(0xFFC2410C), modifier = Modifier.padding(12.dp))
                                    }
                                }
                                PedidosScreen(
                                    onPedidoClick = {
                                        pedidoSeleccionado = it
                                        mensajeAviso = null
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    MainSection.PERFIL -> if (reputacionAbierta != null) {
                        com.uttt.enverdelivery.app.ui.screens.usuario.RescuerReputacionHost(
                            valoracion = reputacionAbierta?.first,
                            onAtras = { reputacionAbierta = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else PerfilScreen(
                        onAbrirReputacion = { reputacionAbierta = it to true },
                        modifier = Modifier.fillMaxSize(),
                        onCerrarSesion = onCerrarSesion,
                        onSesionExpirada = onSesionAltaRechazada,
                        telefonoPerfil = telefonoPerfil,
                        rolConsultado = if (modoInicio == ModoInicio.REPARTIDOR) com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.REPARTIDOR else com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.SOLICITANTE
                    )
                }
            }
        }
    }
}

internal enum class AccionPublicacion { CON_FOTO, SIN_FOTO, REENVIAR, CONCILIAR }

internal fun accionesPublicacion(
    tieneFoto: Boolean,
    fotoInvalida: Boolean,
    ocupado: Boolean,
    sinResultado: Boolean,
    resultado: ResultadoPedido?,
    enEspera: Boolean
): Set<AccionPublicacion> = when {
    ocupado || sinResultado -> emptySet()
    resultado is ResultadoPedido.Incierto -> when {
        enEspera -> emptySet()
        resultado.permiteLecturaPropia -> setOf(AccionPublicacion.CONCILIAR)
        resultado.permiteReenvio -> setOf(AccionPublicacion.REENVIAR)
        else -> emptySet()
    }
    resultado != null && resultado !is ResultadoPedido.Rechazado -> emptySet()
    // La foto es OPCIONAL: sin foto se publica directamente; si falla o es rechazada se puede reintentar o continuar sin ella.
    !tieneFoto -> setOf(AccionPublicacion.SIN_FOTO)
    fotoInvalida || resultado is ResultadoPedido.Rechazado -> setOf(AccionPublicacion.CON_FOTO, AccionPublicacion.SIN_FOTO)
    else -> setOf(AccionPublicacion.CON_FOTO)
}

private class CapturaPublicacion(val pedido: PedidoSolicitante, val ruta: String?)

private class PublicacionWizard {
    var flujo by mutableStateOf<OrdersRepository.Publicacion?>(null)
    var resultado by mutableStateOf<ResultadoPedido?>(null)
    var captura: CapturaPublicacion? = null
    var enCurso by mutableStateOf(false)
    var sinResultado by mutableStateOf(false)
    var fotoInvalida by mutableStateOf<String?>(null)
    var fotoEtapa by mutableStateOf<PreparadorFoto.Etapa?>(null)
    var plazo by mutableStateOf<PlazoHttp?>(null)
        private set

    val requiereResolver get() = enCurso || sinResultado || resultado is ResultadoPedido.Incierto ||
        resultado == ResultadoPedido.Conflicto

    fun segundosRestantes(): BigInteger = plazo?.restantes(System.nanoTime()) ?: BigInteger.ZERO

    fun acciones(ruta: String?, contextoPerdido: Boolean, segundos: BigInteger = segundosRestantes()) =
        accionesPublicacion(ruta != null, ruta != null && ruta == fotoInvalida, enCurso,
            sinResultado || contextoPerdido, resultado, segundos.signum() > 0)

    fun registrar(valor: ResultadoPedido) {
        resultado = valor
        sinResultado = false
        plazo = (valor as? ResultadoPedido.Incierto)?.segundosRestantes
            ?.takeIf { it.signum() > 0 }?.let { PlazoHttp(it, System.nanoTime()) }
    }

    fun reiniciarTrasExito() {
        flujo = null
        captura = null
        resultado = null
        fotoInvalida = null
    }

    fun mensaje(ruta: String?, segundos: BigInteger, contextoPerdido: Boolean): String? = when {
        enCurso -> null
        contextoPerdido || sinResultado || resultado == ResultadoPedido.Conflicto -> MENSAJE_PUBLICACION_INCIERTA
        resultado is ResultadoPedido.Incierto -> if (segundos.signum() > 0)
            "No pudimos confirmar el pedido. Espera $segundos s antes de volver a intentarlo."
        else MENSAJE_PUBLICACION_INCIERTA
        ruta != null && ruta == fotoInvalida -> com.uttt.enverdelivery.app.data.remote.MensajesFoto.dePreparacion(fotoEtapa)
        resultado is ResultadoPedido.Rechazado -> (resultado as ResultadoPedido.Rechazado).mensaje
        resultado == ResultadoPedido.NoDisponible -> "La publicación no está disponible."
        resultado == ResultadoPedido.SesionNoVigente -> "Inicia sesión para publicar tu pedido."
        else -> null
    }
}

private const val MENSAJE_PUBLICACION_INCIERTA = "No pudimos confirmar el pedido. Revisa tus pedidos antes de volver a publicar."

internal fun CreateOrderUiState.aPedido(email: String, nombre: String?): PedidoSolicitante {
    val lat = selectedLat
    val lng = selectedLng
    val coordsOk = lat != null && lng != null && !(lat == 0.0 && lng == 0.0)
    return PedidoSolicitante(
        id = "", idUsuario = email, categoria = selectedCategory.orEmpty(), titulo = orderTitle,
        detalles = specialInstructions, tarifa = tarifa, ubicacionEntrega = locationDetail,
        direccionCampus = selectedAddressLabel, latitud = lat.takeIf { coordsOk },
        longitud = lng.takeIf { coordsOk }, tiempoEntrega = deliveryTime.orEmpty(), nombreSolicitante = nombre
    )
}

private val NOMBRE_CAPTURA = Regex("pedido_[0-9]{8}_[0-9]{6}\\.jpg")

internal fun temporalDeCaptura(cacheDir: File, ruta: String?): File? {
    val archivo = ruta?.let(::File) ?: return null
    if (!NOMBRE_CAPTURA.matches(archivo.name)) return null
    val raiz = File(cacheDir.canonicalFile, "order_photos")
    val esperado = File(raiz, archivo.name)
    // Se compara siempre en forma canónica. En Android `context.cacheDir` es /data/user/0/<pkg>/cache
    // (enlace simbólico) mientras que su forma canónica es /data/data/<pkg>/cache: comparar la ruta
    // tal cual la devuelve `cacheDir` con la canónica rechazaba SIEMPRE la captura legítima.
    // Un `..` o un enlace hacia otra carpeta siguen sin coincidir con la raíz canónica.
    val real = try { archivo.canonicalFile } catch (_: java.io.IOException) { return null }
    return esperado.takeIf { real == it.canonicalFile && it.canonicalFile.parentFile == raiz.canonicalFile && it.isFile }
}

internal const val MENSAJE_AVISO_NO_DISPONIBLE = "No se pudo abrir el pedido de la notificación."

/** Una entrega admite un resultado terminal solo si aún es la última de la misma sesión. */
internal suspend fun procesarAvisoPedido(
    evento: AvisoPedidoEvento,
    sesiones: SessionManager,
    contexto: SessionManager.ContextoOperacion?,
    esVigente: (UUID) -> Boolean,
    confirmar: (UUID) -> Unit,
    recuperarSesion: () -> Unit,
    resolver: suspend (SessionManager.ContextoOperacion, String, Boolean, () -> Boolean) -> ResultadoAviso,
    aplicar: (PedidoSolicitante?) -> Unit
) {
    contexto ?: return
    val vigente = { esVigente(evento.id) }
    if (!vigente() || !sesiones.esVigente(contexto)) return
    val resultado = resolver(contexto, evento.orderId, evento.rol == AvisoPedidoEvento.Rol.SOLICITANTE, vigente)
    coroutineContext.ensureActive()
    if (resultado == ResultadoAviso.Descartado) return
    var sesionRechazada = false
    sesiones.aplicarSiVigente(contexto) {
        if (vigente()) {
            aplicar((resultado as? ResultadoAviso.Abierto)?.pedido)
            confirmar(evento.id)
            if (resultado == ResultadoAviso.NoAutenticado) sesionRechazada = sesiones.invalidarPorHttp(contexto, 401)
        }
    }
    if (sesionRechazada) recuperarSesion()
}
