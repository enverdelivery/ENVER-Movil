package com.uttt.enverdelivery.app

import android.app.Application
import android.content.Context
import com.uttt.enverdelivery.app.data.push.EnverFirebaseMessagingService
import com.uttt.enverdelivery.app.data.push.FcmTokenStore
import org.maplibre.android.MapLibre

/**
 * Application: expone el Context para FCM, solicita el token al arrancar
 * cuando Firebase está inicializado (google-services.json presente) e
 * inicializa MapLibre (mapa sin Google Maps / sin MAPS_API_KEY).
 * Sin el archivo, Firebase no se inicializa y el token queda null (honesto).
 */
class EnverApp : Application() {

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        // MapLibre antes de crear cualquier MapView (OpenFreeMap, sin clave).
        try {
            MapLibre.getInstance(this)
        } catch (_: Exception) {
            // Sin MapLibre el mapa no renderiza; el resto de la app sigue.
        }
        // Token al arranque: si Firebase no está listo, obtenerToken → null.
        EnverFirebaseMessagingService.obtenerToken { token ->
            if (!token.isNullOrBlank()) {
                FcmTokenStore(this).guardar(token)
            }
        }
    }

    companion object {
        @Volatile
        var appContext: Context? = null
            private set
    }
}
