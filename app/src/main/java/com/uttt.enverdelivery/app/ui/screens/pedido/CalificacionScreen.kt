package com.uttt.enverdelivery.app.ui.screens.pedido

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.EtiquetasCalificacion
import com.uttt.enverdelivery.app.data.pedido.LogicaCalificacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/**
 * Frame 55 — RateExperienceScreen: calificación del rescate.
 * Por defecto 5 estrellas (como el frame); sin "Nivel"/"Repartidor Nvl 3" ni
 * folio fijo (usa el id real). Méritos sin preselección inventada.
 */
@Composable
fun CalificacionScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onEnviar: (Int, Set<String>, String) -> Unit,
    onReportar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"

    var estrellas by remember { mutableIntStateOf(5) }
    var etiquetas by remember { mutableStateOf(setOf<String>()) }
    var comentario by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var enviando by remember { mutableStateOf(false) }

    val ratingLabel = when (estrellas) {
        0 -> "Sin calificación (0/5)"
        1 -> "Muy deficiente (1/5)"
        2 -> "Por mejorar (2/5)"
        3 -> "Aceptable (3/5)"
        4 -> "¡Muy buen rescate! (4/5)"
        else -> "¡Excelente rescate! (5/5)"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // --- HERO: ENTREGA COMPLETADA ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                EnverGreen.copy(alpha = 0.12f),
                                Color.White
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = EnverBadgeBg,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = PedidoGreen2,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Entrega completada 🎉",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PedidoGreen2
                                )
                            }
                        }
                        if (esDemo) {
                            Spacer(modifier = Modifier.width(8.dp))
                            DemoPill()
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "¿Recibiste todo en orden?",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk,
                        lineHeight = 27.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Confirma la entrega para liberar la gratificación y " +
                            "agradecer a tu compañero.",
                        fontSize = 12.sp,
                        color = EnverTextMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- DETALLE DEL RESCATE ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DETALLE DEL RESCATE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = EnverTextMuted,
                        letterSpacing = 0.6.sp
                    )

                    Surface(
                        color = PedidoPurpleSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Folio #${pedido.id}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoPurpleText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pedido.titulo,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PedidoInk,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(EnverGreen, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Entregado por $nombre",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PedidoInk2
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = PedidoAmberText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pedido.ubicacionEntrega.ifBlank { "Sin punto de entrega" },
                                fontSize = 11.sp,
                                color = EnverTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EnverInputBgLocal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconoCategoria(pedido.categoria),
                            contentDescription = null,
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- CALIFICA TU EXPERIENCIA (0 a 5 estrellas) ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CALIFICA TU EXPERIENCIA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = EnverTextMuted,
                        letterSpacing = 0.6.sp
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = EnverInputBgLocal,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (estrellas == 0) "Restaurar 5★" else "0/5",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EnverTextMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { estrellas = if (estrellas == 0) 5 else 0 }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (starIndex in 1..5) {
                        val isFilled = starIndex <= estrellas
                        Icon(
                            imageVector = if (isFilled) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Calificar con $starIndex estrellas",
                            tint = if (isFilled) PedidoStar else Color(0xFFCBD5E1),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    estrellas = if (estrellas == starIndex) 0 else starIndex
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = if (estrellas == 0) EnverInputBgLocal else PedidoAmberBg,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = ratingLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (estrellas == 0) EnverTextMuted else PedidoAmberText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- MÉRITOS ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "Méritos para $nombre",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PedidoInk
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EtiquetasCalificacion.OPCIONES.forEach { merito ->
                        val isSelected = merito in etiquetas
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                EnverBadgeBg.copy(alpha = 0.75f)
                            } else {
                                EnverBackground
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) EnverGreen else PedidoOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    etiquetas = if (isSelected) {
                                        etiquetas - merito
                                    } else {
                                        etiquetas + merito
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSelected) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        Icons.Outlined.AddCircleOutline
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) PedidoGreen2 else EnverTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = merito,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.SemiBold
                                    },
                                    color = if (isSelected) PedidoGreen2 else PedidoInk2,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- NOTA EN SU PERFIL (OPCIONAL) ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nota en su perfil",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk
                    )
                    Text(
                        text = "Opcional",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = EnverTextMuted
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = comentario,
                    onValueChange = { comentario = it },
                    placeholder = {
                        Text(
                            text = "Escribe una nota para el muro de $nombre (ej. " +
                                "'¡Me salvaste el parcial de cálculo, eres un crack!')",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 16.sp
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EnverBackground,
                        unfocusedContainerColor = EnverBackground,
                        focusedBorderColor = EnverGreen,
                        unfocusedBorderColor = PedidoOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                )
            }
        }

        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = PedidoRed, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- CONFIRMAR Y ENVIAR (anti doble toque) ---
        Button(
            onClick = {
                val errores = LogicaCalificacion.validar(estrellas, etiquetas, comentario)
                if (errores.isNotEmpty()) {
                    error = errores.first()
                } else if (!enviando) {
                    enviando = true
                    onEnviar(estrellas, etiquetas, comentario)
                }
            },
            enabled = !enviando,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Confirmar y Enviar Calificación",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // --- ENLACE: REPORTE DE PROBLEMA ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onReportar() }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "¿Tuviste algún problema con esta entrega? ",
                fontSize = 11.sp,
                color = EnverTextMuted
            )
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = PedidoRed,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Reportar aquí",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PedidoRed
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}

private val EnverInputBgLocal = Color(0xFFF1F5F9)
