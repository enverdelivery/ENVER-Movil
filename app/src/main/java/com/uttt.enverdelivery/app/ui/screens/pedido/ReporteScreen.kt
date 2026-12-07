package com.uttt.enverdelivery.app.ui.screens.pedido

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.uttt.enverdelivery.app.data.pedido.CategoriasReporte
import com.uttt.enverdelivery.app.data.pedido.LogicaReporte
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/**
 * Frame 56 — ReportOrderIssueScreen (archivo de referencia "7. Frame57.kt").
 * Sin preselección de motivo, sin tarjeta "Prioridad Compensatoria Inmediata"
 * (promesa incumplible), sin "Hace 18 min"; evidencia con picker real.
 */
@Composable
fun ReporteScreen(
    pedido: PedidoSolicitante,
    esDemo: Boolean,
    onAtras: () -> Unit,
    onEnviar: (String, String, Uri?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"

    var categoria by remember { mutableStateOf<String?>(null) }
    var detalle by remember { mutableStateOf("") }
    var evidenciaUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var enviando by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        evidenciaUri = uri
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // --- ATRÁS + DEMO ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AtrasPedidoButton(onClick = onAtras)
            if (esDemo) DemoPill()
        }

        Spacer(modifier = Modifier.height(6.dp))

        // --- TÍTULO ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Reportar un problema con tu pedido",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PedidoInk,
                lineHeight = 27.sp,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "⚠️", fontSize = 19.sp)
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Queremos que ENVER sea una comunidad de confianza total. " +
                "Cuéntanos qué sucedió con tu solicitud.",
            fontSize = 12.sp,
            color = EnverTextMuted,
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        // --- RESUMEN DEL PEDIDO ---
        PedidoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = PedidoGreen2,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pedido #${pedido.id}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PedidoInk
                        )
                    }

                    Surface(
                        color = PedidoPurpleSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = etiquetaEstado(pedido.etapa),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoPurpleText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = PedidoPurpleSoft,
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = inicialesRepartidor(nombre),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PedidoPurpleText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$nombre (Compañero)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PedidoInk
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = PedidoAmberText,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = listOf(
                                    pedido.ubicacionRecogida,
                                    pedido.ubicacionEntrega
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                    .ifBlank { "Sin ruta registrada" },
                                fontSize = 11.sp,
                                color = EnverTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- CATEGORÍA (OBLIGATORIA, SIN PRESELECCIÓN) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "¿Qué inconveniente presentaste?",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PedidoInk
            )
            Text(
                text = "Obligatorio",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = EnverTextMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoriasReporte.OPCIONES.forEach { opcion ->
                val isSelected = categoria == opcion
                val esPrioridad = opcion == CategoriasReporte.MOTIVO_ALTA_PRIORIDAD

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) PedidoSelectedBg else Color.White,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) EnverGreen else PedidoOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { categoria = opcion }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opcion,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.SemiBold
                                },
                                color = if (isSelected) PedidoGreen2 else PedidoInk2,
                                lineHeight = 16.sp
                            )
                            if (esPrioridad) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Caso de alta prioridad de mediación",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PedidoGreen2
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        if (isSelected) {
                            Surface(
                                color = EnverGreen,
                                shape = CircleShape,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Seleccionado",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = PedidoPurpleSoft,
                                shape = CircleShape,
                                modifier = Modifier.size(22.dp)
                            ) {}
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- DETALLE (280) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Detalle de lo ocurrido",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PedidoInk
            )
            Text(
                text = "${detalle.length} / ${LogicaReporte.MAX_DETALLE}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = EnverTextMuted
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = detalle,
            onValueChange = { if (it.length <= LogicaReporte.MAX_DETALLE) detalle = it },
            placeholder = {
                Text(
                    text = "Describe brevemente la situación para la mesa de " +
                        "mediación estudiantil...",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8),
                    lineHeight = 16.sp
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = EnverGreen,
                unfocusedBorderColor = PedidoOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        )

        Spacer(modifier = Modifier.height(18.dp))

        // --- EVIDENCIA (PICKER REAL) ---
        Text(
            text = "Evidencia fotográfica o chat (opcional)",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = PedidoInk
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = if (evidenciaUri != null) PedidoSelectedBg else Color.White,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (evidenciaUri != null) EnverGreen else PedidoOutline
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (evidenciaUri != null) {
                            evidenciaUri = null
                        } else {
                            picker.launch("image/*")
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (evidenciaUri != null) {
                        Icons.Outlined.CheckCircle
                    } else {
                        Icons.Outlined.AddPhotoAlternate
                    },
                    contentDescription = null,
                    tint = if (evidenciaUri != null) {
                        PedidoGreen2
                    } else {
                        PedidoPurpleText
                    },
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (evidenciaUri != null) {
                        "Evidencia adjunta (toca para retirar)"
                    } else {
                        "Adjuntar captura o foto"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (evidenciaUri != null) PedidoGreen2 else PedidoInk
                )
            }
        }

        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = PedidoRed, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- ENVIAR REPORTE (navy, anti doble toque) ---
        Button(
            onClick = {
                val errores = LogicaReporte.validar(categoria, detalle)
                if (errores.isNotEmpty()) {
                    error = errores.first()
                } else if (!enviando) {
                    enviando = true
                    onEnviar(categoria!!, detalle, evidenciaUri)
                }
            },
            enabled = !enviando,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PedidoNavy),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = PedidoAmberText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Enviar reporte a Mediación Estudiantil",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
