package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.MotivosCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame227 — Cancelación completada (FT-11 R7).
 * La penalización mostrada es la REAL según la regla del frame 111:
 * justificada («Producto no disponible») → 0; resto → −10 puntos.
 */
@Composable
fun RescuerCancelarListoScreen(
    pedido: PedidoSolicitante,
    motivoRegistro: String,
    onVolverAPedidos: () -> Unit,
    onVerDetalle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val justificada = MotivosCancelacionRepartidor.esJustificada(motivoRegistro)
    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EnverBackground)
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (justificada) Color(0xFF16A34A) else Color(0xFFB45309),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "CANCELACIÓN COMPLETADA",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "Pedido cancelado", fontSize = 14.sp, color = TextGray)

        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Resumen de la operación",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "#${pedido.id.takeLast(6)} · ${pedido.titulo.ifBlank { pedido.categoria }}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(4.dp))
                val nombre = pedido.nombreSolicitante?.takeIf { it.isNotBlank() } ?: "Solicitante del campus"
                Text(text = nombre, fontSize = 12.sp, color = TextGray)
                if (pedido.ubicacionEntrega.isNotBlank()) {
                    Text(text = pedido.ubicacionEntrega, fontSize = 12.sp, color = TextGray)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Motivo registrado: $motivoRegistro",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF92400E)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (justificada) Color(0xFFD1FAE5) else Color(0xFFFEF3C7),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (justificada) "Cancelación justificada" else "Cancelación registrada",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (justificada) EnverDarkGreen else Color(0xFF92400E)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (justificada) {
                        "Sin penalización: tu reputación se mantiene intacta (regla «Cancelar tras aceptar»: " +
                            "no se descuenta si la cancelación es justificada)."
                    } else {
                        "Cancelar después de aceptar descuenta entre ${com.uttt.enverdelivery.app.data.estadisticas.PuntosProgreso.PENALIZACION_MIN} y " +
                            "${com.uttt.enverdelivery.app.data.estadisticas.PuntosProgreso.PENALIZACION_MAX} puntos según la etapa alcanzada."
                    },
                    fontSize = 11.sp,
                    color = if (justificada) Color(0xFF14532D) else Color(0xFF78350F)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EnverCardBg,
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EnverDarkGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "El pedido quedó liberado para que otro compañero pueda tomarlo.",
                    fontSize = 11.sp,
                    color = TextGray
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        BotonPrincipalRescuer(texto = "Volver a pedidos", onClick = onVolverAPedidos)
        Spacer(modifier = Modifier.height(4.dp))
        EnlaceRescuer(texto = "Ver detalle de pedido cancelado", onClick = onVerDetalle)
    }
}
