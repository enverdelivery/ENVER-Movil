package com.uttt.enverdelivery.app.data.pedido

// Coordenadas de ubicación para POST /orders (guía §18–§19).
// Reglas: lat −90..90, lng −180..180; ambas o ninguna; jamás 0,0;
// al menos locationDetail o selectedAddressLabel.
object UbicacionPedido {

    data class Coordenadas(
        val lat: Double,
        val lng: Double
    )

    /** Valida un par de coordenadas. null = válido; string = motivo. */
    fun validarCoordenadas(lat: Double?, lng: Double?): String? {
        if (lat == null && lng == null) return null
        if (lat == null || lng == null) {
            return "Envía latitud y longitud juntas, o ninguna."
        }
        if (lat == 0.0 && lng == 0.0) {
            return "Coordenadas no válidas (0,0)."
        }
        if (lat < -90.0 || lat > 90.0) return "Latitud fuera de rango."
        if (lng < -180.0 || lng > 180.0) return "Longitud fuera de rango."
        return null
    }

    /**
     * Construye el par de coordenadas a enviar (o null si se omiten).
     * Solo se envían completas; nunca se inventa 0,0.
     */
    fun aPayload(lat: Double?, lng: Double?): Coordenadas? {
        if (validarCoordenadas(lat, lng) != null) return null
        if (lat == null || lng == null) return null
        return Coordenadas(lat, lng)
    }

    /** Debe existir locationDetail o selectedAddressLabel (§19). */
    fun validarTextoUbicacion(locationDetail: String?, selectedAddressLabel: String?): String? {
        val detail = locationDetail?.trim().orEmpty()
        val label = selectedAddressLabel?.trim().orEmpty()
        return if (detail.isEmpty() && label.isEmpty()) {
            "Indica el detalle de ubicación o la dirección del campus."
        } else {
            null
        }
    }
}
