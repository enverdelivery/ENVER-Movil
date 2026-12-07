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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.MotivosCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame226 — Cancelación: selección de motivo (FT-11 R7).
 * Motivos literales del frame; comentario obligatorio solo en «Otro motivo»
 * y con límite de 140 caracteres.
 */
@Composable
fun RescuerCancelarMotivosScreen(
    pedido: PedidoSolicitante,
    onAtras: () -> Unit,
    onContinuar: (registro: String, comentario: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var seleccionado by remember { mutableIntStateOf(-1) }
    var comentario by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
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
        Text(
            text = "¿Por qué no puedes completarlo?",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Selecciona el motivo principal para liberar el pedido y que otro compañero " +
                "repartidor pueda tomarlo al instante.",
            fontSize = 12.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = pedido.titulo.ifBlank { pedido.categoria },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${pedido.tarifa} ganancia · ${pedido.ubicacionEntrega.ifBlank { "Campus" }}",
                    fontSize = 12.sp,
                    color = TextGray
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        MotivosCancelacionRepartidor.OPCIONES.forEachIndexed { index, motivo ->
            val activo = seleccionado == index
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable {
                        seleccionado = index
                        error = null
                    },
                shape = RoundedCornerShape(14.dp),
                color = if (activo) Color(0xFFE6F4EA) else EnverCardBg
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (activo) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (activo) EnverDarkGreen else TextGray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = motivo.titulo,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(text = motivo.descripcion, fontSize = 11.sp, color = TextGray)
                    }
                }
            }
        }

        val esOtro = seleccionado == MotivosCancelacionRepartidor.OPCIONES.lastIndex
        if (seleccionado >= 0) {
            Spacer(modifier = Modifier.height(8.dp))
            TextField(
                value = comentario,
                onValueChange = {
                    comentario = it.take(MotivosCancelacionRepartidor.MAX_COMENTARIO)
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        if (esOtro) "Comentario o detalle adicional (Obligatorio)"
                        else "Comentario o detalle adicional"
                    )
                },
                placeholder = { Text("Ej. La papelería central no contaba con cartulinas blancas…") },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = EnverCardBg,
                    unfocusedContainerColor = EnverCardBg
                )
            )
            Text(
                text = "${comentario.length}/${MotivosCancelacionRepartidor.MAX_COMENTARIO}",
                fontSize = 10.sp,
                color = TextGray,
                modifier = Modifier.align(Alignment.End)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFEFF6FF),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Comunidad ENVER: las cancelaciones justificadas a tiempo permiten reasignar " +
                    "el pedido rápidamente y no afectan negativamente tu reputación universitaria.",
                fontSize = 11.sp,
                color = Color(0xFF1E40AF),
                modifier = Modifier.padding(12.dp)
            )
        }

        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = it, fontSize = 12.sp, color = Color(0xFFDC2626))
        }

        Spacer(modifier = Modifier.height(16.dp))
        BotonPrincipalRescuer(
            texto = "Continuar",
            onClick = {
                if (seleccionado < 0) {
                    error = "Selecciona el motivo principal."
                } else {
                    val motivo = MotivosCancelacionRepartidor.OPCIONES[seleccionado]
                    val errores = MotivosCancelacionRepartidor.validar(motivo.registro, comentario.trim())
                    if (errores.isNotEmpty()) error = errores.first()
                    else onContinuar(motivo.registro, comentario.trim())
                }
            }
        )
        Spacer(modifier = Modifier.height(4.dp))
        EnlaceRescuer(texto = "Volver a la entrega activa", onClick = onAtras)
    }
}
