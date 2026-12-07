package com.uttt.enverdelivery.app.ui.screens.pedido

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ProgresoEtapas

// --- Tokens de color de los frames del flujo del solicitante ---
// (los que coinciden con el tema ENVER se importan desde ui.theme)
val PedidoGreen2 = Color(0xFF047857)
val PedidoPurple = Color(0xFF4F46E5)
val PedidoPurpleSoft = Color(0xFFEEF2FF)
val PedidoPurpleText = Color(0xFF4338CA)
val PedidoAmberBg = Color(0xFFFEF3C7)
val PedidoAmberText = Color(0xFFD97706)
val PedidoRed = Color(0xFFDC2626)
val PedidoCancelBg = Color(0xFFE2E8F0)
val PedidoSelectedBg = Color(0xFFE6F6F0)
val PedidoStar = Color(0xFFF59E0B)
val PedidoNavy = Color(0xFF1E293B)
val PedidoInk = Color(0xFF0F172A)
val PedidoInk2 = Color(0xFF1E293B)
val PedidoBorder = Color(0xFFF1F5F9)
val PedidoOutline = Color(0xFFE2E8F0)

/** Tarjeta estándar de los frames (blanca, 24dp, borde 0xFFF1F5F9, elevación 2). */
@Composable
internal fun PedidoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, PedidoBorder),
        modifier = modifier
    ) {
        Column(content = content)
    }
}

/** Indicador DEMO visible en todas las pantallas del flujo (spec R2). */
@Composable
internal fun DemoPill(modifier: Modifier = Modifier) {
    Surface(
        color = PedidoAmberBg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = "DEMO",
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = PedidoAmberText,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

/** Botón "Atrás" de los frames 58 / 57 / 56. */
@Composable
internal fun AtrasPedidoButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(30.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.ArrowBack,
                contentDescription = "Atrás",
                tint = Color(0xFF334155),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Atrás",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF334155)
            )
        }
    }
}

/** Icono de categoría para las tarjetas del pedido (sin inventar imágenes). */
internal fun iconoCategoria(categoria: String): ImageVector =
    when (categoria.lowercase()) {
        "comida" -> Icons.Outlined.LocalCafe
        "papelería", "papeleria" -> Icons.Outlined.Description
        "tecnología", "tecnologia" -> Icons.Outlined.Calculate
        else -> Icons.Outlined.Inventory2
    }

/** Iniciales del repartidor para avatares (máx. 2 letras). */
internal fun inicialesRepartidor(nombre: String?): String {
    val palabras = nombre?.trim()?.split(Regex("\\s+"))?.filter { it.isNotBlank() } ?: emptyList()
    return when {
        palabras.isEmpty() -> "··"
        palabras.size == 1 -> palabras[0].take(2).uppercase()
        else -> (palabras[0].take(1) + palabras[1].take(1)).uppercase()
    }
}

/**
 * DevSecOps H22 (2026-12-07): el teléfono lo escribe OTRO usuario. Antes se pasaba la cadena
 * original al marcador, de modo que «*21*666 12345678» (≥ 8 dígitos) precargaba un código
 * MMI/USSD (p. ej. desvío de llamadas). Solo se conservan un «+» inicial y los dígitos.
 * Devuelve null si no hay al menos 8 dígitos (misma regla que antes).
 */
internal fun numeroMarcable(telefono: String?): String? {
    val limpio = telefono?.trim() ?: return null
    val digitos = limpio.filter { it in '0'..'9' }
    if (digitos.length < 8) return null
    return if (limpio.startsWith("+")) "+$digitos" else digitos
}

/** Abre el marcador telefónico (ACTION_DIAL) solo con un número verificable. */
internal fun llamarConMarcador(context: Context, telefono: String?) {
    val numero = numeroMarcable(telefono) ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", numero, null)))
    } catch (_: ActivityNotFoundException) {
        // Sin app de teléfono: no se inventa ningún mecanismo alternativo.
    }
}

/** Texto de la píldora de estado del frame 58. */
internal fun etiquetaEstado(etapa: com.uttt.enverdelivery.app.data.pedido.EtapaPedido): String =
    when (etapa) {
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PUBLICADO -> "PUBLICADO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.ACEPTADO -> "ACEPTADO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.CONSIGUIENDO -> "CONSIGUIENDO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.PRODUCTO_CONSEGUIDO -> "PRODUCTO CONSEGUIDO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.EN_CAMINO -> "EN CAMINO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.LLEGUE,
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.ESPERANDO_CONFIRMACION,
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.ENTREGA_PENDIENTE -> "EN LA PUERTA"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.COMPLETADO -> "COMPLETADO"
        com.uttt.enverdelivery.app.data.pedido.EtapaPedido.CANCELADO -> "CANCELADO"
    }

