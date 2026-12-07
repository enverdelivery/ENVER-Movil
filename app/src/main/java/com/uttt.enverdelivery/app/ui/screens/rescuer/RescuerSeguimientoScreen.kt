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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.LogicaCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.RolCancelacion
import com.uttt.enverdelivery.app.ui.screens.pedido.PedidoTimeline
import com.uttt.enverdelivery.app.ui.screens.pedido.textoPaso
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/** Textos hero por etapa (literales de los frames 134/215/216/218/217/219). */
private data class HeroSeguimiento(val titulo: String, val pill: String, val subtitulo: String)

private fun heroDe(etapa: EtapaPedido): HeroSeguimiento = when (etapa) {
    EtapaPedido.ACEPTADO -> HeroSeguimiento(
        "Pedido asignado", "Oficial",
        "Toma el encargo y consigue el producto en el campus."
    )
    EtapaPedido.CONSIGUIENDO -> HeroSeguimiento(
        "Consiguiendo producto", "En curso",
        "Consigue los artículos indicados por el solicitante en el campus."
    )
    EtapaPedido.PRODUCTO_CONSEGUIDO -> HeroSeguimiento(
        "Producto conseguido", "Listo",
        "Material verificado. Ahora llévalo al punto de entrega asignado."
    )
    EtapaPedido.EN_CAMINO -> HeroSeguimiento(
        "En camino al punto", "En ruta",
        "Dirígete al punto de entrega asignado."
    )
    EtapaPedido.LLEGUE -> HeroSeguimiento(
        "Llegaste al punto de entrega", "En puerta",
        "Solicita la confirmación digital del solicitante."
    )
    EtapaPedido.ESPERANDO_CONFIRMACION -> HeroSeguimiento(
        "Esperando confirmación", "En validación",
        "El solicitante debe confirmar que recibió el pedido para liberar tu recompensa."
    )
    EtapaPedido.CANCELADO -> HeroSeguimiento(
        "Pedido cancelado", "Cancelado",
        "Este pedido ya no está en tu ruta activa."
    )
    else -> HeroSeguimiento("Detalle de entrega", "En curso", "")
}

private fun ctaDe(etapa: EtapaPedido): String? = when (etapa) {
    EtapaPedido.ACEPTADO -> "Comenzar a conseguir producto"
    EtapaPedido.CONSIGUIENDO -> "Ya tengo el producto"
    EtapaPedido.PRODUCTO_CONSEGUIDO -> "Ir al punto de entrega"
    EtapaPedido.EN_CAMINO -> "Llegué al salón"
    EtapaPedido.LLEGUE -> "Pedido entregado"
    EtapaPedido.ESPERANDO_CONFIRMACION -> "Ir a entrega completada"
    EtapaPedido.CANCELADO -> "Volver a pedidos"
    else -> null
}

/**
 * Seguimiento del repartidor (FT-11 R4): UNA pantalla para los estados
 * 134/215/216/218/217/219. El CTA solo ejecuta transiciones de repartidor;
 * en ESPERANDO_CONFIRMACION el botón queda deshabilitado (el repartidor no
 * completa el pedido: esa confirmación es del solicitante).
 */
