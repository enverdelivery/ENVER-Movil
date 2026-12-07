package com.uttt.enverdelivery.app.ui.screens.perfil

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.ResultadoAutenticacion
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.rescuer.LecturaPerfil
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil
import com.uttt.enverdelivery.app.data.rescuer.leerPerfilServidor
import com.uttt.enverdelivery.app.ui.components.AlReanudar
import com.uttt.enverdelivery.app.ui.screens.rescuer.DialogoTelefono
import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import com.uttt.enverdelivery.app.ui.screens.pedidos.PedidosLocalState
import com.uttt.enverdelivery.app.ui.screens.usuario.UsuarioUi
import com.uttt.enverdelivery.app.ui.screens.usuario.ValoresPerfil
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.launch

// Color local provisional de la tarjeta de repartidor: aún no existe en el
// tema ENVER (Color.kt). Se mantiene aquí para no tocar el tema compartido.
private val EnverPurpleProf = Color(0xFF6366F1)

// Fila de opción de cuenta (datos provisionales de la maqueta).
// [onClick] opcional: si es null la fila es decorativa (sin apariencia de
// acción real). Si tiene acción, se comporta como botón.
@Composable
private fun AccountOptionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: (() -> Unit)? = null
) {
    val contenido: @Composable () -> Unit = {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg),
            border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = EnverInputBg,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = EnverTextMuted
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = EnverTextMuted
                    )
                }
                if (badge != null) {
                    Surface(color = EnverInputBg, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = badge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = EnverDarkGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = EnverTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
    contenido()
}

// Sección "Perfil" del MainScaffold (FT-05): se integra dentro de la
// estructura compartida (EnverGlobalHeader + barra inferior de MainScaffold),
// sin Scaffold ni encabezado propios. Muestra la identidad REAL del registro
// cuando existe (nombre, correo, comunidad); sin identidad usa placeholders
// neutros. Las estadísticas inician en cero para cuentas nuevas: no hay
// cifras ficticias ni endpoint de perfil en el backend (documentado como deuda).
@Composable
fun PerfilScreen(
    modifier: Modifier = Modifier,
    onCerrarSesion: () -> Unit = {},
    onSesionExpirada: () -> Unit = {},
    telefonoPerfil: TelefonoPerfil? = null,
    rolConsultado: com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica =
        com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.SOLICITANTE,
    onAbrirReputacion: (Double?) -> Unit = {}
) {
    val scrollState = rememberScrollState()

    // Cierre de sesión real (POST /api/v1/auth/logout con Bearer).
    // Siempre se limpia la sesión local; si el servidor no confirma (204), el
    // diálogo lo dice con honestidad y permite salir protegiendo al usuario.
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val authRepository = remember { AuthGraph.repositorio(contexto) }
    // Identidad real (cifrada); se relee en cada entrada a la sección.
    val identidad = remember { AuthGraph.identidad(contexto) }
    var mostrarDialogoCierre by remember { mutableStateOf(false) }
    var cierreEnCurso by remember { mutableStateOf(false) }
    var mensajeCierre by remember { mutableStateOf("") }

    // Fuente de verdad del perfil (§10): GET /api/v1/users/me con Bearer.
    // Sin sesión o en error se conserva la identidad local (registro/login);
    // nunca se inventan campos. null = aún sin respuesta del servidor.
    val usersApi = remember { AuthGraph.usersApi(contexto) }
    val sesiones = remember { AuthGraph.sesion(contexto) }
    val contextoPerfil = remember { sesiones.capturarOperacion() }
    var perfilServidor by remember { mutableStateOf<UsersApi.PerfilDto?>(null) }
    var errorPerfil by remember { mutableStateOf<String?>(null) }
    // Elegibilidad confirmada por servidor; null = desconocida.
    var elegibilidadServidor by remember { mutableStateOf<Boolean?>(null) }
    var recarga by remember { mutableIntStateOf(0) }
    var editandoTelefono by remember { mutableStateOf(false) }

    LaunchedEffect(contextoPerfil, recarga) {
        val actual = contextoPerfil
        if (actual == null) {
            if (!sesiones.haySesion()) onSesionExpirada()
            return@LaunchedEffect
        }
        when (val lectura = leerPerfilServidor(usersApi, sesiones, actual)) {
            is LecturaPerfil.Leida -> sesiones.aplicarSiVigente(actual) {
                elegibilidadServidor = lectura.elegibilidad
                when (val r = lectura.perfil) {
                    is UsersApi.ResultadoPerfil.Ok -> {
                        perfilServidor = r.perfil
                        errorPerfil = null
                    }
                    is UsersApi.ResultadoPerfil.Error ->
                        errorPerfil = "No se pudo actualizar el perfil del servidor."
                    is UsersApi.ResultadoPerfil.Red ->
                        errorPerfil = "Revisa tu conexión para actualizar el perfil."
                }
            }
            LecturaPerfil.SesionRechazada -> onSesionExpirada()
            LecturaPerfil.SesionNoVigente -> {
                elegibilidadServidor = null
                if (!sesiones.haySesion()) onSesionExpirada()
            }
        }
    }
    AlReanudar { recarga++ }

    // Nombre/correo: servidor (§10) si responde; si no, identidad local.
    val nombreMostrar = perfilServidor?.fullName
        ?.trim()?.takeIf { it.isNotEmpty() }
        ?: UsuarioUi.nombre(identidad)
    val correoMostrar = perfilServidor?.email
        ?.trim()?.takeIf { it.isNotEmpty() }
        ?: UsuarioUi.correo(identidad)
    val telefonoMostrar = perfilServidor?.phone
        ?.trim()?.takeIf { it.isNotEmpty() }
        ?: ValoresPerfil.TELEFONO_NO_DISPONIBLE
    val reputacionServidor = perfilServidor?.rating?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    val reputacionNumero = reputacionServidor?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 1.0..5.0 }
    val reputacionMostrar = reputacionNumero?.let { String.format(java.util.Locale.US, "%.1f de 5", it) }
        ?: reputacionServidor ?: "Sin valoraciones"
    val resumen = com.uttt.enverdelivery.app.ui.screens.usuario.rememberResumenPerfil(recarga, elegibilidadServidor).value
    val esRepartidorVista = rolConsultado == com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.REPARTIDOR
    val nivelMostrar = resumen?.let { if (esRepartidorVista) it.nivelRepartidor else it.nivelSolicitante } ?: 1

    // Estado de repartidor por cuenta (FT-08): NO se limpia en logout.
    val rescuerStore = remember { AuthGraph.rescuerStore(contexto) }
    val rescuerToken = remember { AuthGraph.tokenActual(contexto) }
    val rescuerAccountKey = remember(rescuerToken, identidad) {
        RescuerAccountKey.from(rescuerToken, identidad)
    }
    var rescuerEstado by remember(rescuerAccountKey) {
        mutableStateOf(
            rescuerAccountKey?.let { rescuerStore.load(it) } ?: EstadoPerfilRepartidor()
        )
    }
    // La marca local nunca basta para mostrar el perfil como activo.
    val rescuerActivo = elegibilidadServidor == true
    var mostrarReglas by remember { mutableStateOf(false) }
    var mostrarBancos by remember { mutableStateOf(false) }
    var mostrarDesactivar by remember { mutableStateOf(false) }

    // «Eliminar cuenta»: contrato aprobado DELETE /users/me (§ACCOUNT DELETION).
    // La máquina NO simula éxito: el repositorio real ejecuta el DELETE y
    // registra el resultado del servidor. Tras 204 se limpia la sesión local.
    val usersApiRecuerda = remember { AuthGraph.usersApi(contexto) }
    val tokenEliminar = remember { AuthGraph.tokenActual(contexto) }
    val sesionMgr = remember { AuthGraph.sesion(contexto) }
    val eliminarCuenta = remember {
        EliminarCuentaMaquina(
            CuentaEliminacionApi(usersApiRecuerda) { tokenEliminar }
        )
    }
    var mensajeEliminar by remember { mutableStateOf<String?>(null) }
    var borradoEnCurso by remember { mutableStateOf(false) }

    // Al salir se limpia TODO lo local: sesión+identidad (en el repositorio) y
    // los pedidos en memoria de esta cuenta (nada del usuario anterior queda).
    fun salirDeLaSesion() {
        PedidosLocalState.limpiar()
        com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier.limpiarAlCerrarSesion(contexto)
        com.uttt.enverdelivery.app.data.push.FcmTokenStore(contexto).limpiar()
        onCerrarSesion()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(scrollState)
    ) {
        // --- TARJETA PRINCIPAL DE PERFIL CON BANNER ---
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                // Banner superior simulado con imagen de campus
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(Color(0xFF334155))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // Correo Tec
                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 4.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = EnverGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Comunidad ${UsuarioUi.comunidad(identidad)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B)
                                )
                            }
                        }

                        // Rango inicial del rescatista
                        Surface(
                            color = com.uttt.enverdelivery.app.ui.screens.usuario.ColoresNivel.fondo(nivelMostrar),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = com.uttt.enverdelivery.app.data.estadisticas.NivelesRol.texto(nivelMostrar, rolConsultado),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = com.uttt.enverdelivery.app.ui.screens.usuario.ColoresNivel.texto(nivelMostrar),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Contenido del perfil
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Avatar superpuesto (simulado con círculo)
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .offset(y = (-32.dp))
                                .clip(CircleShape)
                                .background(Color(0xFFCBD5E1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "👤", fontSize = 28.sp)
                        }

                        // Indicador del modo actual. Sólo existe el rol Solicitante
                        // y no hay cambio de rol implementado: se muestra como
                        // etiqueta estática (sin botón que aparente una acción).
                        Surface(
                            color = EnverDarkGreen,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Modo Solicitante",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Datos personales: servidor (users/me) o identidad local
                    Column(modifier = Modifier.offset(y = (-20.dp))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = nombreMostrar,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = EnverGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = correoMostrar,
                            fontSize = 12.sp,
                            color = EnverTextMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = ValoresPerfil.CAMPUS,
                                fontSize = 11.sp,
                                color = EnverTextMuted
                            )
                        }
                        if (errorPerfil != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = errorPerfil!!,
                                fontSize = 11.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- SECCIÓN: IMPACTO EN EL CAMPUS ---
        Text(
            text = "Impacto en el Campus",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tarjeta Reputación (abre «Mi calidad de repartidor»)
            Card(
                onClick = { onAbrirReputacion(reputacionNumero) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = EnverInputBg,
                            shape = CircleShape,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "★",
                                    fontSize = 12.sp,
                                    color = EnverDarkGreen
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "REPUTACIÓN",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = EnverTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = reputacionMostrar,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = if (reputacionServidor != null) "Promedio de valoraciones · toca para ver tu calidad" else "Aún sin valoraciones · toca para ver tu calidad",
                        fontSize = 10.sp,
                        color = EnverTextMuted
                    )
                }
            }

            // Tarjeta Entregas Hechas
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = Color(0xFFE0E7FF),
                            shape = CircleShape,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.DirectionsRun,
                                    contentDescription = null,
                                    tint = EnverPurpleProf,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = resumen?.entregasCompletadas?.toString() ?: "…",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Entregas Hechas",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = resumen?.let { if (it.entregasCompletadas == 0) "Aún sin entregas" else com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil.textoEntregas(it.entregasCompletadas) } ?: "Cargando…",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = EnverTextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tarjeta Racha Activa
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "🔥", fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RACHA ACTIVA",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = EnverTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = resumen?.let { com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil.textoRacha(it.racha) } ?: "…",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = resumen?.let { if (it.racha == 0) "Completa una entrega para iniciar tu racha" else "Días con entregas completadas" } ?: "Cargando…",
                        fontSize = 10.sp,
                        color = EnverTextMuted
                    )
                }
            }

            // Tarjeta Rescates Pedidos
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "⚡", fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = resumen?.rescatesPedidos?.toString() ?: "…",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Rescates Pedidos",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = resumen?.let { com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil.textoRescates(it.rescatesPedidos) } ?: "Cargando…",
                        fontSize = 10.sp,
                        color = EnverTextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- SECCIÓN: INSIGNIAS Y MÉRITOS ---
        Text(
            text = "Insignias y Méritos",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.FlashOn,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Resuelve Rápido",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Entrega express en menos de 15 min",
                        fontSize = 10.sp,
                        color = EnverTextMuted
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Semana Parciales",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Sin rescates registrados en esta semana",
                        fontSize = 10.sp,
                        color = EnverTextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- SECCIÓN: CUENTA Y OPERACIONES ---
        Text(
            text = "Cuenta y Operaciones",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Tarjeta Morada de Perfil de Repartidor
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EnverPurpleProf),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.TwoWheeler,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Perfil de Repartidor",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(color = Color.White, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = if (rescuerActivo) "Activo" else ValoresPerfil.PROXIMAMENTE,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = EnverPurpleProf,
                                modifier = Modifier.padding(
                                    horizontal = 6.dp,
                                    vertical = 2.dp
                                )
                            )
                        }
                    }
                    Text(
                        text = if (rescuerActivo) {
                            "UTTT · Campus Central · Rol Repartidor"
                        } else {
                            "Gana dinero entre clases libres y huecos"
                        },
                        fontSize = 11.sp,
                        color = Color(0xFFE0E7FF)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Opciones del perfil de repartidor (solo cuando está activado).
        // Consultas locales al store cifrado por cuenta; sin endpoints nuevos.
        if (rescuerActivo) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccountOptionItem(
                    icon = Icons.Outlined.MenuBook,
                    title = "Reglas del repartidor",
                    subtitle = "Versión aceptada: ${rescuerEstado.versionReglasAceptada ?: "—"}",
                    badge = null,
                    onClick = { mostrarReglas = true }
                )
                AccountOptionItem(
                    icon = Icons.Outlined.CreditCard,
                    title = "Datos bancarios del repartidor",
                    subtitle = if (rescuerEstado.tieneDatosBancarios()) {
                        "Cuenta guardada · cifrada en este dispositivo"
                    } else {
                        "Sin datos bancarios registrados"
                    },
                    badge = null,
                    onClick = { mostrarBancos = true }
                )
                AccountOptionItem(
                    icon = Icons.Outlined.PauseCircle,
                    title = "Estado y desactivación",
                    subtitle = if (rescuerEstado.enGuardia) "Activo · En guardia" else "Activo · Fuera de servicio",
                    badge = null,
                    onClick = { mostrarDesactivar = true }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Lista de opciones de cuenta
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AccountOptionItem(
                icon = Icons.Outlined.Badge,
                title = "Datos Personales y WhatsApp",
                subtitle = telefonoMostrar,
                badge = if (telefonoPerfil != null || perfilServidor?.phone != null) null
                else ValoresPerfil.PROXIMAMENTE,
                onClick = telefonoPerfil?.let { { editandoTelefono = true } }
            )
            AccountOptionItem(
                icon = Icons.Outlined.CreditCard,
                title = "Métodos de Pago y Retiro CLABE",
                subtitle = ValoresPerfil.PAGO_NO_DISPONIBLE,
                badge = ValoresPerfil.PROXIMAMENTE
            )
            AccountOptionItem(
                icon = Icons.Outlined.Gavel,
                title = "Historial de Mediación",
                subtitle = "Reportes o disputas de pedidos",
                badge = ValoresPerfil.PROXIMAMENTE
            )
            AccountOptionItem(
                icon = Icons.Outlined.MenuBook,
                title = "Código de Honor y Convivencia Campus",
                subtitle = "Reglamento solidario de rescates",
                badge = ValoresPerfil.PROXIMAMENTE
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Botón Cerrar Sesión (pide confirmación antes de llamar a la API)
        OutlinedButton(
            onClick = {
                if (!cierreEnCurso) {
                    mensajeCierre = ""
                    mostrarDialogoCierre = true
                }
            },
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFFEF4444)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color(0xFFEF4444)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cerrar Sesión",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Botón Eliminar cuenta (FT-09 T-D2): preparado para contrato futuro;
        // NO borra datos ni llama logout hoy (máquina EliminarCuentaMaquina).
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { eliminarCuenta.abrir() },
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFFEF4444)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color(0xFFEF4444)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = EliminarCuentaMaquina.TEXTO_BOTON,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (editandoTelefono && telefonoPerfil != null) {
        DialogoTelefono(
            telefonoPerfil = telefonoPerfil,
            inicial = perfilServidor?.phone.orEmpty(),
            textoCerrar = "Cerrar",
            onGuardado = { guardado ->
                editandoTelefono = false
                perfilServidor = perfilServidor?.copy(phone = guardado)
                recarga++
            },
            onSesionPerdida = { if (!sesiones.haySesion()) onSesionExpirada() },
            onCerrar = { editandoTelefono = false }
        )
    }

    // --- DIÁLOGO DE REGLAS VERSIONADAS DEL REPARTIDOR (consulta local) ---
    if (mostrarReglas) {
        AlertDialog(
            onDismissRequest = { mostrarReglas = false },
            title = {
                Text(text = "Reglas del repartidor", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "Versión aceptada: " +
                            (rescuerEstado.versionReglasAceptada?.toString() ?: "sin registro")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = RescuerReglas.TEXTO_ACEPTACION,
                        fontSize = 12.sp,
                        color = EnverTextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "La versión aceptada es un registro de este dispositivo, " +
                            "no una constancia del servidor.",
                        fontSize = 11.sp,
                        color = EnverTextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarReglas = false }) {
                    Text(text = "Cerrar")
                }
            }
        )
    }

    // --- DIÁLOGO DE DATOS BANCARIOS (solo cifrados; sin CLABE en claro) ---
    if (mostrarBancos) {
        AlertDialog(
            onDismissRequest = { mostrarBancos = false },
            title = {
                Text(text = "Datos bancarios", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    if (rescuerEstado.tieneDatosBancarios()) {
                        Text(text = "Titular: ${rescuerEstado.titular}")
                        Spacer(modifier = Modifier.height(6.dp))
                        // Enmascaramiento sin exponer la cuenta completa.
                        val cuenta = rescuerEstado.cuenta.orEmpty()
                        val enmascarada = when {
                            cuenta.length <= 4 -> "••••"
                            else -> "•••• ${cuenta.takeLast(4)}"
                        }
                        Text(text = "Cuenta: $enmascarada")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Guardada cifrada en este dispositivo (Keystore). " +
                                "No se envía a diagnósticos ni a copias de seguridad.",
                            fontSize = 11.sp,
                            color = EnverTextMuted
                        )
                    } else {
                        Text(
                            text = "Aún no hay datos bancarios. Puedes completarlos " +
                                "desde el flujo de activación (Frame208).",
                            fontSize = 12.sp,
                            color = EnverTextMuted
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarBancos = false }) {
                    Text(text = "Cerrar")
                }
            }
        )
    }

    // --- DIÁLOGO ESTADO / DESACTIVACIÓN (bloqueada: sin conteo de entregas activas en contrato) ---
    if (mostrarDesactivar) {
        AlertDialog(
            onDismissRequest = { mostrarDesactivar = false },
            title = {
                Text(text = "Estado del perfil", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = if (rescuerEstado.enGuardia) {
                            "En guardia · disponible para pedidos"
                        } else {
                            "Fuera de servicio"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "La desactivación del perfil de repartidor no está " +
                            "disponible aún: requiere verificar entregas activas en " +
                            "el servidor (endpoint sin contrato aprobado).",
                        fontSize = 12.sp,
                        color = EnverTextMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tu activación y datos se conservan cifrados en este dispositivo.",
                        fontSize = 11.sp,
                        color = EnverTextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarDesactivar = false }) {
                    Text(text = "Entendido")
                }
            }
        )
    }

    // --- DIÁLOGO DE CONFIRMACIÓN: ELIMINAR CUENTA (contrato DELETE /users/me) ---
    if (eliminarCuenta.estado == EstadoEliminarCuenta.CONFIRMACION) {
        AlertDialog(
            onDismissRequest = { if (!borradoEnCurso) eliminarCuenta.cancelar() },
            title = {
                Text(
                    text = EliminarCuentaMaquina.TITULO_CONFIRMACION,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(text = EliminarCuentaMaquina.MENSAJE_CONFIRMACION) },
            confirmButton = {
                TextButton(
                    enabled = !borradoEnCurso,
                    onClick = {
                        // Solo avanza la máquina y lanza el DELETE real.
                        // El éxito lo decide el servidor (204).
                        mensajeEliminar = eliminarCuenta.confirmar()
                        borradoEnCurso = true
                    }
                ) {
                    Text(text = EliminarCuentaMaquina.CONFIRMAR)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !borradoEnCurso,
                    onClick = { eliminarCuenta.cancelar() }
                ) {
                    Text(text = EliminarCuentaMaquina.CANCELAR)
                }
            }
        )
    }

    // Ejecución real del borrado (solo si la máquina está en fase de mensaje
    // con servicio disponible). Tras 204: limpiar sesión local y salir.
    LaunchedEffect(borradoEnCurso, eliminarCuenta.estado) {
        if (!borradoEnCurso) return@LaunchedEffect
        if (eliminarCuenta.estado != EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE) {
            return@LaunchedEffect
        }
        // Si confirmar() ya dejó un mensaje de no-sesión, no invocar la API.
        val enCurso = eliminarCuenta.mensajeResultado
        if (enCurso != EliminarCuentaMaquina.MENSAJE_EN_CURSO) {
            borradoEnCurso = false
            mensajeEliminar = enCurso
            return@LaunchedEffect
        }
        val repositorio = CuentaEliminacionApi(usersApiRecuerda) { tokenEliminar }
        val r = repositorio.eliminar()
        eliminarCuenta.resultado(r)
        mensajeEliminar = eliminarCuenta.mensajeResultado
        borradoEnCurso = false
        if (r is ResultadoEliminacionCuenta.Confirmado) {
            // Solo 204 confirma: limpiar token/sesión local y regresar a Login.
            PedidosLocalState.limpiar()
            rescuerAccountKey?.let { rescuerStore.save(it, EstadoPerfilRepartidor()) }
            sesionMgr.cerrarSesionLocal()
            salirDeLaSesion()
        }
    }

    // --- DIÁLOGO: RESULTADO DE ELIMINACIÓN (honesto, sin éxito inventado) ---
    if (eliminarCuenta.estado == EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE) {
        AlertDialog(
            onDismissRequest = {
                eliminarCuenta.cerrarMensaje()
                mensajeEliminar = null
            },
            title = {
                Text(
                    text = EliminarCuentaMaquina.TEXTO_BOTON,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = mensajeEliminar
                        ?: eliminarCuenta.mensajeResultado
                        ?: EliminarCuentaMaquina.MENSAJE_NO_DISPONIBLE_CONTRATO
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        eliminarCuenta.cerrarMensaje()
                        mensajeEliminar = null
                    }
                ) {
                    Text(text = "Entendido")
                }
            }
        )
    }

    // --- DIÁLOGO DE CONFIRMACIÓN DE CIERRE DE SESIÓN ---
    if (mostrarDialogoCierre) {
        AlertDialog(
            onDismissRequest = {
                if (!cierreEnCurso) mostrarDialogoCierre = false
            },
            title = {
                Text(
                    text = "Cerrar sesión",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (mensajeCierre.isEmpty()) {
                        "¿Seguro que quieres cerrar sesión en ENVER?"
                    } else {
                        mensajeCierre
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (mensajeCierre.isNotEmpty()) {
                            // La sesión local ya fue limpia: se sale protegiendo al
                            // usuario (el mensaje anterior ya informó el estado real).
                            mostrarDialogoCierre = false
                            salirDeLaSesion()
                        } else if (!cierreEnCurso) {
                            cierreEnCurso = true
                            scope.launch {
                                val resultado = authRepository.cerrarSesion()
                                cierreEnCurso = false
                                if (resultado is ResultadoAutenticacion.Exito) {
                                    mostrarDialogoCierre = false
                                    salirDeLaSesion()
                                } else {
                                    mensajeCierre =
                                        (resultado as ResultadoAutenticacion.Error).mensaje
                                }
                            }
                        }
                    },
                    enabled = !cierreEnCurso
                ) {
                    if (cierreEnCurso) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (mensajeCierre.isEmpty()) {
                                "Cerrar sesión"
                            } else {
                                "Salir de la app"
                            }
                        )
                    }
                }
            },
            dismissButton = {
                if (mensajeCierre.isEmpty()) {
                    TextButton(
                        onClick = { mostrarDialogoCierre = false },
                        enabled = !cierreEnCurso
                    ) {
                        Text(text = "Cancelar")
                    }
                }
            }
        )
    }
}
