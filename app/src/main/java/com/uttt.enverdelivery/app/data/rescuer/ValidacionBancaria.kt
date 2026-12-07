package com.uttt.enverdelivery.app.data.rescuer

/**
 * Validación pura de datos bancarios del Frame208 (solo formato).
 * NO afirma que la cuenta exista ni pertenezca al usuario.
 * NO solicita NIP/CVV/contraseña. NO se registran valores en logs.
 * Reglas documentadas del diseño:
 * - Nombre: solo letras y espacios, tope NOMBRE_MAX (40, límite SPEI del frame).
 * - Cuenta/CLABE: solo dígitos; longitudes válidas 10, 16 o 18;
 *   CLABE_LONGITUD = 18 para el contador del frame.
 */
object ValidacionBancaria {

    const val NOMBRE_MAX = 40
    const val CLABE_LONGITUD = 18

    /** Deja solo letras (incl. acentos) y espacios; trunca al tope. */
    fun limpiarNombre(entrada: String): String =
        entrada
            .filter { it.isLetter() || it.isWhitespace() }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(NOMBRE_MAX)

    /** Deja solo dígitos; trunca a 18. */
    fun limpiarClabe(entrada: String): String =
        entrada.filter { it.isDigit() }.take(CLABE_LONGITUD)

    /** null si el nombre es aceptable para el formulario (opcional hasta tocar/blanco). */
    fun errorNombre(nombre: String): String? {
        val n = nombre.trim()
        return when {
            n.isEmpty() -> "Escribe el nombre del titular."
            n.length > NOMBRE_MAX -> "Máximo $NOMBRE_MAX caracteres."
            com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(n) != null ->
                com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.MENSAJE
            else -> null
        }
    }

    /**
     * null si la longitud es 10, 16 o 18 dígitos.
     * Para 18 se aplica el dígito verificador CLABE (mod 10) — validación de
     * formato estándar, no de titularidad real.
     */
    fun errorClabe(clabe: String): String? {
        val c = clabe.filter { it.isDigit() }
        return when (c.length) {
            0 -> "Ingresa la cuenta o CLABE."
            10, 16 -> null
            CLABE_LONGITUD ->
                if (clabeMod10Valida(c)) null
                else "CLABE con dígito verificador inválido."
            else -> "El número debe de tener 10, 16 o 18 dígitos."
        }
    }

    fun esCuentaValida(clabe: String): Boolean = errorClabe(clabe) == null

    fun esNombreValido(nombre: String): Boolean = errorNombre(nombre) == null

    /** Etiqueta de tipo por longitud (sin inventar catálogo de bancos). */
    fun tipoDeCuenta(clabe: String): String? = when (clabe.filter { it.isDigit() }.length) {
        10 -> "Cuenta"
        16 -> "Tarjeta"
        CLABE_LONGITUD -> "CLABE"
        else -> null
    }

    /**
     * Nombre de banco detectado. El diseño lo usa solo si hay catálogo;
     * ENVER no tiene catálogo aprobado → siempre null (honesto).
     * La UI muestra solo el tipo cuando banco es null (como el frame).
     */
    fun bancoDeClabe(clabe: String): String? = null

    /** Dígito verificador CLABE: pesos 3,7,1 sobre dígitos 0..16, mod 10. */
    internal fun clabeMod10Valida(clabe18: String): Boolean {
        if (clabe18.length != CLABE_LONGITUD) return false
        val pesos = intArrayOf(3, 7, 1, 3, 7, 1, 3, 7, 1, 3, 7, 1, 3, 7, 1, 3, 7)
        var suma = 0
        for (i in 0 until 17) {
            val d = clabe18[i] - '0'
            if (d !in 0..9) return false
            suma += d * pesos[i]
        }
        val verificador = (10 - (suma % 10)) % 10
        return clabe18[17] - '0' == verificador
    }
}
