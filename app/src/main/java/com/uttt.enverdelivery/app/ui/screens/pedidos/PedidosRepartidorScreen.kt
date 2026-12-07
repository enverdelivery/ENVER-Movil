package com.uttt.enverdelivery.app.ui.screens.pedidos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.screens.rescuer.RescuerDetalleCompletadoScreen
import com.uttt.enverdelivery.app.ui.screens.usuario.RescuerReputacionHost
import com.uttt.enverdelivery.app.ui.screens.usuario.textoGananciaRepartidor
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

/** Clasificación de las entregas del repartidor (solo lo que devuelve `assigned-to-me`). */
internal object HistorialRepartidor {
    data class Grupos(
        val enCurso: List<PedidoSolicitante>,
        val completadas: List<PedidoSolicitante>,
        val canceladas: List<PedidoSolicitante>
    )

    /** Detalle del servidor sobre el resumen; si no hay detalle (o no coincide) se conserva el resumen. El detalle manda en estado/datos; el nombre se conserva si el detalle no lo trae. */
    fun combinar(resumen: PedidoSolicitante, detalle: PedidoSolicitante?): PedidoSolicitante {
        if (detalle == null || detalle.id != resumen.id || detalle.etapa != EtapaPedido.COMPLETADO) return resumen
        return detalle.copy(nombreSolicitante = detalle.nombreSolicitante?.takeIf { it.isNotBlank() } ?: resumen.nombreSolicitante)
    }

    fun agrupar(asignados: List<PedidoSolicitante>): Grupos {
        val unicos = asignados.filter { it.id.isNotBlank() }.distinctBy { it.id }
        return Grupos(
            enCurso = unicos.filter { it.etapa != EtapaPedido.COMPLETADO && it.etapa != EtapaPedido.CANCELADO },
            completadas = unicos.filter { it.etapa == EtapaPedido.COMPLETADO },
            canceladas = unicos.filter { it.etapa == EtapaPedido.CANCELADO }
        )
    }
}

/**
 * «Mis pedidos» en modo REPARTIDOR: las entregas asignadas a esta cuenta. Un pedido completado abre
 * la vista del repartidor (nunca la de recepción/calificación del solicitante).
 */
@Composable
fun PedidosRepartidorScreen(onIrAEntregaActiva: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var recarga by remember { mutableIntStateOf(0) }
    var estado by remember { mutableStateOf<HistorialRepartidor.Grupos?>(null) }
    var error by remember { mutableStateOf(false) }
    var seleccionado by remember { mutableStateOf<PedidoSolicitante?>(null) }
    var verCalidad by remember { mutableStateOf(false) }

    LaunchedEffect(recarga) {
        val lista = AuthGraph.pedidoSolicitanteRepo(context).listarAsignados("")
        if (lista == null) { error = true } else { error = false; estado = HistorialRepartidor.agrupar(lista) }
    }

    // El resumen de assigned-to-me no trae descripción ni lugar: se completa con GET /orders/{id} (solo lectura).
    var detalleCompleto by remember { mutableStateOf<PedidoSolicitante?>(null) }
    var cargandoDetalle by remember { mutableStateOf(false) }
    LaunchedEffect(seleccionado?.id) {
        detalleCompleto = null
        val resumen = seleccionado ?: return@LaunchedEffect
        cargandoDetalle = true
        val r = AuthGraph.pedidoSolicitanteRepo(context).consultarEstado(resumen.id)
        detalleCompleto = HistorialRepartidor.combinar(resumen, (r as? com.uttt.enverdelivery.app.data.pedido.ResultadoPedidoSolicitante.Publicado)?.pedido)
        cargandoDetalle = false
    }

    val sel = seleccionado
    when {
        verCalidad -> RescuerReputacionHost(valoracion = null, onAtras = { verCalidad = false }, modifier = modifier)
        sel != null && sel.etapa == EtapaPedido.COMPLETADO && cargandoDetalle -> Text("Cargando la entrega…", modifier = modifier.padding(24.dp))
        sel != null && sel.etapa == EtapaPedido.COMPLETADO -> RescuerDetalleCompletadoScreen(
            pedido = detalleCompleto ?: sel,
            onVolverAPedidos = { seleccionado = null },
            onVerReputacion = { verCalidad = true },
            modifier = modifier
        )
        else -> Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Mis entregas", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
            Text("Pedidos que te asignaron como repartidor.", fontSize = 12.sp, color = EnverTextMuted)
            Spacer(Modifier.height(12.dp))
            val g = estado
            when {
                g == null && error -> {
                    Text("No pudimos cargar tus entregas. Revisa tu conexión.", fontSize = 13.sp, color = Color(0xFFB91C1C))
                    TextButton(onClick = { recarga++ }) { Text("Reintentar", color = EnverDarkGreen) }
                }
                g == null -> Text("Cargando tus entregas…", fontSize = 13.sp, color = EnverTextMuted)
                g.enCurso.isEmpty() && g.completadas.isEmpty() && g.canceladas.isEmpty() ->
                    Text("Aún no tienes entregas asignadas.", fontSize = 13.sp, color = EnverTextMuted)
                else -> {
                    Seccion("En curso", g.enCurso) { onIrAEntregaActiva() }
                    Seccion("Completadas", g.completadas) { seleccionado = it }
                    Seccion("Canceladas", g.canceladas) { seleccionado = null }
                }
            }
        }
    }
}

@Composable
private fun Seccion(titulo: String, pedidos: List<PedidoSolicitante>, onClick: (PedidoSolicitante) -> Unit) {
    if (pedidos.isEmpty()) return
    Text("$titulo (${pedidos.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A),
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    pedidos.forEach { p ->
        Card(
            onClick = { onClick(p) },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg),
            border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.titulo.ifBlank { p.categoria }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text(p.nombreSolicitante?.let { "Para $it" } ?: "Solicitante del campus", fontSize = 11.sp, color = EnverTextMuted)
                }
                Text(textoGananciaRepartidor(p.tarifa), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = EnverDarkGreen)
            }
        }
    }
}
