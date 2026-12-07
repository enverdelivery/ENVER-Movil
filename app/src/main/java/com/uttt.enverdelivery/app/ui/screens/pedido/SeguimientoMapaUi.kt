package com.uttt.enverdelivery.app.ui.screens.pedido

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.ubicacion.EtiquetaUbicacion
import com.uttt.enverdelivery.app.data.ubicacion.GeocodificadorInverso
import com.uttt.enverdelivery.app.data.ubicacion.PosicionMedida
import com.uttt.enverdelivery.app.data.ubicacion.SeguimientoUbicacion
import com.uttt.enverdelivery.app.data.ubicacion.VigenciaUbicacion
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.delay
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

private const val ESTILO_MAPA = "https://tiles.openfreemap.org/styles/liberty"
private const val ZOOM_MAX_SEGUIMIENTO = 17.0

/** Con dos puntos casi iguales el ajuste de cámara daría un zoom exagerado: se acota para ver calles. */
internal fun zoomSeguimiento(zoomAjustado: Double): Double = if (zoomAjustado.isNaN()) 16.0 else minOf(zoomAjustado, ZOOM_MAX_SEGUIMIENTO)

/** Lugar de entrega legible. Las coordenadas son solo un dato secundario. */
data class LugarEntrega(val principal: String?, val secundaria: String?, val coordenadas: String?)

/**
 * Calcula el lugar a mostrar con lo que ya trae el pedido (etiqueta del servidor, referencia)
 * y, solo si todo eso es «coordenadas», lo resuelve con el Geocoder sin bloquear la pantalla.
 */
@Composable
fun rememberLugarEntrega(pedido: PedidoSolicitante): LugarEntrega {
    val context = LocalContext.current
    var resuelta by remember(pedido.id, pedido.latitud, pedido.longitud) { mutableStateOf<String?>(null) }
    val base = EtiquetaUbicacion.principal(pedido.direccionCampus, pedido.ubicacionEntrega, null)
    val lat = pedido.latitud
    val lng = pedido.longitud
    LaunchedEffect(pedido.id, lat, lng, base) {
        if (base == null && lat != null && lng != null) resuelta = GeocodificadorInverso.resolver(context, lat, lng)
    }
    val principal = base ?: resuelta
    val coords = if (EtiquetaUbicacion.coordenadasValidas(lat, lng)) EtiquetaUbicacion.coordenadas(lat!!, lng!!) else null
    return LugarEntrega(principal, EtiquetaUbicacion.secundaria(principal, pedido.ubicacionEntrega), coords)
}

/** Texto de ganancia tal como lo recibe el repartidor (`tarifa` del pedido). */
fun textoGanancia(tarifa: String): String {
    val t = tarifa.trim()
    return if (t.isEmpty()) "Sin dato" else if (t.first().isDigit()) "$$t" else t
}

