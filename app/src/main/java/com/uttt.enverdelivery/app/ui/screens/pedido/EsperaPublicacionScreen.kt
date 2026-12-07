package com.uttt.enverdelivery.app.ui.screens.pedido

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import kotlinx.coroutines.delay

/**
 * Frame 80 — SearchInProgressScreen: espera de aceptación tras publicar.
 * Píldora "Búsqueda en Curso", radar, detalle del pedido, recompensa y cancelación.
 * «Aumentar recompensa» usa POST /orders/{id}/increase-reward (contrato vivo).
 * La navegación al frame 58 la controla el host (DEMO ~5 s / REAL polling).
 * [errorEstado] expone fallos de consulta sin inventar aceptación.
 * [errorRecompensa] expone fallos de increase-reward con copy funcional.
 */
@Composable
fun EsperaPublicacionScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onCancelar: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    errorEstado: String? = null,
    errorRecompensa: String? = null,
    onAumentarRecompensa: ((String) -> Unit)? = null
) {
    val scrollState = rememberScrollState()

    var mostrarCancelar by remember { mutableStateOf(false) }
    var motivoCancelacion by remember { mutableStateOf("") }
    var detalleCancelacion by remember { mutableStateOf("") }
    val moderacionCancel = com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(motivoCancelacion)
        ?: com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(detalleCancelacion)
    var mostrarAumentar by remember { mutableStateOf(false) }
    var incrementoTexto by remember { mutableStateOf("") }

    // Temporizador de búsqueda (solo UI; no navega).
    var segundos by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            segundos += 1
        }
    }
    val reloj = String.format(java.util.Locale.US, "%02d:%02d min", segundos / 60, segundos % 60)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- PÍLDORA: BÚSQUEDA EN CURSO (+ píldora DEMO solo en tests) ---
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, PedidoOutline),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(PedidoGreen2, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Búsqueda en Curso",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PedidoInk
                    )
                }
            }
            if (esDemo) DemoPill()
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- TARJETA DE RADAR / BÚSQUEDA DE COMPAÑERO ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(196.dp)
                            .background(PedidoGreen2.copy(alpha = 0.08f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .background(PedidoGreen2.copy(alpha = 0.14f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(PedidoGreen2.copy(alpha = 0.22f), CircleShape)
                    )
                    Surface(
                        color = Color(0xFF065F46),
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.GpsFixed,
                                contentDescription = "Zona de búsqueda",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Etiqueta origen (recogida)
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, PedidoOutline),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Apartment,
                                contentDescription = null,
                                tint = PedidoPurple,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pedido.ubicacionRecogida.ifBlank { "Origen" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PedidoInk2,
                                maxLines = 1
                            )
                        }
                    }

                    // Etiqueta destino (entrega)
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, PedidoOutline),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = PedidoAmberText,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pedido.ubicacionEntrega.ifBlank { "Entrega" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PedidoInk2,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = EnverInputBgLocal,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PedidoOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = EnverDarkGreenLocal,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Campus Central Tula-Tepeji",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoInk2
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Buscando compañero cercano...",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PedidoInk,
                    textAlign = TextAlign.Center
                )

                if (errorEstado != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorEstado,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = PedidoRed,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = EnverDarkGreenLocal,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Tiempo de búsqueda: $reloj",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = EnverDarkGreenLocal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- TARJETA DE DETALLE DEL PEDIDO ACTIVO ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = PedidoAmberBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "⚡", fontSize = 11.sp, color = PedidoAmberText)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Urgente en curso",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PedidoAmberText
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Recompensa",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = EnverTextMutedLocal
                        )
                        Text(
                            text = "$${pedido.tarifa} MXN",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EnverDarkGreenLocal
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Pedido #${pedido.id}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PedidoInk
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = EnverInputBgLocal,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = EnverBadgeBgLocal,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconoCategoria(pedido.categoria),
                                    contentDescription = null,
                                    tint = EnverDarkGreenLocal,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pedido.titulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PedidoInk,
                                maxLines = 2
                            )
                            if (pedido.detalles.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = pedido.detalles,
                                    fontSize = 11.sp,
                                    color = EnverTextMutedLocal,
                                    lineHeight = 14.sp,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = EnverBadgeBgLocal,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = EnverDarkGreenLocal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "PUNTO DE ENTREGA",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = EnverTextMutedLocal,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = pedido.ubicacionEntrega.ifBlank { "Sin punto de entrega definido" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoInk
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (errorRecompensa != null) {
            Text(
                text = errorRecompensa,
                fontSize = 12.sp,
                color = PedidoRed,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
        }

        // --- BOTÓN: AUMENTAR RECOMPENSA (POST increase-reward) ---
        if (onAumentarRecompensa != null) {
            Button(
                onClick = {
                    incrementoTexto = ""
                    mostrarAumentar = true
                },
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PedidoGreen2,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Aumentar recompensa",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // --- BOTÓN SECUNDARIO: CANCELAR BÚSQUEDA ---
        Button(
            onClick = { mostrarCancelar = true },
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PedidoCancelBg,
                contentColor = PedidoRed
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    tint = PedidoRed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Cancelar búsqueda de pedido",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PedidoRed
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // --- DIÁLOGO: AUMENTAR RECOMPENSA (delta > 0; límite 99999.99 en backend) ---
    if (mostrarAumentar) {
        AlertDialog(
            onDismissRequest = { mostrarAumentar = false },
            title = { Text("Aumentar recompensa") },
            text = {
                Column {
                    Text(
                        text = "Recompensa actual: $${pedido.tarifa} MXN",
                        fontSize = 13.sp,
                        color = EnverTextMutedLocal
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = incrementoTexto,
                        onValueChange = { incrementoTexto = it },
                        label = { Text("Incremento (MXN)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val inc = incrementoTexto.trim()
                        if (inc.isNotEmpty()) {
                            mostrarAumentar = false
                            onAumentarRecompensa?.invoke(inc)
                        }
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarAumentar = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // --- DIÁLOGO: CANCELAR BÚSQUEDA ---
    if (mostrarCancelar) {
        AlertDialog(
            onDismissRequest = { mostrarCancelar = false },
            title = { Text("Cancelar pedido") },
            text = {
                Column {
                    Text("¿Estás seguro de cancelar este pedido?")
                    OutlinedTextField(
                        value = motivoCancelacion,
                        onValueChange = { motivoCancelacion = it },
                        label = { Text("Motivo") }
                    )
                    OutlinedTextField(
                        value = detalleCancelacion,
                        onValueChange = { detalleCancelacion = it },
                        label = { Text("Detalle") }
                    )
                    moderacionCancel?.let { Text(it, color = Color(0xFFDC2626), fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(enabled = moderacionCancel == null, onClick = {
                    onCancelar(motivoCancelacion, detalleCancelacion)
                    mostrarCancelar = false
                }) { Text("Confirmar cancelación") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarCancelar = false }) { Text("Volver") }
            }
        )
    }
}

// Colores locales del tema ENVER usados en esta pantalla.
private val EnverInputBgLocal = Color(0xFFF1F5F9)
private val EnverDarkGreenLocal = Color(0xFF065F46)
private val EnverTextMutedLocal = Color(0xFF64748B)
private val EnverBadgeBgLocal = Color(0xFFD1FAE5)
