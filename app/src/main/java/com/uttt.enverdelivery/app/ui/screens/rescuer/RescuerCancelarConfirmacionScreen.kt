package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame228 — Confirmación de cancelación del repartidor (FT-11 R7).
 * Botón primario destructivo «Sí, cancelar pedido» + salida segura
 * «Continuar con la entrega».
 */
@Composable
fun RescuerCancelarConfirmacionScreen(
    pedido: PedidoSolicitante,
    motivoRegistro: String,
    enVuelo: Boolean,
    mensajeError: String?,
    onAtras: () -> Unit,
    onConfirmar: () -> Unit,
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

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "PASO DE CONFIRMACIÓN",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFB45309)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "¿Cancelar este pedido?",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Esta acción liberará el encargo de tu ruta activa para buscar un nuevo " +
                "repartidor en el campus.",
            fontSize = 13.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "DETALLES DEL ENCARGO",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextGray
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${pedido.titulo.ifBlank { pedido.categoria }} · ${pedido.tarifa}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(6.dp))
                val nombre = pedido.nombreSolicitante?.takeIf { it.isNotBlank() } ?: "Solicitante del campus"
                Text(
                    text = "$nombre · ${pedido.ubicacionEntrega.ifBlank { "Campus" }}",
                    fontSize = 12.sp,
                    color = TextGray
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Motivo: $motivoRegistro",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF92400E)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFFFFBEB),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Registro en tu perfil de Repartidor: la cancelación queda guardada con " +
                    "su motivo y es visible para el solicitante.",
                fontSize = 11.sp,
                color = Color(0xFF92400E),
                modifier = Modifier.padding(12.dp)
            )
        }

        mensajeError?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = it, fontSize = 12.sp, color = Color(0xFFDC2626))
        }

        Spacer(modifier = Modifier.height(18.dp))
        BotonPrincipalRescuer(
            texto = "Sí, cancelar pedido",
            onClick = onConfirmar,
            cargando = enVuelo
        )
        Spacer(modifier = Modifier.height(4.dp))
        EnlaceRescuer(texto = "Continuar con la entrega", onClick = onAtras, habilitado = !enVuelo)
    }
}
