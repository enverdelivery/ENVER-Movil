package com.uttt.enverdelivery.app.ui.screens.pedido

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.LogicaCancelacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ProgresoEtapas
import com.uttt.enverdelivery.app.data.pedido.RolCancelacion
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/**
 * Frame 58 — LiveTrackingScreen: seguimiento en vivo del rescate.
 * Sin header/bottom bar propios (los aporta MainScaffold). Sin datos personales
 * inventados: sin rating, carrera ni semestre; tiempos vacíos en el timeline.
 */
@Composable
fun SeguimientoScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onAtras: () -> Unit,
    onVerPago: () -> Unit,
    onReportar: () -> Unit,
    onCancelar: () -> Unit,
    onAvanzarDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"
    val lugar = rememberLugarEntrega(pedido)
    val lugarTexto = lugar.principal ?: "tu punto de entrega"
    val etapa = pedido.etapa
    val esTerminal = etapa == EtapaPedido.CANCELADO || etapa == EtapaPedido.COMPLETADO
    val puedeCancelar = LogicaCancelacion.puedeCancelar(etapa)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // --- FILA SUPERIOR: ATRÁS + DEMO ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AtrasPedidoButton(onClick = onAtras)
            if (esDemo) DemoPill()
        }

        Spacer(modifier = Modifier.height(6.dp))

        // --- TÍTULO + PÍLDORA DE ESTADO ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Seguimiento en Vivo",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "⚡", fontSize = 18.sp, color = PedidoAmberText)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Rescate académico en curso · $lugarTexto",
                    fontSize = 12.sp,
                    color = EnverTextMuted
                )
            }

            Surface(
                color = EnverBadgeBg,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(PedidoGreen2, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = etiquetaEstado(etapa),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoGreen2,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // FT-11 R10: el solicitante ve quién canceló y el motivo registrado.
        if (etapa == EtapaPedido.CANCELADO) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PedidoCancelBg,
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = when (pedido.canceladoPor) {
                            RolCancelacion.REPARTIDOR -> "Cancelado por el repartidor"
                            RolCancelacion.SOLICITANTE -> "Cancelado por ti"
                            null -> "Pedido cancelado"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PedidoRed
                    )
                    if (!pedido.motivoCancelacion.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Motivo: ${pedido.motivoCancelacion}",
                            fontSize = 12.sp,
                            color = PedidoInk
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // --- TARJETA: COMPAÑERO ASIGNADO ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Surface(
                    color = EnverBadgeBg,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = PedidoGreen2,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "¡COMPAÑERO ASIGNADO!",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PedidoGreen2,
                            letterSpacing = 0.4.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "$nombre aceptó tu pedido",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PedidoInk
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Recogerá tu artículo en " +
                        "${pedido.ubicacionRecogida.ifBlank { "el punto de origen" }} " +
                        "y te lo llevará a $lugarTexto.",
                    fontSize = 12.sp,
                    color = EnverTextMuted,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = PedidoBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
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
                                color = PedidoPurple,
                                shape = CircleShape,
                                border = BorderStroke(2.dp, Color.White),
                                modifier = Modifier
                                    .size(18.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.TwoWheeler,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = nombre,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PedidoInk
                            )
                            Text(
                                text = "Compañero de campus",
                                fontSize = 11.sp,
                                color = EnverTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { llamarConMarcador(context, pedido.telefonoRepartidor) },
                        enabled = !pedido.telefonoRepartidor.isNullOrBlank(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 10.dp
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Call,
                                contentDescription = "Llamar",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Llamar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- DETALLE REAL DEL PEDIDO + MAPA REAL (pasos 2–4) ---
        DetallePedidoSolicitanteCard(pedido, lugar)

        Spacer(modifier = Modifier.height(14.dp))

        MapaSeguimientoCard(
            destinoLat = pedido.latitud,
            destinoLng = pedido.longitud,
            etiquetaDestino = lugar.principal,
            repartidor = null,
            mensajeSinRepartidor = "La ubicación en vivo del repartidor aún no está disponible: el servidor no la comparte. Ves el punto de entrega."
        )

        Spacer(modifier = Modifier.height(14.dp))

        // --- ESTADO DEL RESCATE (timeline 5 pasos) ---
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
                    Text(
                        text = textoPaso(etapa),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PedidoPurple
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                PedidoTimeline(pedido = pedido)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- TARJETA DE PAGO (R10: sin promesa de pago directo) ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = EnverBadgeBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                tint = PedidoGreen2,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Pagas desde tu app bancaria al recibir. " +
                            "Verifica el importe con tu compañero antes de transferir.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PedidoInk,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onVerPago,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EnverDarkGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ver datos de transferencia CLABE / Efectivo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- AVANCE DEMO (control del flujo sin backend) ---
        if (esDemo && !esTerminal) {
            Surface(
                color = PedidoPurpleSoft,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DemoPill()
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Avance simulado del pedido",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoPurpleText
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pasa la etapa del repartidor para ver el flujo completo.",
                        fontSize = 11.sp,
                        color = EnverTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onAvanzarDemo,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PedidoPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        Text(
                            text = "Marcar siguiente etapa",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        // --- ACCIONES SECUNDARIAS ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onReportar) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = EnverTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Reportar un problema",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EnverTextMuted
                    )
                }
            }

            if (puedeCancelar) {
                TextButton(onClick = onCancelar) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = PedidoRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Cancelar pedido",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoRed
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}
