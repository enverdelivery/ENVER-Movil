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

    // Extrae el valor booleano de "key" (true/false). Devuelve null si no
    // existe, no es booleano o es JSON null (p. ej. rescuerEnabled).
    fun boolField(json: String?, key: String): Boolean? {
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
                return when {
                    json.startsWith("true", i) &&
                        finDeValor(json, i + 4) -> true
                    json.startsWith("false", i) &&
                        finDeValor(json, i + 5) -> false
                    else -> null
                }
            }
            from = idx + 1
        }
    }

    // Extrae el valor crudo de "key" como texto: cadena ya unescaped,
    // número o true/false. Devuelve null si la clave no existe o su valor
    // es JSON null. Para campos de tipo no fijo en el contrato (p. ej.
    // rating, rescuerLevel): nunca inventa un valor ausente.
    fun rawField(json: String?, key: String): String? {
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
                if (i >= json.length) return null
                if (json[i] == 'n') return null // null
                if (json[i] == '"') return readString(json, i + 1)?.first
                val start = i
                while (
                    i < json.length &&
                    json[i] != ',' && json[i] != '}' && json[i] != ']' &&
                    !json[i].isWhitespace()
                ) i++
                if (i == start) return null
                return json.substring(start, i)
            }
            from = idx + 1
        }
    }

    // Extrae cada objeto de un array JSON de objetos "key":[{...},...].
    // Devuelve la lista de objetos crudos (sin los corchetes). Si la clave
    // no existe o el valor no es un array, devuelve lista vacía (nunca null
    // inventado). Respeta cadenas y anidamiento al buscar el cierre.
    fun objectArrayField(json: String?, key: String): List<String> {
        if (json.isNullOrEmpty()) return emptyList()
        val needle = "\"$key\""
        var from = 0
        while (true) {
            val idx = json.indexOf(needle, from)
            if (idx < 0) return emptyList()
            var i = idx + needle.length
            i = skipSpaces(json, i)
            if (i < json.length && json[i] == ':') {
                i = skipSpaces(json, i + 1)
                if (i >= json.length || json[i] != '[') return emptyList()
                return leerObjetosDeArray(json, i + 1)
            }
            from = idx + 1
        }
    }

    // Extrae un objeto anidado "key":{...} como texto crudo (para parsear
    // sub-objetos como location). null si no existe o no es objeto.
    fun rawObjectField(json: String?, key: String): String? {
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
                if (i >= json.length || json[i] != '{') return null
                return leerObjeto(json, i)
            }
            from = idx + 1
        }
    }

    // Extrae valor numérico decimal de "key" (p. ej. lat/lng). null si
    // ausente, no numérico o JSON null.
    fun doubleField(json: String?, key: String): Double? {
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
                while (i < json.length && (
                    json[i].isDigit() || json[i] == '-' ||
                        json[i] == '+' || json[i] == '.' ||
                        json[i] == 'e' || json[i] == 'E'
                    )
                ) i++
                if (i == start) return null
                return json.substring(start, i).toDoubleOrNull()
            }
            from = idx + 1
        }
    }

    // true si la posición i marca el fin de un valor escalar (fin de cadena,
    // delimitador o espacio): evita confundir "truexyz" con true.
    private fun finDeValor(s: String, i: Int): Boolean =
        i >= s.length || s[i] == ',' || s[i] == '}' || s[i] == ']' ||
            s[i].isWhitespace()

    // Lee objetos de un array abierto en `start` (posición posterior a '[')
    // hasta el ']' de cierre. Devuelve cada objeto crudo incluyendo llaves.
    private fun leerObjetosDeArray(s: String, start: Int): List<String> {
        val objetos = mutableListOf<String>()
        var i = start
        while (i < s.length) {
            while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
            if (i >= s.length || s[i] == ']') return objetos
            if (s[i] != '{') return objetos // array de escalares: no soportado
            val fin = indiceCierre(s, i, '{', '}') ?: return objetos
            objetos.add(s.substring(i, fin + 1))
            i = fin + 1
        }
        return objetos
    }

    // Lee un objeto que abre en `open` hasta su '}' correspondiente.
    private fun leerObjeto(s: String, open: Int): String? {
        val fin = indiceCierre(s, open, '{', '}') ?: return null
        return s.substring(open, fin + 1)
    }

    // Posición del delimitador de cierre emparejado, ignorando cadenas y
    // escapes. open apunta a '{' o '['; devuelve índice de '}' o ']'.
    private fun indiceCierre(s: String, open: Int, abre: Char, cierra: Char): Int? {
        var nivel = 0
        var i = open
        var enCadena = false
        var escapar = false
        while (i < s.length) {
            val c = s[i]
            if (enCadena) {
                when {
                    escapar -> escapar = false
                    c == '\\' -> escapar = true
                    c == '"' -> enCadena = false
                }
            } else when (c) {
                '"' -> enCadena = true
                abre -> nivel++
                cierra -> {
                    nivel--
                    if (nivel == 0) return i
                }
            }
            i++
        }
        return null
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
