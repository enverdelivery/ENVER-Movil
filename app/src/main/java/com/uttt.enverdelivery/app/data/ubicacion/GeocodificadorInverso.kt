package com.uttt.enverdelivery.app.data.ubicacion

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Resuelve coordenadas a un nombre de lugar con el Geocoder del sistema (el mismo ya usado
 * en el paso 2). No bloquea la interfaz: corre en IO con tiempo límite y devuelve null si el
 * servicio no está o no encuentra dirección. Guarda en memoria los aciertos por celda (~11 m).
 */
object GeocodificadorInverso {
    private const val LIMITE_MS = 4_000L
    private val cache = object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 64
    }

    internal fun clave(lat: Double, lng: Double) = String.format(Locale.US, "%.4f,%.4f", lat, lng)

    /** Texto corto «Calle Corregidora 12, Colonia» sin repetir datos vacíos. Función pura. */
    fun formatear(
        calle: String?, numero: String?, colonia: String?, localidad: String?, linea0: String?
    ): String? {
        val via = listOfNotNull(calle?.trim()?.takeIf { it.isNotEmpty() }, numero?.trim()?.takeIf { it.isNotEmpty() })
            .joinToString(" ").takeIf { it.isNotEmpty() }
        val zona = (colonia ?: localidad)?.trim()?.takeIf { it.isNotEmpty() }
        val corto = listOfNotNull(via, zona).distinct().joinToString(", ")
        val texto = corto.ifEmpty { linea0?.trim().orEmpty() }
        return texto.takeIf { it.isNotEmpty() && !EtiquetaUbicacion.esSoloCoordenadas(it) }
    }

    @Suppress("DEPRECATION")
    suspend fun resolver(context: Context, lat: Double, lng: Double): String? {
        if (!EtiquetaUbicacion.coordenadasValidas(lat, lng)) return null
        val k = clave(lat, lng)
        synchronized(cache) { cache[k] }?.let { return it }
        if (!Geocoder.isPresent()) return null
        val resultado = withTimeoutOrNull(LIMITE_MS) {
            withContext(Dispatchers.IO) {
                try {
                    Geocoder(context.applicationContext, Locale.getDefault())
                        .getFromLocation(lat, lng, 1)?.firstOrNull()?.let {
                            formatear(it.thoroughfare, it.subThoroughfare, it.subLocality, it.locality,
                                if (it.maxAddressLineIndex >= 0) it.getAddressLine(0) else null)
                        }
                } catch (_: Exception) {
                    null // sin red / servicio no disponible: se conserva el texto previo
                }
            }
        }
        if (resultado != null) synchronized(cache) { cache[k] = resultado }
        return resultado
    }
}
