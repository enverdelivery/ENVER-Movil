package com.uttt.enverdelivery.app.data.ubicacion

import java.util.Locale

/**
 * Texto de ubicación legible para personas. Las coordenadas nunca son la
 * descripción principal: solo se muestran como dato secundario.
 */
object EtiquetaUbicacion {
    private const val NUM = """-?\d{1,3}(?:\.\d+)?"""
    private val SOLO_COORDENADAS = Regex(
        """^\s*(?:lat(?:itud)?\.?\s*:?\s*)?$NUM\s*[·,;]\s*(?:lng|lon|long|longitud)?\.?\s*:?\s*$NUM\s*${'$'}""",
        RegexOption.IGNORE_CASE
    )

    /** `true` si el texto es solo un par de coordenadas (p. ej. «Lat 20.1234 · Lng -99.5678»). */
    fun esSoloCoordenadas(texto: String?): Boolean =
        !texto.isNullOrBlank() && SOLO_COORDENADAS.matches(texto)

    fun coordenadas(lat: Double, lng: Double): String =
        String.format(Locale.US, "Lat %.4f · Lng %.4f", lat, lng)

    /** Coordenadas válidas del mapa (descarta nulos, fuera de rango y 0,0). */
    fun coordenadasValidas(lat: Double?, lng: Double?): Boolean =
        lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0 &&
            !(lat == 0.0 && lng == 0.0)

    /**
     * Elige el texto principal: dirección resuelta > etiqueta del servidor (si no es solo
     * coordenadas) > referencia del solicitante (si no es solo coordenadas) > null.
     */
    fun principal(etiquetaServidor: String?, referencia: String?, resuelta: String?): String? =
        listOf(resuelta, etiquetaServidor, referencia)
            .map { it?.trim().orEmpty() }
            .firstOrNull { it.isNotEmpty() && !esSoloCoordenadas(it) }

    /** Referencia complementaria (salón, piso…) distinta del principal y que no sean coordenadas. */
    fun secundaria(principal: String?, referencia: String?): String? {
        val r = referencia?.trim().orEmpty()
        return r.takeIf { it.isNotEmpty() && !esSoloCoordenadas(it) && !it.equals(principal, ignoreCase = true) }
    }
}
