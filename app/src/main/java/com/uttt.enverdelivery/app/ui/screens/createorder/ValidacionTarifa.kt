package com.uttt.enverdelivery.app.ui.screens.createorder

// Límites de la tarifa solicitada (requisito de interfaz del flujo de creación):
// máx 5 dígitos enteros, punto decimal opcional y hasta 2 decimales (99999.99).
// La regla de negocio previa (mayor a $0.00) se conserva. La política final de
// importes la definirá el contrato del backend (pendiente).
object ValidacionTarifa {
    private const val MAX_ENTEROS = 5
    private const val MAX_DECIMALES = 2

    // Sanitización de la ENTRADA: solo dígitos + un punto decimal; corta a 5
    // enteros y 2 decimales; descarta letras, símbolos y el signo negativo.
    // Editable siempre: borrar/editar re-sanitiza el texto resultante.
    fun sanitize(raw: String): String {
        val cleaned = StringBuilder()
        var decimalStarted = false
        var integerCount = 0
        var decimalCount = 0
        for (c in raw) {
            when {
                c.isDigit() -> {
                    if (!decimalStarted) {
                        if (integerCount >= MAX_ENTEROS) continue
                        integerCount++
                    } else {
                        if (decimalCount >= MAX_DECIMALES) continue
                        decimalCount++
                    }
                    cleaned.append(c)
                }
                c == '.' && !decimalStarted && cleaned.isNotEmpty() -> {
                    decimalStarted = true
                    cleaned.append('.')
                }
            }
        }
        return cleaned.toString()
    }

    // Validación previa a guardar/continuar: formato 1..5 enteros con hasta 2
    // decimales, mayor a 0 y dentro del máximo 99999.99.
    fun esValida(value: String): Boolean {
        if (!Regex("^\\d{1,5}(\\.\\d{1,2})?$").matches(value)) return false
        val amount = value.toDoubleOrNull() ?: return false
        return amount > 0.0 && amount <= 99999.99
    }
}
