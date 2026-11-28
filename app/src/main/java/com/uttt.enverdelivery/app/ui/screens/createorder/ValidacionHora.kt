package com.uttt.enverdelivery.app.ui.screens.createorder

// Validación de la hora "Hoy más tarde" (Paso 3/4), formato 24 horas HH:mm.
// La comparación usa la hora local del dispositivo (obtenida con Calendar,
// compatible desde minSdk 24; java.time requeriría API 26/desugaring). El dato
// vive en el estado local del flujo; no implica zona horaria ni contrato backend.
object ValidacionHora {
    private val formatoRegex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")

    // "HH:mm" válido: 00:00 a 23:59 (rechaza 25:70, formatos incompletos, etc.)
    fun formatoValido(hora: String): Boolean = formatoRegex.matches(hora)

    // La hora debe ser POSTERIOR a la hora local actual del dispositivo.
    fun esFutura(hora: String, horaActualHoras: Int, horaActualMinutos: Int): Boolean {
        if (!formatoValido(hora)) return false
        val horas = hora.substring(0, 2).toInt()
        val minutos = hora.substring(3, 5).toInt()
        return horas > horaActualHoras ||
            (horas == horaActualHoras && minutos > horaActualMinutos)
    }
}
