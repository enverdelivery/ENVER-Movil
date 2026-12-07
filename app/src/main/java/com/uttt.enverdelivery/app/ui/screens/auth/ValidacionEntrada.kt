package com.uttt.enverdelivery.app.ui.screens.auth

// Validación local de entrada (FT-06 + contrato de autenticación real):
// formatos básicos, dominio institucional EXACTO del backend y longitud mínima
// de contraseña. La validación final siempre la hace el servidor.
object ValidacionEntrada {
    private val emailRegex = Regex("^[A-Za-z0-9+._-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val telefonoRegex = Regex("^[0-9]{10}$")
    private val dominioInstitucionalRegex =
        Regex("^[A-Za-z0-9+._-]+@uttt\\.edu\\.mx$", RegexOption.IGNORE_CASE)

    // Longitud mínima exigida por el contrato del registro (>= 12).
    private const val LONGITUD_MINIMA_PASSWORD = 12

    fun noVacio(valor: String): Boolean = valor.isNotBlank()

    fun esEmailValido(email: String): Boolean =
        email.isNotBlank() && emailRegex.matches(email.trim())

    // Dominio EXACTO exigido por el backend de registro: @uttt.edu.mx
    // (case-insensitive; no se aceptan otros dominios "parecidos").
    fun esEmailInstitucional(email: String): Boolean =
        dominioInstitucionalRegex.matches(email.trim())

    // Longitud mínima del contrato de registro.
    fun esPasswordSegura(password: String): Boolean =
        password.length >= LONGITUD_MINIMA_PASSWORD

    // Exactamente 10 dígitos (espacios/guiones intermedios ignorados). Regla de
    // INTERFAZ vigente (sustituye la provisional de 8-15); pendiente de
    // confirmación contractual del backend, que podrá ajustarla.
    fun esTelefonoValido(telefono: String): Boolean {
        val limpio = telefono.trim().replace(Regex("[\\s-]"), "")
        return telefonoRegex.matches(limpio)
    }

    // --- Validación de campos de pedido (FT-09 T-C5) ---
    // orderTitle y specialInstructions: máximo 100 y 500 caracteres respectivamente,
    // obligatorio (no vacío), se rechaza contenido con caracteres de control.
    private const val LONGITUD_MAXIMA_TITULO_PEDIDO = 100
    private const val LONGITUD_MAXIMA_INSTRUCCIONES = 500

    fun esTituloPedidoValido(titulo: String): Boolean {
        if (titulo.isBlank()) return false
        val longitud = titulo.length
        if (longitud > LONGITUD_MAXIMA_TITULO_PEDIDO) return false
        // Rechazar caracteres de control (newline, carriage return, tab, etc.)
        return !titulo.any { it.code < 32 || it.code == 127 }
    }

    fun esInstruccionesPedidoValidas(instrucciones: String): Boolean {
        if (instrucciones.isBlank()) return true // vacío es aceptable opcionalmente
        val longitud = instrucciones.length
        if (longitud > LONGITUD_MAXIMA_INSTRUCCIONES) return false
        // Rechazar caracteres de control puros; permitimos saltos \n \r \t planeados
        // pero no caracteres de control invisibles menores a 32 ni 127 (DEL).
        return !instrucciones.any { it.code < 32 || it.code == 127 }
    }

    // Nivel visual 0..4 (provisional, sólo indicación al usuario; la validación
    // final de contraseña corresponde al servidor). 0 = vacía.
    fun evaluarNivelDeSeguridad(password: String): Int {
        if (password.isEmpty()) return 0
        var nivel = 0
        if (password.length >= 8) nivel++
        if (password.length >= 12) nivel++
        if (password.any { it.isDigit() }) nivel++
        if (password.any { it.isLetterOrDigit().not() } && password.any { it.isLetter() }) nivel++
        return nivel
    }

    fun etiquetaDeNivel(nivel: Int): String = when (nivel) {
        0 -> "Vacía"
        1 -> "Baja"
        2 -> "Media"
        3 -> "Alta"
        else -> "Muy alta"
    }
}
