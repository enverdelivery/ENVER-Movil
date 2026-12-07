package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame220 — Cierre «MISIÓN CUMPLIDA» (FT-11 R5).
 * Se muestra cuando el pedido está COMPLETADO (confirmación del solicitante).
 * Resumen real: sin datos inventados del frame (Alex, $40, #203).
 */
@Composable
fun RescuerCierreScreen(
    pedido: PedidoSolicitante,
    onVolverAPedidos: () -> Unit,
    onVerDetalle: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            tint = EnverGreen,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "MISIÓN CUMPLIDA",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(6.dp))
        PillRescuer(
            texto = "COMPLETADO",
            colorFondo = Color(0xFFD1FAE5),
            colorTexto = EnverDarkGreen
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "¡Entrega completada!",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(6.dp))
        val nombre = pedido.nombreSolicitante?.takeIf { it.isNotBlank() } ?: "el solicitante"
        Text(
            text = "Gracias por ayudar a $nombre. El pedido fue confirmado desde su app.",
            fontSize = 13.sp,
            color = TextGray,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(18.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Resumen de la entrega",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(10.dp))
                FilaResumen("Pedido", pedido.titulo.ifBlank { pedido.categoria })
                FilaResumen("Recompensa ganada", pedido.tarifa)
                FilaResumen("Entrega en", pedido.ubicacionEntrega.ifBlank { "Campus" })
                FilaResumen("Solicitante", nombre)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFD1FAE5),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "+1 Rescate exitoso sumado a tu reputación universitaria",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = EnverDarkGreen,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        BotonPrincipalRescuer(texto = "VOLVER A VER PEDIDOS", onClick = onVolverAPedidos)
        Spacer(modifier = Modifier.height(4.dp))
        EnlaceRescuer(texto = "Ver detalle de pedido", onClick = onVerDetalle)
        Spacer(modifier = Modifier.height(8.dp))
        if (pedido.esDemo) {
            Text(
                text = "Modo DEMO · la confirmación ocurrió en este dispositivo.",
                fontSize = 11.sp,
                color = TextGray
            )
        }
    }
}

@Composable
private fun FilaResumen(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = etiqueta, fontSize = 12.sp, color = TextGray)
        Text(
            text = valor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextDark,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
