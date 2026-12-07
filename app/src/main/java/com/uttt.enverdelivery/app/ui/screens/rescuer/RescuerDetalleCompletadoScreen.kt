package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Verified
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
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.screens.pedido.PedidoTimeline
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame221 — Detalle del pedido completado (FT-11 R5).
 * Datos reales del modelo; sin stats inventadas (4.9, "5.0 Impecable", 15 min).
 */
@Composable
fun RescuerDetalleCompletadoScreen(
    pedido: PedidoSolicitante,
    onVolverAPedidos: () -> Unit,
    onVerReputacion: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        Row(
            modifier = Modifier.clickable { onVolverAPedidos() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Atrás",
                tint = TextDark,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Volver a pedidos",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextDark
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "MISIÓN CUMPLIDA",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Encargo #${pedido.id.takeLast(6)} · Completado",
            fontSize = 13.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(14.dp))
        // Mismo detalle real que ve el solicitante (producto, descripción, ganancia, lugar), sin
        // acciones de solicitante: aquí no se confirma recepción ni se califica.
        val lugar = com.uttt.enverdelivery.app.ui.screens.pedido.rememberLugarEntrega(pedido)
        com.uttt.enverdelivery.app.ui.screens.pedido.DetallePedidoSolicitanteCard(pedido, lugar)
        Spacer(modifier = Modifier.height(8.dp))
        val nombre = pedido.nombreSolicitante?.takeIf { it.isNotBlank() } ?: "Solicitante del campus"
        Text(text = "Entregado a: $nombre", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextDark)

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Timeline de la entrega",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                PedidoTimeline(pedido = pedido)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFD1FAE5),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Entrega finalizada con éxito. Cuenta para tu nivel y tu reputación.",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = EnverDarkGreen,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        BotonPrincipalRescuer(texto = "Volver a mis pedidos", onClick = onVolverAPedidos)
        Spacer(modifier = Modifier.height(4.dp))
        EnlaceRescuer(texto = "Ver mi calidad y reputación", onClick = onVerReputacion)
    }
}
