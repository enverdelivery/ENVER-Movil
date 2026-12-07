package com.uttt.enverdelivery.app.ui.screens.createorder

import androidx.compose.foundation.background
import android.graphics.Bitmap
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
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.uttt.enverdelivery.app.ui.components.navigation.AccionPublicacion
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// PASO 4 DE 4: Confirmación y publicación. Adaptado del código de referencia
// (RescueSummaryScreen) con las reglas aprobadas: SIN Scaffold ni barra inferior
// propia (los aporta MainScaffold), SIN encabezado global propio (logo/campus del
// encabezado global), barra de pasos REUTILIZADA (OrderStepProgressHeader) y datos
// REALES del CreateOrderUiState (sin información inventada del ejemplo).
@Composable
internal fun CreateOrderStep4Content(
    uiState: CreateOrderUiState,
    onBackClick: () -> Unit,
    onEditClick: () -> Unit,
    puedeEditar: Boolean,
    publicando: Boolean,
    mensajePublicacion: String?,
    acciones: Set<AccionPublicacion>,
    adjuntoRechazado: Boolean,
    onAccion: (AccionPublicacion) -> Unit,
    onRevisarPedidos: (() -> Unit)?,
    onRevisionTerminada: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val ruta = uiState.photoPath
    val fotoBitmap by key(ruta) {
        produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.IO) { ruta?.let { decodeSampledBitmap(File(it)) } }
        }
    }
    val principal = acciones.firstOrNull()
    val etiqueta = when (principal) {
        AccionPublicacion.CON_FOTO -> if (adjuntoRechazado || AccionPublicacion.SIN_FOTO in acciones) "Reintentar con foto" else "Publicar en el campus"
        AccionPublicacion.SIN_FOTO -> "Publicar en el campus"
        AccionPublicacion.REENVIAR -> "Reenviar el mismo pedido"
        AccionPublicacion.CONCILIAR -> "Verificar publicación"
        null -> "Publicar en el campus"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        // --- HEADER SUPERIOR: ATRÁS (mismo patrón que pasos 2 y 3) ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBackClick,
                enabled = puedeEditar,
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

        OrderStepProgressHeader(currentStep = 4)

        Spacer(modifier = Modifier.height(16.dp))

        // --- TÍTULO PRINCIPAL ---
        Text(
            text = "Confirma tu pedido",
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Revisa que todo esté correcto antes de publicar tu solicitud en el campus.",
            fontSize = 12.sp,
            color = EnverTextMuted,
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        // --- TARJETA: FICHA DEL RESCATE ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Encabezado de la ficha + acción editar (regresa al paso 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = EnverBadgeBg,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = EnverDarkGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ficha del Rescate",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Datos de tu solicitud",
                            fontSize = 10.sp,
                            color = EnverTextMuted
                        )
                    }
                    TextButton(onClick = onEditClick, enabled = puedeEditar, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text("Editar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EnverDarkGreen)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // --- SUB-TARJETA: ARTÍCULO SOLICITADO (foto real si existe; si no, icono de categoría) ---
                Surface(
                    color = EnverInputBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val foto = fotoBitmap
                        if (foto != null) {
                            Image(
                                bitmap = foto.asImageBitmap(),
                                contentDescription = "Foto del pedido",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Surface(
                                color = EnverBadgeBg,
                                shape = CircleShape,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emojiCategoria(uiState.selectedCategory), fontSize = 20.sp)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                color = EnverBadgeBg,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = uiState.selectedCategory ?: "",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EnverDarkGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = uiState.orderTitle.ifBlank { "Sin título definido" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 2
                            )
                            if (uiState.specialInstructions.isNotBlank()) {
                                Text(
                                    text = uiState.specialInstructions,
                                    fontSize = 11.sp,
                                    color = EnverTextMuted,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // --- LUGAR DE ENTREGA (datos reales del paso 2) ---
                ResumenRow(
                    icon = Icons.Outlined.MeetingRoom,
                    iconBadgeBg = Color(0xFFE0E7FF),
                    iconTint = Color(0xFF4338CA),
                    title = uiState.selectedHabitualPlace
                        ?: uiState.selectedAddressLabel
                        ?: "Sin ubicación definida",
                    detail = uiState.locationDetail.ifBlank { null }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // --- VENTANA DE ENTREGA (datos reales del paso 3) ---
                ResumenRow(
                    icon = Icons.Outlined.Bolt,
                    iconBadgeBg = Color(0xFFFEF3C7),
                    iconTint = Color(0xFFD97706),
                    title = uiState.deliveryTime ?: "Sin tiempo definido",
                    detail = uiState.horaHoyMasTarde?.let { hora -> "Entrega a las $hora" }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // --- GRATIFICACIÓN (tarifa del paso 1; el importe es el único dato monetario real) ---
                ResumenRow(
                    icon = Icons.Outlined.Autorenew,
                    iconBadgeBg = Color(0xFFE0E7FF),
                    iconTint = Color(0xFF4338CA),
                    title = "Gratificación al compañero",
                    detail = null,
                    valor = tarifaDisplay(uiState.tarifa)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // --- TOTAL A PAGAR ---
                Surface(
                    color = EnverDarkGreen,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pago total al recibir",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Se entrega al compañero al completar el pedido",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        Text(
                            text = tarifaDisplay(uiState.tarifa),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- BOTÓN PUBLICAR ---
        Button(
            onClick = { principal?.let(onAccion) },
            enabled = !publicando && principal != null,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (publicando) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.RocketLaunch,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (publicando) "Publicando..." else etiqueta,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = tarifaDisplay(uiState.tarifa),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (!publicando && AccionPublicacion.SIN_FOTO in acciones && AccionPublicacion.CON_FOTO in acciones) {
            TextButton(onClick = { onAccion(AccionPublicacion.SIN_FOTO) }, modifier = Modifier.fillMaxWidth()) {
                Text("Publicar sin foto", color = EnverDarkGreen, fontWeight = FontWeight.Bold)
            }
        }
        if (mensajePublicacion != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = mensajePublicacion,
                fontSize = 11.sp,
                color = EnverTextMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (onRevisarPedidos != null) {
            TextButton(onClick = onRevisarPedidos, modifier = Modifier.fillMaxWidth()) {
                Text("Revisar mis pedidos", color = EnverDarkGreen)
            }
        }
        if (onRevisionTerminada != null) {
            TextButton(onClick = onRevisionTerminada, modifier = Modifier.fillMaxWidth()) {
                Text("Ya revisé mis pedidos", color = EnverDarkGreen)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Fila de resumen de la ficha (icono con acento de color + título + detalle opcional + valor opcional)
@Composable
private fun ResumenRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBadgeBg: Color,
    iconTint: Color,
    title: String,
    detail: String?,
    valor: String? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = iconBadgeBg,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B),
                maxLines = 2
            )
            if (detail != null) {
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = EnverTextMuted,
                    fontStyle = FontStyle.Italic,
                    maxLines = 2
                )
            }
        }
        if (valor != null) {
            Text(
                text = valor,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
        }
    }
}

// Importe legible: "$X MXN" tal como el usuario lo escribió (sin reescribir valores).
private fun tarifaDisplay(tarifa: String): String =
    if (tarifa.isBlank()) "—" else "$$tarifa MXN"

// Icono emoji por categoría (espejo del mapeo del paso 1; mantiene la vista sin estado compartido extra)
private fun emojiCategoria(categoria: String?): String = when (categoria) {
    "Papelería" -> "📄"
    "Comida" -> "🍔"
    "Tecnología" -> "💻"
    else -> "📦"
}
