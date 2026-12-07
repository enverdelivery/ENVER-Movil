package com.uttt.enverdelivery.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner

/** Ejecuta [accion] al volver a primer plano; no en la entrada inicial a la pantalla. */
@Composable
fun AlReanudar(accion: () -> Unit) {
    val actual by rememberUpdatedState(accion)
    val propietario = LocalLifecycleOwner.current
    DisposableEffect(propietario) {
        var detenida = false
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) detenida = true
            if (evento == Lifecycle.Event.ON_RESUME && detenida) {
                detenida = false
                actual()
            }
        }
        propietario.lifecycle.addObserver(observador)
        onDispose { propietario.lifecycle.removeObserver(observador) }
    }
}
