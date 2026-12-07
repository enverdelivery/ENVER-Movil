package com.uttt.enverdelivery.app.ui.screens.usuario

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.uttt.enverdelivery.app.data.estadisticas.LibroPenalizaciones
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil
import com.uttt.enverdelivery.app.data.estadisticas.NivelesRol
import com.uttt.enverdelivery.app.data.estadisticas.ResumenPerfil
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen

/** Colores del chip de nivel: del verde más claro (nivel 1) al más oscuro (nivel 10) de la paleta ENVER. */
object ColoresNivel {
    private val CLARO = EnverBadgeBg
    private val OSCURO = EnverDarkGreen

    fun fondo(nivel: Int): Color =
        lerp(CLARO, OSCURO, (nivel.coerceIn(1, NivelesRol.MAX) - 1) / (NivelesRol.MAX - 1f))

    /** Texto oscuro sobre verdes claros y blanco sobre verdes oscuros (contraste ≥ 4.5:1 en toda la escala). */
    fun texto(nivel: Int): Color {
        val fondo = luminancia(fondo(nivel)) + 0.05f
        fun contraste(c: Color): Float = luminancia(c).plus(0.05f).let { maxOf(it, fondo) / minOf(it, fondo) }
        return listOf(Color.White, TINTA_OSCURA, Color.Black).maxByOrNull { contraste(it) }!!
    }

    private val TINTA_OSCURA = Color(0xFF022C22) // verde casi negro de la misma familia

    internal fun luminancia(c: Color): Float = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
}

/**
 * Estadísticas reales de la cuenta autenticada: salen de `orders/mine` y `assigned-to-me`, que el
 * servidor filtra por la identidad del JWT. null = aún sin datos o error (no se inventan ceros).
 */
@Composable
fun rememberResumenPerfil(recarga: Int, cargarEntregas: Boolean?): State<ResumenPerfil?> {
    val context = LocalContext.current
    val estado = remember { mutableStateOf<ResumenPerfil?>(null) }
    LaunchedEffect(recarga, cargarEntregas) {
        val repo = AuthGraph.pedidoSolicitanteRepo(context)
        val solicitados = repo.listarMisPedidos("") ?: return@LaunchedEffect
        val entregados = if (cargarEntregas == false) emptyList() else repo.listarAsignados("")
        if (entregados == null && cargarEntregas == true) return@LaunchedEffect
        val cuenta = com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey.from(AuthGraph.tokenActual(context), AuthGraph.identidad(context))
        val penalizaciones = com.uttt.enverdelivery.app.data.estadisticas.LibroPenalizaciones(
            com.uttt.enverdelivery.app.data.pedido.PrefsRegistroMarcas(context)).listar(cuenta)
        estado.value = EstadisticasPerfil.calcular(solicitados, entregados, System.currentTimeMillis(), penalizaciones = penalizaciones)
    }
    return estado
}

/**
 * «Mi calidad de repartidor» con datos reales: entregas de `assigned-to-me` (servidor), libro de
 * penalizaciones de esta cuenta y la valoración que entregue el perfil (null mientras el servidor
 * no la proyecte). Reutiliza la pantalla existente; no crea otra.
 */
@Composable
fun RescuerReputacionHost(valoracion: Double?, onAtras: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var resumen by remember { mutableStateOf<com.uttt.enverdelivery.app.data.rescuer.ResumenReputacion?>(null) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val asignados = AuthGraph.pedidoSolicitanteRepo(context).listarAsignados("")
        if (asignados == null) { error = true; return@LaunchedEffect }
        val cuenta = com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey.from(AuthGraph.tokenActual(context), AuthGraph.identidad(context))
        val pen = LibroPenalizaciones(com.uttt.enverdelivery.app.data.pedido.PrefsRegistroMarcas(context)).listar(cuenta)
        resumen = com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor.resumir(asignados, pen, valoracion)
    }
    val r = resumen
    if (r != null) {
        com.uttt.enverdelivery.app.ui.screens.rescuer.RescuerReputacionScreen(resumen = r, onAtras = onAtras, modifier = modifier)
    } else {
        androidx.compose.foundation.layout.Column(modifier.padding(24.dp)) {
            androidx.compose.material3.TextButton(onClick = onAtras) { androidx.compose.material3.Text("Atrás") }
            androidx.compose.material3.Text(
                if (error) "No pudimos cargar tu calidad de repartidor. Revisa tu conexión e intenta de nuevo."
                else "Cargando tu calidad de repartidor…"
            )
        }
    }
}

/** Ganancia mostrada al repartidor (mismo criterio que el detalle del pedido). */
fun textoGananciaRepartidor(tarifa: String): String = com.uttt.enverdelivery.app.ui.screens.pedido.textoGanancia(tarifa)
