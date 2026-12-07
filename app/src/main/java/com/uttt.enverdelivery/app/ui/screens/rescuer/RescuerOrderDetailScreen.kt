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
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.rescuer.EstadosDeliveryOficiales
import com.uttt.enverdelivery.app.data.rescuer.PedidoRepartidor
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Detalle PROPIO del repartidor (mismo modelo que la lista).
 * Solo lectura: las transiciones viven en RescuerPedidoFlowHost (DeliveryApi).
 * Estados solo oficiales.
 */
@Composable
fun RescuerOrderDetailScreen(
    pedido: PedidoRepartidor,
    onAtras: () -> Unit,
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
            modifier = Modifier.clickable { onAtras() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Atrás",
                tint = TextDark,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "Atrás", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Detalle del pedido", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
            if (pedido.esDemo) {
                Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "DEMO",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFB45309)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(pedido.categoria, fontSize = 12.sp, color = TextGray, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(pedido.articulos, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
                Spacer(modifier = Modifier.height(12.dp))
                Text("TU GANANCIA TOTAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextGray)
                Text(pedido.ganancia, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = EnverDarkGreen)
                if (!pedido.bonoTexto.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(color = Color(0xFFFEF9C3), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(pedido.bonoTexto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                            if (!pedido.bonoDetalle.isNullOrBlank()) {
                                Text(pedido.bonoDetalle, fontSize = 11.sp, color = Color(0xFFB45309))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Horario", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (!pedido.contextoTiempo.isNullOrBlank()) {
                    Text(pedido.contextoTiempo, fontSize = 13.sp, color = TextDark)
                }
                if (!pedido.tiempoRestante.isNullOrBlank()) {
                    Text(pedido.tiempoRestante, fontSize = 13.sp, color = EnverDarkGreen, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Solicitante", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(pedido.nombreSolicitante, pedido.infoSolicitante)
                        .joinToString(" · ")
                        .ifBlank { "Sin datos del solicitante" },
                    fontSize = 13.sp,
                    color = TextGray
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Estados de entrega (oficiales)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                Spacer(modifier = Modifier.height(8.dp))
                EstadosDeliveryOficiales.ORDEN.forEachIndexed { i, estado ->
                    Text(
                        text = "${i + 1}. $estado",
                        fontSize = 12.sp,
                        color = TextGray,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = "Acciones de aceptar/iniciar/llegar/completar: pendientes de contrato aprobado. " +
                            "Este detalle no ejecuta transiciones reales.",
                        modifier = Modifier.padding(12.dp),
                        fontSize = 11.sp,
                        color = TextGray
                    )
                }
            }
        }
    }
}
