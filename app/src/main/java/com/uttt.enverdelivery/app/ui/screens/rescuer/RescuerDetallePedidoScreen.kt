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
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame113 — Detalle del pedido disponible para el repartidor (FT-11 R3).
 * Datos reales del modelo; los hardcodeados del frame (Valeria M., 4.8,
 * $45, ruta 180 m) NO se inventan: solo se muestran los que existen.
 */
@Composable
fun RescuerDetallePedidoScreen(
    pedido: PedidoSolicitante,
    enVuelo: Boolean,
    mensajeError: String?,
    rescuerHabilitado: Boolean? = null,
    onAtras: () -> Unit,
    onAceptar: () -> Unit,
    modifier: Modifier = Modifier,
    onVerificarElegibilidad: () -> Unit = {},
    escrituraSinConfirmar: Boolean = false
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
            Text(
                text = "MISIÓN DE RESCATE",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDark
            )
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
        Text(
            text = "Detalle del pedido",
            fontSize = 13.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = pedido.categoria.ifBlank { "Solicitud" },
                    fontSize = 12.sp,
                    color = TextGray,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pedido.titulo.ifBlank { "Pedido del campus" },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextDark
                )
                if (pedido.detalles.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = pedido.detalles, fontSize = 13.sp, color = TextGray)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("TU GANANCIA TOTAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextGray)
                Text(
                    text = pedido.tarifa,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EnverDarkGreen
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
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Entrega", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (pedido.tiempoEntrega.isNotBlank()) {
                    Text(text = pedido.tiempoEntrega, fontSize = 13.sp, color = TextDark)
                }
                if (pedido.ubicacionEntrega.isNotBlank()) {
                    Text(
                        text = pedido.ubicacionEntrega,
                        fontSize = 13.sp,
                        color = EnverDarkGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (pedido.tiempoEntrega.isBlank() && pedido.ubicacionEntrega.isBlank()) {
                    Text(text = "Sin horario ni ubicación registrados.", fontSize = 13.sp, color = TextGray)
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
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Solicitante", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pedido.nombreSolicitante?.takeIf { it.isNotBlank() }
                        ?: "Solicitante del campus (sin nombre registrado)",
                    fontSize = 13.sp,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Al tomar el pedido te comprometes a llegar a tiempo. " +
                        "El teléfono del solicitante se mostrará cuando exista el contrato aprobado.",
                    fontSize = 12.sp,
                    color = TextGray
                )
            }
        }

        val mensaje = mensajeError ?: com.uttt.enverdelivery.app.data.rescuer.ElegibilidadAceptar
            .mensajeElegibilidad(rescuerHabilitado, pedido.esDemo)
        if (mensaje != null) {
            Text(
                text = mensaje,
                fontSize = 12.sp,
                color = Color(0xFFDC2626),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
        BotonPrincipalRescuer(
            texto = "Tomar este rescate",
            onClick = onAceptar,
            habilitado = !escrituraSinConfirmar && !pedido.esDemo &&
                pedido.etapa == com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO &&
                com.uttt.enverdelivery.app.data.rescuer.ElegibilidadAceptar.botonHabilitado(rescuerHabilitado, false),
            cargando = enVuelo
        )
        if (!pedido.esDemo && rescuerHabilitado == false) {
            EnlaceRescuer("Verificar elegibilidad", onVerificarElegibilidad, habilitado = !enVuelo)
        }
        Spacer(modifier = Modifier.height(4.dp))
        // Nota honesta: la aceptación real es atómica en el servidor (§23).
        // Solo se muestra aclaración DEMO si el pedido viene del repo local
        // (tests aislados); en producción con sesión el pedido es esDemo=false.
        if (pedido.esDemo) {
            Text(
                text = "En modo DEMO la aceptación es local en este dispositivo.",
                fontSize = 11.sp,
                color = TextGray,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        } else {
            Text(
                text = "La aceptación se confirma en el servidor. Si otro repartidor llegó primero, verás el estado real.",
                fontSize = 11.sp,
                color = TextGray,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