@Composable
fun RescuerSeguimientoScreen(
    pedido: PedidoSolicitante,
    enVuelo: Boolean,
    mensajeError: String?,
    onAtras: () -> Unit,
    onAccionPrincipal: () -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarReporte by remember { mutableStateOf(false) }
    val hero = heroDe(pedido.etapa)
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
                text = hero.titulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDark,
                modifier = Modifier.weight(1f)
            )
            val (fondoPill, textoPill) = when (pedido.etapa) {
                EtapaPedido.CANCELADO -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
                EtapaPedido.ESPERANDO_CONFIRMACION -> Color(0xFFFEF3C7) to Color(0xFF92400E)
                else -> Color(0xFFD1FAE5) to EnverDarkGreen
            }
            PillRescuer(texto = hero.pill, colorFondo = fondoPill, colorTexto = textoPill)
        }
        if (hero.subtitulo.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = hero.subtitulo, fontSize = 13.sp, color = TextGray)
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = textoPaso(pedido.etapa),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = EnverDarkGreen
        )

        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = pedido.titulo.ifBlank { "Pedido del campus" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextDark
                )
                if (pedido.detalles.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = pedido.detalles, fontSize = 12.sp, color = TextGray)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("GANANCIA", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextGray)
                        Text(
                            text = pedido.tarifa,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EnverDarkGreen
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("ENTREGA EN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextGray)
                        Text(
                            text = (com.uttt.enverdelivery.app.data.ubicacion.EtiquetaUbicacion.principal(pedido.ubicacionEntrega, pedido.direccionCampus, null) ?: "Campus"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark
                        )
                    }
                }
                if (pedido.nombreSolicitante?.isNotBlank() == true) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Para ${pedido.nombreSolicitante}",
                        fontSize = 12.sp,
                        color = TextGray
                    )
                }
            }
        }

        if (pedido.etapa == EtapaPedido.CANCELADO) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFFEE2E2),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = when (pedido.canceladoPor) {
                            RolCancelacion.REPARTIDOR -> "Cancelado por ti"
                            RolCancelacion.SOLICITANTE -> "Cancelado por el solicitante"
                            null -> "Pedido cancelado"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF991B1B)
                    )
                    if (!pedido.motivoCancelacion.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Motivo: ${pedido.motivoCancelacion}",
                            fontSize = 12.sp,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }
            }
        }

        val lugar = com.uttt.enverdelivery.app.ui.screens.pedido.rememberLugarEntrega(pedido)
        if (pedido.etapa != EtapaPedido.CANCELADO) {
            Spacer(modifier = Modifier.height(14.dp))
            RescuerMapaEntrega(pedido, lugar)
        }

        Spacer(modifier = Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Estado de la entrega",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(10.dp))
                PedidoTimeline(pedido = pedido)
            }
        }

        mensajeError?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = it, fontSize = 12.sp, color = Color(0xFFDC2626))
        }

        Spacer(modifier = Modifier.height(16.dp))
        val cta = ctaDe(pedido.etapa)
        if (cta != null) {
            val esperando = pedido.etapa == EtapaPedido.ESPERANDO_CONFIRMACION
            val cancelado = pedido.etapa == EtapaPedido.CANCELADO
            BotonPrincipalRescuer(
                texto = cta,
                onClick = { if (cancelado) onAtras() else onAccionPrincipal() },
                habilitado = !esperando,
                cargando = enVuelo
            )
            if (esperando) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Esperando la confirmación en la app del solicitante. " +
                        "El repartidor no completa el pedido por su cuenta.",
                    fontSize = 11.sp,
                    color = TextGray,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            if (pedido.etapa == EtapaPedido.LLEGUE) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Al presionar se solicitará la confirmación digital inmediata en la app del solicitante.",
                    fontSize = 11.sp,
                    color = TextGray,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        val puedeCancelar = LogicaCancelacionRepartidor.puedeCancelar(
            pedido.etapa,
            pedido.idRepartidor != null
        )
        if (puedeCancelar) {
            Spacer(modifier = Modifier.height(4.dp))
            EnlaceRescuer(texto = "Cancelar pedido", onClick = onCancelar, habilitado = !enVuelo)
        }
        when (pedido.etapa) {
            EtapaPedido.EN_CAMINO -> EnlaceRescuer(texto = "Reportar demora", onClick = { mostrarReporte = true })
            EtapaPedido.LLEGUE -> EnlaceRescuer(texto = "Reportar problema en puerta", onClick = { mostrarReporte = true })
            else -> Unit
        }
        EnlaceRescuer(texto = "Volver a pedidos", onClick = onAtras, habilitado = !enVuelo)
    }

    if (mostrarReporte) {
        AlertDialog(
            onDismissRequest = { mostrarReporte = false },
            title = { Text("Reporte", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "El reporte de problemas del repartidor no está disponible " +
                        "para tu cuenta en este momento. " +
                        "Si tuviste un problema con la entrega, avísalo al " +
                        "solicitante desde el chat del pedido."
                )
            },
            confirmButton = {
                TextButton(onClick = { mostrarReporte = false }) { Text("Entendido") }
            }
        )
    }
}
