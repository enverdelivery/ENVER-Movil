package com.uttt.enverdelivery.app.ui.screens.rescuer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.ubicacion.PosicionMedida
import com.uttt.enverdelivery.app.data.ubicacion.SeguimientoUbicacion
import com.uttt.enverdelivery.app.data.ubicacion.UbicacionPropia
import com.uttt.enverdelivery.app.ui.screens.pedido.LugarEntrega
import com.uttt.enverdelivery.app.ui.screens.pedido.MapaSeguimientoCard

/**
 * Mapa del repartidor durante la entrega (aceptado → llegué): destino real y SU posición real
 * (FusedLocation). La posición solo vive en esta pantalla: se activa con la pantalla visible y se
 * detiene al salir (onStop) o al cambiar a una etapa sin rastreo; no se envía a ningún servidor.
 */
@Composable
fun RescuerMapaEntrega(pedido: PedidoSolicitante, lugar: LugarEntrega) {
    if (!SeguimientoUbicacion.rastreoPermitido(pedido.etapa, asignadoAMi = true)) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var posicion by remember { mutableStateOf<PosicionMedida?>(null) }
    val servicio = remember { UbicacionPropia(context) { posicion = it } }
    var permiso by remember { mutableStateOf(servicio.tienePermiso()) }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permiso = servicio.tienePermiso()
    }

    DisposableEffect(lifecycleOwner, permiso) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> if (permiso) servicio.iniciar()
                Lifecycle.Event.ON_STOP -> servicio.detener()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        if (permiso && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) servicio.iniciar()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            servicio.detener()
        }
    }

    MapaSeguimientoCard(
        destinoLat = pedido.latitud,
        destinoLng = pedido.longitud,
        etiquetaDestino = lugar.principal,
        repartidor = posicion,
        mensajeSinRepartidor = if (permiso) "Buscando tu ubicación…"
        else "Activa el permiso de ubicación para ver tu posición y la distancia al destino."
    )
    if (!permiso) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            pedirPermiso.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }) { Text("Permitir ubicación") }
    }
}