/** "Paso N de 5" derivado del modelo (0..5). */
internal fun textoPaso(etapa: com.uttt.enverdelivery.app.data.pedido.EtapaPedido): String {
    val indice = ProgresoEtapas.indice(etapa)
    val n = if (indice < 0) 1 else (indice + 1).coerceAtMost(5)
    return "Paso $n de 5"
}

/** Paso del timeline (título + subtítulo) del frame. */
internal data class PasoRescate(val titulo: String, val subtitulo: String)

/** Los 5 pasos del timeline, derivados del pedido (sin inventar datos personales). */
internal fun pasosRescate(pedido: PedidoSolicitante): List<PasoRescate> {
    val nombre = pedido.nombreRepartidor ?: "Tu repartidor"
    val recogida = pedido.ubicacionRecogida.ifBlank { "el punto de origen" }
    val entrega = pedido.ubicacionEntrega.ifBlank { "tu punto de entrega" }
    return listOf(
        PasoRescate(
            titulo = "Pedido publicado",
            subtitulo = "Solicitud enviada a la comunidad de campus"
        ),
        PasoRescate(
            titulo = "$nombre aceptó el rescate",
            subtitulo = "Compañero en ruta hacia el punto de origen"
        ),
        PasoRescate(
            titulo = "Producto conseguido",
            subtitulo = "Artículo recogido en $recogida"
        ),
        PasoRescate(
            titulo = "En camino a tu salón",
            subtitulo = "En ruta a $entrega"
        ),
        PasoRescate(
            titulo = "Entrega y revisión en mano",
            subtitulo = "Revisa tu artículo y confirma que esté todo en orden."
        )
    )
}

/**
 * Fila única del timeline de los frames 58/84.
 * - completado: check verde.
 * - activo (no final): badge morado numerado; activo final: círculo morado Inventory2.
 * - futuro: círculo gris (Inventory2 tenue solo en el paso final).
 */
@Composable
internal fun PedidoTimelineStep(
    titulo: String,
    subtitulo: String,
    tiempo: String,
    completado: Boolean,
    activo: Boolean,
    esFinal: Boolean,
    numeroPaso: Int,
    conector: Boolean,
    colorConector: Color
) {
    val contenedor = if (activo) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PedidoPurpleSoft)
            .padding(10.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    }

    Row(modifier = contenedor, verticalAlignment = Alignment.Top) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                completado -> Surface(
                    color = EnverGreenCompat,
                    shape = CircleShape,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Completado",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                activo && esFinal -> Surface(
                    color = PedidoPurple,
                    shape = CircleShape,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "Paso actual",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                activo -> Surface(
                    color = PedidoPurple,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = numeroPaso.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
                esFinal -> Surface(
                    color = EnverInputBgCompat,
                    shape = CircleShape,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = EnverTextMutedCompat,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                else -> Surface(
                    color = EnverInputBgCompat,
                    shape = CircleShape,
                    modifier = Modifier.size(24.dp)
                ) {}
            }

            if (conector) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(26.dp)
                        .background(colorConector)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (activo) PedidoPurple else PedidoInk
                )

                if (tiempo.isNotEmpty()) {
                    if (activo) {
                        Surface(
                            color = PedidoPurple,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = tiempo,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = tiempo,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = EnverTextMutedCompat
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitulo,
                fontSize = 11.sp,
                color = if (activo) Color(0xFF334155) else EnverTextMutedCompat,
                lineHeight = 15.sp
            )
        }
    }
}

/**
 * Timeline de 5 pasos con colores de conector derivados del progreso:
 * verde = siguiente paso completado; morado = siguiente paso activo; gris = pendiente.
 */
@Composable
internal fun PedidoTimeline(pedido: PedidoSolicitante, modifier: Modifier = Modifier) {
    val pasos = pasosRescate(pedido)
    val indice = ProgresoEtapas.indice(pedido.etapa).coerceIn(0, 5)
    pasos.forEachIndexed { i, paso ->
        val completado = i < indice
        val activo = i == indice && indice < 5
        val colorConector = when {
            i >= 4 -> Color.Transparent
            i == indice - 1 -> PedidoPurple
            i < indice - 1 -> EnverGreenCompat
            else -> PedidoOutline
        }
        PedidoTimelineStep(
            titulo = paso.titulo,
            subtitulo = paso.subtitulo,
            tiempo = if (activo) "En curso" else "",
            completado = completado,
            activo = activo,
            esFinal = i == 4,
            numeroPaso = i + 1,
            conector = i < 4,
            colorConector = colorConector
        )
        if (i < pasos.lastIndex) Spacer(modifier = Modifier.height(4.dp))
    }
}

// Alias locales para no arrastrar imports de tema a cada uso interno.
private val EnverGreenCompat = Color(0xFF10B981)
private val EnverInputBgCompat = Color(0xFFF1F5F9)
private val EnverTextMutedCompat = Color(0xFF64748B)