/** Producto, descripción, ganancia del repartidor y lugar de entrega (datos reales del pedido). */
@Composable
internal fun DetallePedidoSolicitanteCard(pedido: PedidoSolicitante, lugar: LugarEntrega) {
    PedidoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text("Detalle del pedido", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = PedidoInk)
            Spacer(Modifier.height(10.dp))
            if (!pedido.imageUrl.isNullOrBlank()) {
                Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp))) {
                    com.uttt.enverdelivery.app.ui.components.media.EnverImage(
                        source = com.uttt.enverdelivery.app.ui.components.media.ImageSource.Remote(pedido.imageUrl),
                        contentDescription = pedido.titulo,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            FilaDato("Producto", pedido.titulo.ifBlank { "Sin dato" } +
                pedido.categoria.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())
            FilaDato("Descripción", pedido.detalles.ifBlank { "Sin descripción" })
            FilaDato("Ganancia del repartidor", textoGanancia(pedido.tarifa))
            FilaDato(
                "Entrega en",
                lugar.principal ?: if (lugar.coordenadas != null) "Buscando el nombre del lugar…" else "Sin dato",
                detalle = lugar.secundaria
            )
            lugar.coordenadas?.let {
                Text(it, fontSize = 10.sp, color = EnverTextMuted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun FilaDato(titulo: String, valor: String, detalle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(titulo, fontSize = 11.sp, color = EnverTextMuted)
        Text(valor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PedidoInk)
        detalle?.let { Text(it, fontSize = 12.sp, color = EnverTextMuted) }
    }
    HorizontalDivider(color = PedidoBorder, thickness = 1.dp)
}

/**
 * Mapa real (MapLibre + OpenFreeMap, ya integrado): destino con las coordenadas del pedido y,
 * si se pasa [repartidor], su última posición medida. No dibuja rutas ni movimientos inventados:
 * sin servicio de rutas configurado solo informa la distancia en línea recta.
 */
@Composable
fun MapaSeguimientoCard(
    destinoLat: Double?,
    destinoLng: Double?,
    etiquetaDestino: String?,
    repartidor: PosicionMedida?,
    mensajeSinRepartidor: String
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    var errorBase by remember { mutableStateOf<String?>(null) }
    val marcadores = remember { arrayOfNulls<Marker>(2) }
    var ahoraMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(repartidor?.marcaMs) {
        while (repartidor != null) { delay(5_000L); ahoraMs = System.currentTimeMillis() }
    }
    val hayDestino = EtiquetaUbicacion.coordenadasValidas(destinoLat, destinoLng)
    val vigencia = SeguimientoUbicacion.vigencia(repartidor, ahoraMs)

    PedidoCard(modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp))) {
            if (hayDestino) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    factory = { ctx -> MapView(ctx).also { mv ->
                        mapView = mv
                        mv.onCreate(null)
                        // Si el proveedor de cartografía no responde, se dice (no se deja un fondo vacío).
                        mv.addOnDidFailLoadingMapListener { motivo ->
                            errorBase = "No pudimos cargar las calles del mapa (sin conexión o el proveedor no responde)."
                            com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.diagnostico("mapa: fallo de carga: ${motivo.take(80)}")
                        }
                        mv.addOnDidFinishLoadingStyleListener { errorBase = null }
                        mv.getMapAsync { m -> m.setStyle(ESTILO_MAPA) { mapa = m } }
                    } },
                    onRelease = { mv -> mapView = null; mapa = null; marcadores[0] = null; marcadores[1] = null; mv.onDestroy() }
                )
            } else {
                Box(Modifier.fillMaxWidth().height(220.dp).padding(20.dp)) {
                    Text("Este pedido no tiene un punto con coordenadas para mostrar en el mapa.",
                        fontSize = 12.sp, color = EnverTextMuted)
                }
            }
        }
        // Marcadores y cámara: solo cuando cambian los datos (sin reconstruir el mapa).
        LaunchedEffect(mapa, destinoLat, destinoLng, repartidor?.lat, repartidor?.lng, vigencia) {
            val m = mapa ?: return@LaunchedEffect
            if (!hayDestino) return@LaunchedEffect
            val destino = LatLng(destinoLat!!, destinoLng!!)
            marcadores[0]?.let { m.removeMarker(it) }
            marcadores[0] = m.addMarker(MarkerOptions().position(destino).title(etiquetaDestino ?: "Punto de entrega"))
            marcadores[1]?.let { m.removeMarker(it) }
            marcadores[1] = null
            if (repartidor != null && vigencia != VigenciaUbicacion.SIN_DATO) {
                val pos = LatLng(repartidor.lat, repartidor.lng)
                marcadores[1] = m.addMarker(MarkerOptions().position(pos).title(
                    if (vigencia == VigenciaUbicacion.OBSOLETA) "Repartidor (última posición)" else "Repartidor"))
                val b = LatLngBounds.Builder().include(destino).include(pos).build()
                // Con dos puntos muy cercanos (p. ej. dos teléfonos en la misma mesa) newLatLngBounds
                // acerca al zoom máximo y la cartografía se ve vacía: se limita a un zoom con calles.
                val ajustada = runCatching { m.getCameraForLatLngBounds(b, intArrayOf(90, 90, 90, 90)) }.getOrNull()
                if (ajustada != null) {
                    m.animateCamera(CameraUpdateFactory.newLatLngZoom(ajustada.target ?: destino,
                        zoomSeguimiento(ajustada.zoom)))
                } else {
                    m.animateCamera(CameraUpdateFactory.newLatLngBounds(b, 90))
                }
            } else {
                m.animateCamera(CameraUpdateFactory.newLatLngZoom(destino, 16.0))
            }
        }
        DisposableEffect(lifecycleOwner, mapView) {
            val mv = mapView
            val obs = LifecycleEventObserver { _, e ->
                when (e) {
                    Lifecycle.Event.ON_START -> mv?.onStart()
                    Lifecycle.Event.ON_RESUME -> mv?.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv?.onPause()
                    Lifecycle.Event.ON_STOP -> mv?.onStop()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            errorBase?.let { Text(it, fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFFB91C1C)) }
            Text(
                when {
                    repartidor == null -> mensajeSinRepartidor
                    vigencia == VigenciaUbicacion.OBSOLETA -> "Sin señal reciente: se muestra la última posición conocida."
                    vigencia == VigenciaUbicacion.IMPRECISA -> "Ubicación poco precisa; la posición puede variar."
                    else -> "Ubicación actualizada."
                },
                fontSize = 12.sp, color = EnverTextMuted
            )
            if (repartidor != null && hayDestino) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Distancia en línea recta al destino:", fontSize = 11.sp, color = EnverTextMuted)
                    Text(SeguimientoUbicacion.textoDistancia(SeguimientoUbicacion.distanciaMetros(
                        repartidor.lat, repartidor.lng, destinoLat!!, destinoLng!!)),
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PedidoInk)
                }
            }
            Spacer(Modifier.width(0.dp))
        }
    }
}
