package com.uttt.enverdelivery.app.ui.screens.rescuer

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento
import com.uttt.enverdelivery.app.ui.components.navigation.MENSAJE_AVISO_NO_DISPONIBLE
import com.uttt.enverdelivery.app.ui.components.navigation.procesarAvisoPedido
import java.util.UUID

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.FuentePedidos
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidor
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidorMapper
import com.uttt.enverdelivery.app.data.rescuer.RescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.RescuerStateStore
import com.uttt.enverdelivery.app.data.rescuer.ResultadoFeed
import com.uttt.enverdelivery.app.ui.screens.usuario.UsuarioUi
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame213 — Home de repartidor ACTIVADO.
 * En guardia ≠ activado. Feed demo/real con separación visible.
 * Sin header/navbar propios (MainScaffold los aporta).
 */
@Composable
fun RescuerHomeScreen(
    estado: EstadoPerfilRepartidor,
    accountKey: String?,
    store: RescuerStateStore,
    feedRepo: RescuerFeedRepository,
    nombreCompleto: String?,
    rescuerEnabledServidor: Boolean? = null,
    mensajeInscripcion: String? = null,
    inscribiendo: Boolean = false,
    onReintentarInscripcion: (() -> Unit)? = null,
    onElegibilidadActualizada: ((Boolean?) -> Unit)? = null,
    avisoPedido: AvisoPedidoEvento? = null,
    esAvisoVigente: (UUID) -> Boolean = { false },
    onAvisoConfirmado: (UUID) -> Unit = {},
    onSesionAvisoRechazada: () -> Unit = {},
    onNecesitoAlgo: () -> Unit,
    onEstadoCambiado: (EstadoPerfilRepartidor) -> Unit,
    modifier: Modifier = Modifier
) {
    var enGuardia by remember(estado) { mutableStateOf(estado.enGuardia) }
    // La guardia solo está activa con elegibilidad confirmada por el servidor.
    val habilitado = rescuerEnabledServidor == true
    val guardiaActiva = enGuardia && habilitado
    val avisarEnGuardia by rememberUpdatedState(guardiaActiva)
    val context = LocalContext.current
    val token = remember { AuthGraph.tokenActual(context) }
    // Producción: SIEMPRE REAL. Sin sesión → estado "requiere sesión"
    // (nunca fallback silencioso a DEMO; §flujo real del encargo).
    // El código DEMO queda para tests aislados vía pedidoSolicitanteRepoDemo.
    val tieneSesion = token != null
    val fuente = FuentePedidos.REAL
    var filtro by remember { mutableStateOf(FiltroFeed.TODOS) }
    var pedidoSeleccionado by remember { mutableStateOf<PedidoRepartidor?>(null) }

    // Con sesión: repo REAL (listarDisponibles = GET /orders).
    // Sin sesión: NO se carga feed DEMO en producción.
    val pedidoRepo = remember { AuthGraph.pedidoSolicitanteRepo(context) }
    val pedidoStore = remember { AuthGraph.pedidoSolicitanteStore(context) }
    val revision by pedidoStore.revision.collectAsState()
    var pedidosCompartidos by remember { mutableStateOf<List<PedidoSolicitante>?>(null) }
    var pedidoCompartidoActivo by remember { mutableStateOf<PedidoSolicitante?>(null) }
    var errorReal by remember { mutableStateOf<String?>(null) }
    var errorNotificacion by remember { mutableStateOf<String?>(null) }
    var entregaDelDetalle by remember { mutableStateOf<UUID?>(null) }
    var cargandoReal by remember { mutableStateOf(false) }
    // Primera carga del feed: siembra dedup para NO avisar pedidos históricos.
    var baselineSembrado by remember { mutableStateOf(false) }
    val idRepartidor = accountKey ?: ""

    // FT-11 R9: al activar disponibilidad se pide el permiso de avisos (API 33+).
    // Si se deniega, la disponibilidad queda activa y la app sigue funcionando
    // sin avisos (sin crashear, sin insistir).
    val permisoAvisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* resultado: permiso concedido o no; notificaciones lo evalúan por estado. */ }

    LaunchedEffect(fuente, revision, tieneSesion) {
        if (!tieneSesion) {
            // Sin sesión: error honesto + recuperación (login). Sin DEMO.
            pedidosCompartidos = null
            errorReal = "Inicia sesión para ver los pedidos del servidor."
            cargandoReal = false
            return@LaunchedEffect
        }
        // Disponibles (PUBLICADO) + los que ya tomé y siguen activos.
        // REAL: mios via GET /orders/assigned-to-me (§22).
        // null = error de carga (no se rellena con vacío ni con DEMO).
        cargandoReal = true
        // P1 latencia: las dos lecturas del feed corren en paralelo
        // (ciclo = max(T1,T2) en vez de T1+T2; el intervalo de polling
        // no cambia). Si alguna falla → null (sin mezclar vacío con error).
        val par = coroutineScope {
            val d = async { pedidoRepo.listarDisponibles() }
            val a = async { pedidoRepo.listarAsignados(idRepartidor) }
            Pair(d.await(), a.await())
        }
        val disponibles: List<PedidoSolicitante>? = par.first
        val mios: List<PedidoSolicitante>? = par.second
        if (disponibles == null || mios == null) {
            pedidosCompartidos = null
            errorReal = "No se pudo cargar el feed real. Revisa tu conexión."
            cargandoReal = false
        } else {
            errorReal = null
            cargandoReal = false
            pedidosCompartidos = com.uttt.enverdelivery.app.data.rescuer.ListaPedidosRepartidor.componer(disponibles, mios)
            // Primera carga: marcar ids existentes como conocidos SIN avisar
            // (evita notificar el histórico completo al abrir el feed).
            if (!baselineSembrado) {
                com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
                    .sembrarIds(
                        context,
                        disponibles
                            .filter {
                                it.etapa == com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO
                            }
                            .map { it.id }
                    )
                baselineSembrado = true
            }
        }
    }

    // REAL: polling razonado del feed mientras la pantalla es visible
    // (multi-dispositivo: publicación/aceptación en el otro equipo).
    // Intervalo conservador (5 s); se cancela al salir de la pantalla.
    // Notificación local solo si sigue Publicado + dedup (SolicitudNotifier).
    // P1: lecturas en paralelo por ciclo (ver comentario arriba).
    LaunchedEffect(fuente, tieneSesion) {
        if (!tieneSesion) return@LaunchedEffect
        // Cadencia fija: el tiempo de lectura cuenta dentro de los 5 s (antes se sumaba: 5 s + lectura).
        var duracionCiclo = 0L
        while (true) {
            delay(com.uttt.enverdelivery.app.data.ubicacion.SeguimientoUbicacion.esperaHastaProximoCiclo(5_000L, duracionCiclo))
            val inicioCiclo = android.os.SystemClock.elapsedRealtime()
            val parCiclo = coroutineScope {
                val d = async { pedidoRepo.listarDisponibles() }
                val a = async { pedidoRepo.listarAsignados(idRepartidor) }
                Pair(d.await(), a.await())
            }
            duracionCiclo = android.os.SystemClock.elapsedRealtime() - inicioCiclo
            val disponibles: List<PedidoSolicitante>? = parCiclo.first
            val asignados: List<PedidoSolicitante>? = parCiclo.second
            if (disponibles == null || asignados == null) {
                errorReal = "No se pudo cargar el feed real. Revisa tu conexión."
                cargandoReal = false
                continue
            }
            errorReal = null
            cargandoReal = false
            pedidosCompartidos = com.uttt.enverdelivery.app.data.rescuer.ListaPedidosRepartidor.componer(disponibles, asignados)
            // Primera pasada del polling (si la carga inicial falló): sembrar
            // baseline sin avisar; solo pedidos NUEVOS después generan aviso.
            if (!baselineSembrado) {
                com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
                    .sembrarIds(
                        context,
                        disponibles
                            .filter {
                                it.etapa == com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO
                            }
                            .map { it.id }
                    )
                baselineSembrado = true
            } else if (avisarEnGuardia) {
                // Aviso local (no push) de nuevas solicitudes en el feed REAL.
                disponibles
                    .filter { it.etapa == com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO }
                    .forEach { p ->
                        com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier
                            .avisarNuevaSolicitud(
                                context = context,
                                enGuardia = true,
                                idPedido = p.id,
                                titulo = p.titulo,
                                tarifa = p.tarifa
                            )
                    }
            }
        }
    }

    // La consulta del ID no depende de que el feed haya cargado correctamente.
    LaunchedEffect(avisoPedido?.id) {
        val evento = avisoPedido ?: return@LaunchedEffect
        val sesiones = AuthGraph.sesion(context)
        val sesion = sesiones.capturarOperacion() ?: return@LaunchedEffect
        if (!esAvisoVigente(evento.id)) return@LaunchedEffect
        errorNotificacion = null
        pedidoCompartidoActivo = null
        pedidoSeleccionado = null
        procesarAvisoPedido(
            evento, sesiones, sesion, esAvisoVigente, onAvisoConfirmado, onSesionAvisoRechazada,
            pedidoRepo::resolverAviso
        ) { pedido ->
            entregaDelDetalle = evento.id
            val completado = pedido?.etapa == EtapaPedido.COMPLETADO
            pedidoCompartidoActivo = pedido?.takeUnless { completado }
            pedidoSeleccionado = pedido?.takeIf { completado }?.let(PedidoRepartidorMapper::desde)
            errorNotificacion = MENSAJE_AVISO_NO_DISPONIBLE.takeIf { pedido == null }
        }
    }

    val resultado: ResultadoFeed = when {
        !tieneSesion ->
            ResultadoFeed.Error("Inicia sesión para ver los pedidos del servidor.")
        cargandoReal || (pedidosCompartidos == null && errorReal == null) ->
            ResultadoFeed.Cargando
        errorReal != null ->
            ResultadoFeed.Error(errorReal!!)
        pedidosCompartidos.isNullOrEmpty() ->
            ResultadoFeed.Vacio
        else -> ResultadoFeed.Disponible(
            pedidos = pedidosCompartidos!!.map(PedidoRepartidorMapper::desde),
            esDemo = false
        )
    }
    val pedidosBase = when (resultado) {
        is ResultadoFeed.Disponible -> resultado.pedidos
        else -> emptyList()
    }
    val pedidosVisibles = RescuerFeedFilter.aplicar(pedidosBase, filtro)

    // FT-11: pedido compartido abierto → subflujo completo del repartidor.
    val compartido = pedidoCompartidoActivo
    if (compartido != null) {
        key(entregaDelDetalle) {
            RescuerPedidoFlowHost(
                pedidoInicial = compartido,
                idRepartidor = idRepartidor,
                onVolverAlFeed = { pedidoCompartidoActivo = null },
                rescuerHabilitado = rescuerEnabledServidor,
                onElegibilidadActualizada = onElegibilidadActualizada,
                modifier = modifier
            )
        }
        return
    }

    if (pedidoSeleccionado != null) {
        RescuerOrderDetailScreen(
            pedido = pedidoSeleccionado!!,
            onAtras = { pedidoSeleccionado = null },
            modifier = modifier
        )
        return
    }

    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EnverBackground)
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Saludo + En guardia
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (guardiaActiva) EnverGreen else Color(0xFF94A3B8))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = UsuarioUi.saludo(nombreCompleto),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (guardiaActiva) "Disponible para nuevos pedidos" else "No disponible para nuevos pedidos",
                    fontSize = 12.sp,
                    color = if (guardiaActiva) EnverDarkGreen else TextGray,
                    modifier = Modifier.padding(start = 18.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (guardiaActiva) EnverGreen.copy(alpha = 0.12f) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (guardiaActiva) "En guardia" else "Fuera de servicio",
                        color = if (guardiaActiva) EnverDarkGreen else TextGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Switch(
                    checked = guardiaActiva,
                    enabled = habilitado,
                    onCheckedChange = { nuevo ->
                        enGuardia = nuevo
                        val actualizado = estado.copy(enGuardia = nuevo)
                        if (accountKey != null) store.save(accountKey, actualizado)
                        onEstadoCambiado(actualizado)
                        if (nuevo &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = EnverGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color.LightGray
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Badge nivel + campus
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(12.dp)) {
                Text(
                    text = "Nivel 1 · Repartidor",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EnverDarkGreen
                )
            }
            Text(
                text = when {
                    rescuerEnabledServidor == null ->
                        "Elegibilidad: desconocida"
                    rescuerEnabledServidor -> "Elegibilidad: habilitada"
                    else -> "Elegibilidad: deshabilitada"
                },
                fontSize = 11.sp,
                color = when (rescuerEnabledServidor) {
                    true -> EnverDarkGreen
                    false -> Color(0xFFDC2626)
                    null -> TextGray
                },
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!mensajeInscripcion.isNullOrBlank()) {
            Text(
                text = mensajeInscripcion,
                fontSize = 11.sp,
                color = Color(0xFFB45309),
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        // False vuelve a reglas; desconocido solo reconsulta el estado.
        if ((rescuerEnabledServidor == false || rescuerEnabledServidor == null) &&
            onReintentarInscripcion != null
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = { if (!inscribiendo) onReintentarInscripcion() },
                enabled = !inscribiendo,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EnverDarkGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        rescuerEnabledServidor == false -> "Reintentar inscripción"
                        else -> "Verificar elegibilidad"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tabs dual
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFF2F3FF)
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onNecesitoAlgo,
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingBag,
                        contentDescription = null,
                        tint = TextDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(text = "Necesito algo", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextDark)
                }
                Button(
                    onClick = { /* ya en repartidor */ },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TwoWheeler,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(text = "Quiero repartir", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Fuente: SIEMPRE REAL en producción (sin toggle DEMO).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Pedidos disponibles", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
        }
        Text(
            text = when {
                !tieneSesion -> "REAL · requiere sesión"
                errorReal != null -> "REAL · sin conexión al servidor"
                else -> "REAL · Pedidos del servidor (sesión activa)"
            },
            fontSize = 11.sp,
            color = when {
                !tieneSesion -> TextGray
                errorReal != null -> Color(0xFFDC2626)
                else -> EnverDarkGreen
            },
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filtros
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FiltroChip("Todos", filtro == FiltroFeed.TODOS) { filtro = FiltroFeed.TODOS }
            FiltroChip("Urgentes", filtro == FiltroFeed.URGENTES) { filtro = FiltroFeed.URGENTES }
            FiltroChip("Cercanos", filtro == FiltroFeed.CERCANOS) { filtro = FiltroFeed.CERCANOS }
        }

        Spacer(modifier = Modifier.height(12.dp))

        errorNotificacion?.let { mensaje ->
            Text(text = mensaje, fontSize = 12.sp, color = TextDark)
        }
        when (resultado) {
            is ResultadoFeed.Cargando -> Text(
                text = "Cargando pedidos…",
                fontSize = 13.sp,
                color = TextGray,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            ResultadoFeed.SinContrato -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = EnverCardBg,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Feed real no disponible",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No se pudo consultar el servidor. Revisa tu sesión e inténtalo de nuevo.",
                            fontSize = 12.sp,
                            color = TextGray,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
            ResultadoFeed.Vacio, is ResultadoFeed.Error -> {
                if (resultado is ResultadoFeed.Error) {
                    Text(
                        text = resultado.mensaje,
                        fontSize = 12.sp,
                        color = Color(0xFFDC2626),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = EnverCardBg,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (errorReal != null || !tieneSesion)
                                "No se pudo cargar" else "Ningún Artículo Solicitado",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (!tieneSesion)
                                "Inicia sesión para ver los pedidos reales del servidor."
                            else if (errorReal != null)
                                "Error de red o del servidor. Revisa tu conexión e inténtalo de nuevo."
                            else "No hay pedidos en esta categoría por el momento.",
                            fontSize = 12.sp,
                            color = TextGray
                        )
                    }
                }
            }
            is ResultadoFeed.Disponible -> {
                Text(
                    text = "${pedidosVisibles.size} activos",
                    fontSize = 12.sp,
                    color = TextGray,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (pedidosVisibles.isEmpty()) {
                    Text(
                        text = "No hay pedidos con este filtro.",
                        fontSize = 12.sp,
                        color = TextGray,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    pedidosVisibles.forEach { pedido ->
                        PedidoCardRepartidor(
                            pedido = pedido,
                            onClick = {
                                val compartido =
                                    pedidosCompartidos?.firstOrNull { it.id == pedido.id }
                                if (compartido != null) {
                                    pedidoCompartidoActivo = compartido
                                } else {
                                    pedidoSeleccionado = pedido
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Nivel 1 · sin progresión inventada hasta reglas de negocio aprobadas",
            fontSize = 10.sp,
            color = TextGray
        )
    }
}

@Composable
private fun FiltroChip(label: String, activo: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = activo,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(20.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            selectedContainerColor = Color(0xFFE6F4EA),
            selectedLabelColor = EnverDarkGreen,
            labelColor = TextGray
        )
    )
}

@Composable
private fun PedidoCardRepartidor(pedido: PedidoRepartidor, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (pedido.esUrgente) Color(0xFFFFFBEB) else Color(0xFFEFF6FF)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pedido.categoria,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (pedido.esDemo) {
                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "DEMO",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFB45309)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(pedido.articulos, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "TU GANANCIA TOTAL",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TextGray
            )
            Text(pedido.ganancia, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = EnverDarkGreen)
            if (!pedido.bonoTexto.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = Color(0xFFFEF9C3), shape = RoundedCornerShape(10.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(pedido.bonoTexto, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                        if (!pedido.bonoDetalle.isNullOrBlank()) {
                            Text(pedido.bonoDetalle, fontSize = 10.sp, color = Color(0xFFB45309))
                        }
                    }
                }
            }
            if (!pedido.contextoTiempo.isNullOrBlank() || !pedido.tiempoRestante.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = Color(0xFFF8FAFC), shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = EnverDarkGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            if (!pedido.contextoTiempo.isNullOrBlank()) {
                                Text(pedido.contextoTiempo, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                            }
                            if (!pedido.tiempoRestante.isNullOrBlank()) {
                                Text(pedido.tiempoRestante, fontSize = 11.sp, color = TextGray)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = listOfNotNull(pedido.nombreSolicitante, pedido.infoSolicitante).joinToString(" · "),
                    fontSize = 11.sp,
                    color = TextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ver detalles", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EnverDarkGreen)
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
