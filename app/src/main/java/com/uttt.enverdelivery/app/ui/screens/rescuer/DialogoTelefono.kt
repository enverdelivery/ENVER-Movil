package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.launch

/**
 * Edición mínima del teléfono con el mismo patrón de diálogo que Perfil.
 * Cerrar no guarda ni envía el alta. El texto escrito se conserva ante errores.
 */
@Composable
internal fun DialogoTelefono(
    telefonoPerfil: TelefonoPerfil,
    inicial: String,
    textoCerrar: String,
    onGuardado: (String) -> Unit,
    onSesionPerdida: () -> Unit,
    onCerrar: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var telefono by remember { mutableStateOf(inicial) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        title = { Text(text = "Editar teléfono", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = telefono,
                    onValueChange = {
                        telefono = it.take(TELEFONO_LARGO_MAXIMO)
                        mensaje = null
                    },
                    enabled = !guardando,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mensaje ?: "Incluye el código de país, empezando con +.",
                    fontSize = 12.sp,
                    color = EnverTextMuted,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !guardando,
                onClick = {
                    guardando = true
                    scope.launch {
                        try {
                            val enviado = telefono.trim()
                            when (val r = telefonoPerfil.guardar(enviado)) {
                                TelefonoPerfil.Resultado.Guardado -> onGuardado(enviado)
                                TelefonoPerfil.Resultado.SesionRechazada,
                                TelefonoPerfil.Resultado.SesionNoVigente -> {
                                    mensaje = TelefonoPerfil.mensaje(r)
                                    onSesionPerdida()
                                }
                                else -> mensaje = TelefonoPerfil.mensaje(r)
                            }
                        } finally {
                            guardando = false
                        }
                    }
                }
            ) { Text(text = if (guardando) "Guardando…" else "Guardar teléfono") }
        },
        dismissButton = {
            TextButton(enabled = !guardando, onClick = onCerrar) { Text(text = textoCerrar) }
        }
    )
}

private const val TELEFONO_LARGO_MAXIMO = 20
