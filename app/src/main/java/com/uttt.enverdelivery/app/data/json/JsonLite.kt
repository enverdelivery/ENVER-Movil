package com.uttt.enverdelivery.app.data.json

// JSON mínimo SIN dependencias nuevas: serializa cuerpos de autenticación
// (solo cadenas) y extrae campos de respuestas conocidas. No es una librería
// general: cubre exactamente el contrato de /api/v1/auth/*.
object JsonLite {

    // Construye {"k1":"v1","k2":"v2"} con escape de comillas, backslash y
    // caracteres de control. El orden de pares es el declarado (contrato fijo).
    fun body(vararg fields: Pair<String, String>): String =
        fields.joinToString(separator = ",", prefix = "{", postfix = "}") { (key, value) ->
            "${quote(key)}:${quote(value)}"
        }

    // Igual que body pero admite null explícito (p. ej. mediaId:null en
    // POST /api/v1/orders). El null se serializa como JSON null, sin comillas.
    fun bodyPares(vararg fields: Pair<String, String?>): String =
        fields.joinToString(separator = ",", prefix = "{", postfix = "}") { (key, value) ->
            if (value == null) "${quote(key)}:null"
            else "${quote(key)}:${quote(value)}"
        }

    // Extrae el valor de "key" cuando es una cadena JSON ("..."), respetando
    // escapes. Devuelve null si no existe o no es cadena.
    fun stringField(json: String?, key: String): String? {
        if (json.isNullOrEmpty()) return null
        val needle = "\"$key\""
        var from = 0
        while (true) {
            val idx = json.indexOf(needle, from)
            if (idx < 0) return null
            var i = idx + needle.length
            i = skipSpaces(json, i)
            if (i < json.length && json[i] == ':') {
                i = skipSpaces(json, i + 1)
                if (i < json.length && json[i] == '"') {
                    return readString(json, i + 1)?.first
                }
                return null // el valor existe pero no es cadena
            }
            from = idx + 1 // clave contenida en otra; sigue buscando
        }
    }

    // Extrae el valor numérico entero de "key" (p. ej. expiresIn).
    fun intField(json: String?, key: String): Int? {
        if (json.isNullOrEmpty()) return null
        val needle = "\"$key\""
        var from = 0
        while (true) {
            val idx = json.indexOf(needle, from)
            if (idx < 0) return null
            var i = idx + needle.length
            i = skipSpaces(json, i)
            if (i < json.length && json[i] == ':') {
                i = skipSpaces(json, i + 1)
                val start = i
                while (i < json.length && (json[i].isDigit() || json[i] == '-')) i++
                if (i == start) return null
                return json.substring(start, i).toIntOrNull()
            }
            from = idx + 1
        }
    }

    private fun skipSpaces(s: String, start: Int): Int {
        var i = start
        while (i < s.length && s[i].isWhitespace()) i++
        return i
    }

    // Lee una cadena JSON desde el carácter posterior a la comilla de apertura.
    // Devuelve el valor ya escapado y la posición del cierre; null si no cierra.
    private fun readString(s: String, start: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var i = start
        while (i < s.length) {
            when (val c = s[i]) {
                '"' -> return sb.toString() to i
                '\\' -> {
                    if (i + 1 >= s.length) return null
                    when (val e = s[i + 1]) {
                        '"', '\\', '/' -> sb.append(e)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append(12.toChar())
                        'u' -> {
                            if (i + 5 >= s.length) return null
                            val hex = s.substring(i + 2, i + 6)
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            i += 4
                        }
                        else -> return null
                    }
                    i += 2
                }
                else -> {
                    sb.append(c)
                    i++
                }
            }
        }
        return null
    }

    private fun quote(raw: String): String {
        val sb = StringBuilder("\"")
        for (c in raw) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        return sb.append('"').toString()
    }
}
