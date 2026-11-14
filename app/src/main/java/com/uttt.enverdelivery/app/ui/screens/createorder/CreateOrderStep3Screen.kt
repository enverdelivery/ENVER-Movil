package com.uttt.enverdelivery.app.ui.screens.createorder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import java.util.Calendar
import java.util.Locale

// PASO 3 DE 4: ¿Para cuándo lo necesitas?
// Mismo estilo/arquitectura que los pasos 1 y 2: encabezado global (MainScaffold),
// indicador de progreso reutilizable, regreso al Paso 2 y estado compartido.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrderStep3Content(
    uiState: CreateOrderUiState,
    onBackClick: () -> Unit,
    onContinueClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    // Hora exacta para "Hoy más tarde": obligatoria en esa modalidad, futura y
    // conservada en el estado del flujo mientras el formulario siga activo.
    var mostrarSelectorHora by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        // --- HEADER SUPERIOR: ATRÁS ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(36.dp)
                    .background(Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ArrowBack,
                    contentDescription = "Atrás",
                    tint = Color(0xFF1E293B),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Atrás",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        OrderStepProgressHeader(currentStep = 3)

        Spacer(modifier = Modifier.height(16.dp))

        // --- TÍTULO PRINCIPAL ---
        Text(
            text = "¿Para cuándo lo necesitas?",
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Selecciona el tiempo en el que necesitas que llegue tu pedido.",
            fontSize = 12.sp,
            color = EnverTextMuted,
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        // --- OPCIONES DE TIEMPO (SELECCIÓN ÚNICA) ---
        val timeOptions = listOf(
            TimeOption(
                icon = Icons.Outlined.Bolt,
                title = "Ahora",
                description = "Entrega inmediata, para lo más urgente"
            ),
            TimeOption(
                icon = Icons.Outlined.Schedule,
                title = "En 1 hora",
                description = "Con margen para que tu compañero lo consiga"
            ),
            TimeOption(
                icon = Icons.Outlined.Today,
                title = "Hoy más tarde",
                description = "Para cuando termines tu clase"
            )
        )

        timeOptions.forEach { option ->
            val isSelected = uiState.deliveryTime == option.title
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) EnverGreen else Color(0xFFE2E8F0)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { uiState.deliveryTime = option.title }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isSelected) EnverGreen else EnverBadgeBg,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else EnverDarkGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = option.description,
                            fontSize = 10.sp,
                            color = EnverTextMuted
                        )
                    }
                    Icon(
                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) EnverGreen else EnverTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (uiState.deliveryTime == null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Selecciona una opción para continuar",
                fontSize = 11.sp,
                color = EnverTextMuted
            )
        }

        // --- CONTROL DE HORA para "Hoy más tarde" (obligatoria, 24 h HH:mm) ---
        if (uiState.deliveryTime == "Hoy más tarde") {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = EnverBadgeBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { mostrarSelectorHora = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = uiState.horaHoyMasTarde?.let { "| Entrega a las $it |" }
                            ?: "Definir la hora de entrega (obligatoria)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Elegir",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = EnverDarkGreen
                    )
                }
            }
            val horaGuardada = uiState.horaHoyMasTarde
            val calAviso = Calendar.getInstance()
            val avisoHora = when {
                horaGuardada == null -> "Selecciona la hora de entrega para continuar."
                !ValidacionHora.esFutura(
                    horaGuardada,
                    calAviso.get(Calendar.HOUR_OF_DAY),
                    calAviso.get(Calendar.MINUTE)
                ) -> "La hora seleccionada ya pasó; elige otra."
                else -> null
            }
            if (avisoHora != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = avisoHora,
                    fontSize = 11.sp,
                    color = Color(0xFFDC2626)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- BOTÓN CONTINUAR CON LA CONFIRMACIÓN ---
        // Gate: con "Hoy más tarde" exige hora válida y futura antes de avanzar.
        val hoyMasTarde = uiState.deliveryTime == "Hoy más tarde"
        val calGate = Calendar.getInstance()
        val horaOk = !hoyMasTarde ||
            (uiState.horaHoyMasTarde != null &&
                ValidacionHora.esFutura(
                    uiState.horaHoyMasTarde!!,
                    calGate.get(Calendar.HOUR_OF_DAY),
                    calGate.get(Calendar.MINUTE)
                ))
        Button(
            onClick = onContinueClick,
            enabled = uiState.deliveryTime != null && horaOk,
            shape = RoundedCornerShape(25.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EnverGreen,
                disabledContainerColor = EnverTextMuted.copy(alpha = 0.3f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Continuar con la confirmación",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "→", fontSize = 18.sp, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(EnverGreen, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Compañeros verificados con matrícula activa",
                fontSize = 10.sp,
                color = EnverTextMuted,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (mostrarSelectorHora) {
        SelectorHoraDialog(
            horaGuardada = uiState.horaHoyMasTarde,
            onHoraConfirmada = { hora ->
                uiState.horaHoyMasTarde = hora
                mostrarSelectorHora = false
            },
            onDescartar = { mostrarSelectorHora = false }
        )
    }
}

// Opción de tiempo de entrega del Paso 3
data class TimeOption(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val description: String
)

// Selector nativo de hora (Material3, formato 24 h). Guarda "HH:mm" sólo si la
// hora es posterior a la hora local del dispositivo; si no, mantiene el
// diálogo abierto con el mensaje y permite corregir.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorHoraDialog(
    horaGuardada: String?,
    onHoraConfirmada: (String) -> Unit,
    onDescartar: () -> Unit
) {
    val estadoHora = remember {
        val partes = horaGuardada?.split(":")
        if (partes != null && partes.size == 2) {
            TimePickerState(initialHour = partes[0].toInt(), initialMinute = partes[1].toInt(), is24Hour = true)
        } else {
            val ahora = Calendar.getInstance()
            TimePickerState(
                initialHour = ahora.get(Calendar.HOUR_OF_DAY),
                initialMinute = ahora.get(Calendar.MINUTE),
                is24Hour = true
            )
        }
    }
    var errorDialogo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDescartar,
        title = { Text(text = "Hora de entrega", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = estadoHora)
                if (errorDialogo.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorDialogo,
                        fontSize = 11.sp,
                        color = Color(0xFFDC2626)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val hora = String.format(Locale.US, "%02d:%02d", estadoHora.hour, estadoHora.minute)
                val cal = Calendar.getInstance()
                if (ValidacionHora.esFutura(
                        hora,
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE)
                    )
                ) {
                    onHoraConfirmada(hora)
                } else {
                    errorDialogo = "La hora debe ser posterior a la hora actual."
                }
            }) { Text(text = "Aceptar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDescartar) { Text(text = "Cancelar") }
        }
    )
}
