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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/**
 * Frame 85 — OrderReceptionScreen: el solicitante revisa y confirma la recepción.
 * Sin botón Atrás (solo system back), sin "Nivel 4" ni stats inventados; el
 * identificador usa el id real del pedido (sin "ENV-8930" fijo).
 */
@Composable
fun RecepcionScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onConfirmar: () -> Unit,
    onReportar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var todoOk by remember { mutableStateOf(true) }
    var confirmando by remember { mutableStateOf(false) }
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // --- FILA SUB-ESTADO + RESCATE #ID + DEMO ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = PedidoGreen2,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Recepción de Pedido",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PedidoInk
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = PedidoPurpleSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE0E7FF))
                ) {
                    Text(
                        text = "Rescate #${pedido.id}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = PedidoPurpleText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (esDemo) {
                    Spacer(modifier = Modifier.width(6.dp))
                    DemoPill()
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- HERO: PREGUNTA DE RECEPCIÓN ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                EnverGreen.copy(alpha = 0.11f),
                                Color.White
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.size(46.dp)) {
                            Surface(
                                color = EnverInputBg,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = inicialesRepartidor(nombre),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PedidoGreen2
                                    )
                                }
                            }
                            Surface(
                                color = EnverGreen,
                                shape = CircleShape,
                                border = BorderStroke(2.dp, Color.White),
                                modifier = Modifier
                                    .size(16.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.FlashOn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = nombre,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PedidoInk
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = PedidoPurpleSoft,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Compañero de campus",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PedidoPurpleText,
                                        modifier = Modifier.padding(
                                            horizontal = 7.dp,
                                            vertical = 2.dp
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = PedidoGreen2,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Entregado en " +
                                        pedido.ubicacionEntrega.ifBlank { "tu punto de entrega" },
                                    fontSize = 11.sp,
                                    color = EnverTextMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "¿Recibiste tu pedido completo?",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk,
                        lineHeight = 26.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Revisa con atención cada artículo antes de liberar el código de rescate.",
                        fontSize = 12.sp,
                        color = EnverTextMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "TU CONFIRMACIÓN",
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = EnverTextMuted,
            letterSpacing = 0.7.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        // --- OPCIÓN 1: TODO OK ---
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (todoOk) PedidoSelectedBg else Color.White,
            border = BorderStroke(
                width = if (todoOk) 1.5.dp else 1.dp,
                color = if (todoOk) EnverGreen else PedidoOutline
            ),
            shadowElevation = if (todoOk) 2.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { todoOk = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = EnverGreen,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sí, tengo todo en mis manos y en orden",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Listo para liberar fondos y calificar el rescate",
                        fontSize = 11.sp,
                        color = EnverTextMuted,
                        lineHeight = 15.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (todoOk) {
                    Surface(
                        color = EnverGreen,
                        shape = CircleShape,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Seleccionado",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.size(22.dp)
                    ) {}
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- OPCIÓN 2: FALTANTE / PROBLEMA ---
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (!todoOk) {
                PedidoAmberBg.copy(alpha = 0.45f)
            } else {
                Color.White
            },
            border = BorderStroke(
                width = if (!todoOk) 1.5.dp else 1.dp,
                color = if (!todoOk) PedidoAmberText else PedidoOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { todoOk = false }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = PedidoAmberBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = PedidoAmberText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hubo un faltante o problema con el artículo",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PedidoInk,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Reporta incidencias o artículos incompletos",
                        fontSize = 11.sp,
                        color = EnverTextMuted,
                        lineHeight = 15.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (!todoOk) {
                    Surface(
                        color = PedidoAmberText,
                        shape = CircleShape,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Seleccionado",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.size(22.dp)
                    ) {}
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- CONFIRMAR (anti doble toque) ---
        Button(
            onClick = {
                if (!confirmando) {
                    confirmando = true
                    if (todoOk) onConfirmar() else onReportar()
                }
            },
            enabled = !confirmando,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EnverGreen,
                disabledContainerColor = EnverGreen.copy(alpha = 0.6f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (todoOk) {
                        "Confirmar y pasar a calificar"
                    } else {
                        "Continuar con reporte"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "→",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
