package com.uttt.enverdelivery.app.ui.screens.pedido

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uttt.enverdelivery.app.data.pedido.LogicaCancelacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante

@Composable
fun CancelacionScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onCancelar: (String, String) -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarDialogo by remember { mutableStateOf(true) }
    var motivo by remember { mutableStateOf("") }
    var detalle by remember { mutableStateOf("") }
    val moderacionCancel = com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(motivo)
        ?: com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(detalle)

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = { onVolver() },
            title = { Text("Cancelar pedido") },
            text = {
                Column {
                    Text("Motivo de cancelación (obligatorio):")
                    OutlinedTextField(value = motivo, onValueChange = { motivo = it }, label = { Text("Motivo") })
                    OutlinedTextField(value = detalle, onValueChange = { detalle = it }, label = { Text("Detalle") })
                    moderacionCancel?.let { Text(it, color = androidx.compose.ui.graphics.Color(0xFFDC2626)) }
                    if (LogicaCancelacion.requiereConfirmacion(pedido.etapa)) {
                        Text("Cancelar después de la aceptación puede tener consecuencias.")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = moderacionCancel == null, onClick = {
                    onCancelar(motivo, detalle)
                    mostrarDialogo = false
                }) { Text("Confirmar cancelación") }
            },
            dismissButton = {
                TextButton(onClick = { onVolver() }) { Text("Volver") }
            }
        )
    }
}