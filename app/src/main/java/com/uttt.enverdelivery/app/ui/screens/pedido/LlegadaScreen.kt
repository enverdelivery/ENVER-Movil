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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.LogicaRecepcion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/**
 * Frame 84 — DeliveryAtDoorScreen: el repartidor llegó al punto de entrega.
 * Sin botón Atrás (vuelve con el sistema), sin datos personales inventados
 * (sin "Nivel 4", rating, carrera ni semestre). "Ya recibí mi pedido" solo se
 * habilita con LogicaRecepcion (etapa == ENTREGA_PENDIENTE).
 */
@Composable
fun LlegadaScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onRecibir: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"
    val puedeRecibir = LogicaRecepcion.puedeConfirmar(pedido.etapa)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // --- FILA SUB-ESTADO + DEMO ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = PedidoGreen2,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Seguimiento de Rescate",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PedidoInk2
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = EnverGreen,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(Color.White, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "¡EN LA PUERTA!",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
                if (esDemo) {
                    Spacer(modifier = Modifier.width(6.dp))
                    DemoPill()
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- HERO: EL REPARTIDOR ESTÁ EN LA PUERTA ---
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
                    Surface(
                        color = PedidoAmberBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MeetingRoom,
                                contentDescription = null,
                                tint = PedidoAmberText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Repartidor en tu punto de entrega",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PedidoAmberText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val destino = pedido.ubicacionEntrega.ifBlank { "tu punto de entrega" }
                    Text(
                        text = buildAnnotatedString {
                            append("$nombre está en la puerta\ndel ")
                            withStyle(style = SpanStyle(color = PedidoGreen2)) {
                                append(destino)
                            }
                        },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk,
                        lineHeight = 28.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Por favor asómate discretamente a la puerta o ventana para " +
                            "recibir tu entrega sin interrumpir la clase.",
                        fontSize = 12.sp,
                        color = EnverTextMuted,
                        lineHeight = 17.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = PedidoBorder, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(48.dp)) {
                            Surface(
                                color = EnverInputBg,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = inicialesRepartidor(nombre),
                                        fontSize = 15.sp,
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
                                    .align(Alignment.TopEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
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
                                    text = "Entregado en $destino",
                                    fontSize = 11.sp,
                                    color = EnverTextMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { llamarConMarcador(context, pedido.telefonoRepartidor) },
                        enabled = !pedido.telefonoRepartidor.isNullOrBlank(),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Llamar al compañero",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- ESTADO DEL RESCATE (PASO 5 DE 5) ---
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
                        text = "Estado del Rescate",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk
                    )
                    Surface(
                        color = EnverBadgeBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = textoPaso(pedido.etapa),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PedidoGreen2,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                PedidoTimeline(pedido = pedido)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- BOTÓN PRINCIPAL: YA RECIBÍ MI PEDIDO (R12) ---
        Button(
            onClick = onRecibir,
            enabled = puedeRecibir,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EnverGreen,
                disabledContainerColor = PedidoCancelBg,
                disabledContentColor = EnverTextMuted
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
                    text = "Ya recibí mi pedido",
                    fontSize = 16.sp,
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

        if (!puedeRecibir) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = LogicaRecepcion.motivoNoDisponible(pedido.etapa).orEmpty(),
                fontSize = 11.sp,
                color = EnverTextMuted,
                lineHeight = 15.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
