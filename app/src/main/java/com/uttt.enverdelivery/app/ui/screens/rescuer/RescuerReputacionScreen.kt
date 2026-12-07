package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.rescuer.ResumenReputacion
import com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted

/**
 * Frame111 — «Mi Calidad de Rescatista» (FT-11 R6).
 * Puntos y stats DERIVADOS del modelo (nada inventado): anillo sobre una
 * escala visual 0–1000 (el frame usa esa escala); reglas +40/−25 se listan
 * como informativas porque el modelo no tiene timestamps ni abandono.
 */
@Composable
fun RescuerReputacionScreen(
    resumen: ResumenReputacion,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reglaAbierta by remember { mutableIntStateOf(-1) }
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
            text = "CONFIANZA Y HONOR CAMPUS",
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = EnverDarkGreen
        )
        Text(
            text = "Mi Calidad de Repartidor",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Text(
            text = "Tu impacto positivo y fiabilidad entregando entre facultades.",
            fontSize = 12.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // A) REPUTACIÓN por estrellas (promedio de los solicitantes). Independiente de los puntos.
                Text(text = "Reputación", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextGray)
                Spacer(modifier = Modifier.height(6.dp))
                AnilloPuntos(progreso = (resumen.porcentajeEstrellas ?: 0) / 100f, activo = resumen.porcentajeEstrellas != null)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = resumen.porcentajeEstrellas?.let { "$it %" } ?: "—",
                    fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = TextDark
                )
                Text(
                    text = resumen.valoracion?.let {
                        "${com.uttt.enverdelivery.app.data.rescuer.ReputacionEstrellas.textoPromedio(it)} · " +
                            (resumen.cantidadValoraciones?.let { n -> "$n valoraciones de alumnos" } ?: "valoraciones de alumnos")
                    } ?: "Aún sin valoraciones de alumnos",
                    fontSize = 12.sp, color = TextGray
                )
                Spacer(modifier = Modifier.height(14.dp))
                androidx.compose.material3.HorizontalDivider(color = Color(0xFFE2E8F0))
                Spacer(modifier = Modifier.height(14.dp))
                // B) PROGRESO por puntos y nivel. No determina la reputación.
                Text(text = "Progreso", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextGray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "${resumen.puntos} puntos de progreso", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
                Text(
                    text = com.uttt.enverdelivery.app.data.estadisticas.NivelesRol.texto(resumen.nivel, com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.REPARTIDOR),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = EnverDarkGreen
                )
                Spacer(modifier = Modifier.height(6.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progresoNivel(resumen) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = EnverGreen, trackColor = Color(0xFFE2E8F0)
                )
                Text(
                    text = resumen.puntosSiguienteNivel?.let { "Faltan ${(it - resumen.puntos).coerceAtLeast(0)} puntos para el nivel ${resumen.nivel + 1}" } ?: "Nivel máximo alcanzado",
                    fontSize = 11.sp, color = TextGray
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DatoEstadistica("Entregas", "${resumen.entregasCompletadas}")
                    DatoEstadistica(
                        "Tasa de cumplimiento",
                        resumen.tasaCumplimiento?.let {
                            "${(it * 100).toInt()} %"
                        } ?: "—"
                    )
                    DatoEstadistica(
                        "Cancelaciones penalizadas",
                        "${resumen.cancelacionesPenalizadas}"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "¿Cómo sumas y cuidas puntos?",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Transparencia comunitaria ENVER · tus puntos se recalculan después de cada entrega confirmada.",
            fontSize = 11.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(10.dp))
        ReputacionRepartidor.REGLAS.forEachIndexed { i, regla ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { reglaAbierta = if (reglaAbierta == i) -1 else i },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EnverCardBg)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = regla.titulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(text = regla.descripcion, fontSize = 11.sp, color = TextGray)
                        }
                        Text(
                            text = regla.puntos,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (regla.puntos.startsWith("−")) Color(0xFFB45309) else EnverDarkGreen
                        )
                    }
                    if (!regla.calculable) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Informativa · aún no se calcula automáticamente",
                            fontSize = 10.sp,
                            color = Color(0xFFB45309)
                        )
                    }
                    AnimatedVisibility(visible = reglaAbierta == i) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = regla.detalle, fontSize = 11.sp, color = TextGray)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Últimos Rescates",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDark
            )
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = TextGray,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (resumen.ultimosRescates.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = EnverCardBg,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Aún no hay rescates completados. Cuando el solicitante confirme una entrega aparecerá aquí.",
                    fontSize = 12.sp,
                    color = TextGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            resumen.ultimosRescates.forEach { rescate ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = EnverCardBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rescate.titulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = rescate.ubicacion.ifBlank { "Campus" },
                                fontSize = 11.sp,
                                color = TextGray
                            )
                        }
                        Text(
                            text = rescate.puntosTexto,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EnverDarkGreen
                        )
                    }
                }
            }
        }

        if (resumen.penalizaciones.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "Penalizaciones registradas", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
            Spacer(modifier = Modifier.height(6.dp))
            resumen.penalizaciones.forEach { p ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    color = EnverCardBg, shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.motivo.ifBlank { "Cancelación tras aceptar" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text("Pedido #${p.idPedido.takeLast(6)} · etapa ${p.etapa.name.lowercase().replace('_', ' ')}", fontSize = 11.sp, color = TextGray)
                        }
                        Text("−${p.puntos}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "ENVER es una red basada en el respeto y apoyo mutuo entre estudiantes.",
            fontSize = 11.sp,
            color = TextGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun progresoNivel(r: ResumenReputacion): Float {
    val siguiente = r.puntosSiguienteNivel ?: return 1f
    val base = com.uttt.enverdelivery.app.data.estadisticas.NivelesRol.umbral(r.nivel)
    return if (siguiente <= base) 1f else ((r.puntos - base).toFloat() / (siguiente - base)).coerceIn(0f, 1f)
}

/** Anillo de REPUTACIÓN: porcentaje de estrellas (promedio/5). Gris si aún no hay valoraciones. */
@Composable
private fun AnilloPuntos(progreso: Float, activo: Boolean = true) {
    val verde = if (activo) EnverGreen else Color(0xFFCBD5E1)
    val pista = Color(0xFFE2E8F0)
    Canvas(modifier = Modifier.size(140.dp)) {
        val grosor = 12.dp.toPx()
        val inset = grosor / 2
        drawArc(
            color = pista,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - grosor, size.height - grosor),
            style = Stroke(width = grosor, cap = StrokeCap.Round)
        )
        drawArc(
            color = verde,
            startAngle = -90f,
            sweepAngle = 360f * progreso,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - grosor, size.height - grosor),
            style = Stroke(width = grosor, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun DatoEstadistica(etiqueta: String, valor: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = valor, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = TextDark)
        Text(text = etiqueta, fontSize = 10.sp, color = TextGray, textAlign = TextAlign.Center)
    }
}
