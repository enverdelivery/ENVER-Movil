package com.uttt.enverdelivery.app.data.ubicacion

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * Ubicación del propio dispositivo (FusedLocationProvider) para mostrarla en SU pantalla.
 * Se activa solo mientras el composable que la usa está visible y la entrega está autorizada;
 * [detener] cancela las actualizaciones. No se envía a ningún servidor (el contrato vigente no
 * tiene ruta para ello).
 */
class UbicacionPropia(private val context: Context, private val alCambiar: (PosicionMedida) -> Unit) {
    private val cliente = LocationServices.getFusedLocationProviderClient(context.applicationContext)
    private var callback: LocationCallback? = null

    fun tienePermiso(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun iniciar(): Boolean {
        if (callback != null) return true
        if (!tienePermiso()) return false
        val peticion = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, SeguimientoUbicacion.INTERVALO_MS)
            .setMinUpdateIntervalMillis(SeguimientoUbicacion.INTERVALO_MIN_MS)
            .setMinUpdateDistanceMeters(SeguimientoUbicacion.DESPLAZAMIENTO_MIN_M)
            .build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(r: LocationResult) {
                val l = r.lastLocation ?: return
                alCambiar(PosicionMedida(l.latitude, l.longitude,
                    if (l.hasAccuracy()) l.accuracy else null, System.currentTimeMillis()))
            }
        }
        return try {
            cliente.requestLocationUpdates(peticion, cb, Looper.getMainLooper())
            callback = cb
            true
        } catch (_: SecurityException) { false }
    }

    fun detener() {
        callback?.let { cliente.removeLocationUpdates(it) }
        callback = null
    }
}
