package com.uttt.enverdelivery.app.ui.screens.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MenuBook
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
import androidx.compose.runtime.getValue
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
@Composable
private fun AccountOptionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EnverCardBg),
        border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
        modifier = Modifier.fillMaxWidth()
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

// Sección "Perfil" del MainScaffold (FT-05): se integra dentro de la
// estructura compartida (EnverGlobalHeader + barra inferior de MainScaffold),
// sin Scaffold ni encabezado propios. Muestra la identidad REAL del registro
// cuando existe (nombre, correo, comunidad); sin identidad usa placeholders
// neutros. Las estadísticas inician en cero para cuentas nuevas: no hay
// cifras ficticias ni endpoint de perfil en el backend (documentado como deuda).
@Composable
fun PerfilScreen(
    modifier: Modifier = Modifier,
    onCerrarSesion: () -> Unit = {}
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

    // Al salir se limpia TODO lo local: sesión+identidad (en el repositorio) y
    // los pedidos en memoria de esta cuenta (nada del usuario anterior queda).
    fun salirDeLaSesion() {
        PedidosLocalState.limpiar()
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
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 4.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "⚡", fontSize = 10.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = ValoresPerfil.NIVEL,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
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

                    // Datos personales reales del registro (o placeholders neutros)
                    Column(modifier = Modifier.offset(y = (-20.dp))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = UsuarioUi.nombre(identidad),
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
                            text = UsuarioUi.correo(identidad),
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
            // Tarjeta Reputación
            Card(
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
                        text = ValoresPerfil.REPUTACION,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = ValoresPerfil.VALORACIONES,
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
                            text = ValoresPerfil.ENTREGAS,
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
                        text = ValoresPerfil.ENTREGAS_VACIO,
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
                        text = ValoresPerfil.FAVORES,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = ValoresPerfil.FAVORES_SUBTITULO,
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
                            text = ValoresPerfil.RESCATES,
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
                        text = ValoresPerfil.RESCATES_OBTENIDOS,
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
                                text = ValoresPerfil.PROXIMAMENTE,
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
                        text = "Gana dinero entre clases libres y huecos",
                        fontSize = 11.sp,
                        color = Color(0xFFE0E7FF)
                    )
                }
            }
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
                subtitle = ValoresPerfil.TELEFONO_NO_DISPONIBLE,
                badge = ValoresPerfil.PROXIMAMENTE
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

        Spacer(modifier = Modifier.height(24.dp))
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
