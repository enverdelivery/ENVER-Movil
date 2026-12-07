package com.uttt.enverdelivery.app.data.moderacion

import java.text.Normalizer

/**
 * Validación LOCAL y complementaria de texto (retroalimentación inmediata). NO sustituye la
 * validación del Backend: el contrato vigente (C2) no documenta ningún servicio de moderación de
 * texto, así que la protección autoritativa sigue pendiente de Backend.
 *
 * Trabaja por PALABRAS completas (no por subcadenas) para no bloquear términos legítimos
 * («pendiente», «computadora», «Scunthorpe»…). Detecta: mayúsculas, acentos, sustituciones de
 * letras (p3ne, put0, @), separadores entre letras (p.u.t.o, p u t o), letras repetidas
 * (puuuto), abreviaciones habituales (pne, ttas, pdjo, pto, hdp) e insultos en inglés.
 */
object ModeracionTexto {
    sealed interface Resultado {
        data object Aceptado : Resultado
        data class Rechazado(val mensaje: String) : Resultado
    }

    const val MENSAJE = "Tu texto contiene lenguaje no permitido. Escríbelo de forma respetuosa y vuelve a intentarlo."

    /** Raíces ya normalizadas (minúsculas, sin acentos, letras repetidas colapsadas a una). */
    private val PROHIBIDAS: Set<String> = setOf(
        "puto", "putos", "puta", "putas", "putita", "putito", "putazo", "putada",
        "pito", "pitos", "pendejo", "pendeja", "pendejos", "pendejas", "pendejada", "pendejadas",
        "pene", "penes", "vagina", "vaginas", "tetas", "tetota", "tetotas", "tetona", "tetonas",
        "idiota", "idiotas", "imbecil", "imbeciles", "estupido", "estupida", "estupidos", "estupidas",
        "verga", "vergas", "chingar", "chingada", "chingado", "chingadera", "chingatumadre", "chingon", "chingones",
        "cabron", "cabrona", "cabrones", "culero", "culera", "culeros", "culo", "culos", "ojete", "ojetes",
        "mierda", "mierdas", "marica", "maricon", "maricones", "joto", "zorra", "zorras",
        "cojones", "nalgas", "pija", "pijas", "huevon", "huevona", "panocha", "panochas",
        "pinche", "pinches", "pelotudo", "boludo", "gilipollas", "jodete", "jodido",
        "fuck", "fucking", "fucker", "shit", "bitch", "bitches", "pussy", "asshole", "cunt",
        "porno", "porn", "nudes",
        // abreviaciones/variantes habituales
        "pne", "ttas", "tta", "pdjo", "pdja", "pto", "ptos", "pta", "ptas", "vrg", "hdp", "hdpt", "ptm", "ctm",
        "vgna"
    ).map { colapsar(it) }.toSet()

    /** Abreviaciones que son legítimas en cierto contexto: «pto. de entrega» (punto). */
    private val AMBIGUAS = setOf("pto", "ptos", "pta")
    private val SIGUIENTES_LEGITIMOS = setOf("de", "del", "entrega", "encuentro", "referencia", "recoleccion", "recogida", "baja", "alta")

    private val MARCAS = Regex("""\p{Mn}+""")
    private val SEPARADORES = Regex("""[\s,;:()\[\]{}"'/\\|<>*+=~^_¿?¡«»…-]+""")
    private val LETRAS_CON_PUNTOS = Regex("""^(?:[\p{L}0-9@${'$'}!][.]){2,}[\p{L}0-9@${'$'}!]${'$'}""")

    private val SUSTITUCIONES = mapOf(
        '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't', '8' to 'b',
        '@' to 'a', '$' to 's', '!' to 'i', '€' to 'e', '¡' to 'i'
    )

    fun revisar(texto: String?): Resultado {
        if (texto.isNullOrBlank()) return Resultado.Aceptado
        return if (contieneProhibido(texto)) Resultado.Rechazado(MENSAJE) else Resultado.Aceptado
    }

    fun esAceptable(texto: String?): Boolean = revisar(texto) is Resultado.Aceptado

    /** Mensaje de error para un campo o null si es aceptable (uso directo en formularios). */
    fun error(texto: String?): String? = (revisar(texto) as? Resultado.Rechazado)?.mensaje

    internal fun contieneProhibido(texto: String): Boolean {
        val tokens = tokenizar(texto)
        for ((i, t) in tokens.withIndex()) {
            if (t in PROHIBIDAS) {
                if (t in AMBIGUAS && tokens.getOrNull(i + 1) in SIGUIENTES_LEGITIMOS) continue
                return true
            }
        }
        return false
    }

    /** Une secuencias de letras sueltas separadas («p u t o», «p.u.t.o») y normaliza cada palabra. */
    internal fun tokenizar(texto: String): List<String> {
        // DevSecOps Fase 3 (2026-12-07, hallazgo H20): NFKC antes de todo convierte
        // ancho completo («ｐｕｔｏ»), alfanuméricos matemáticos («𝐩𝐮𝐭𝐨») y ligaduras
        // a su forma básica; sin esto evadían el filtro. La lista PROHIBIDAS no cambia.
        val compatible = Normalizer.normalize(texto, Normalizer.Form.NFKC)
        val sinAcentos = Normalizer.normalize(compatible.lowercase(), Normalizer.Form.NFD)
            .replace(MARCAS, "")
        val crudas = sinAcentos.split(SEPARADORES).filter { it.isNotEmpty() }
        // Separadores internos: «p.u.t.o» → «puto». Los puntos finales se ignoran.
        val limpias = crudas.map { c ->
            val sinPuntos = c.trim('.', '!')
            if (LETRAS_CON_PUNTOS.matches(sinPuntos)) sinPuntos.replace(".", "") else sinPuntos
        }.filter { it.isNotEmpty() }
        val unidas = mutableListOf<String>()
        var i = 0
        while (i < limpias.size) {
            if (limpias[i].length == 1 && limpias[i][0].isLetterOrDigit()) {
                var j = i
                val sb = StringBuilder()
                while (j < limpias.size && limpias[j].length == 1 && limpias[j][0].isLetterOrDigit()) { sb.append(limpias[j]); j++ }
                if (sb.length >= 3) { unidas += normalizarPalabra(sb.toString()); i = j; continue }
            }
            unidas += normalizarPalabra(limpias[i])
            i++
        }
        return unidas
    }

    /**
     * Homoglifos (H20): letras cirílicas/griegas que se ven o se leen como latinas
     * («рuto» con р cirílica). Solo se aplican al comparar; el texto del usuario no
     * se modifica. Un texto cirílico/griego legítimo no forma palabras de la lista.
     */
    private val HOMOGLIFOS = mapOf(
        // cirílico
        'а' to 'a', 'в' to 'b', 'е' to 'e', 'ё' to 'e', 'і' to 'i', 'ј' to 'j', 'к' to 'k',
        'м' to 'm', 'н' to 'h', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'т' to 't', 'у' to 'u',
        'х' to 'x', 'ѕ' to 's', 'һ' to 'h', 'ԁ' to 'd', 'ӏ' to 'l', 'ԛ' to 'q', 'ԝ' to 'w',
        // griego
        'α' to 'a', 'β' to 'b', 'ε' to 'e', 'η' to 'n', 'ι' to 'i', 'κ' to 'k', 'ν' to 'v',
        'ο' to 'o', 'ρ' to 'p', 'τ' to 't', 'υ' to 'u', 'χ' to 'x', 'ω' to 'w'
    )

    private fun normalizarPalabra(p: String): String {
        val sust = buildString { for (c in p) append(HOMOGLIFOS[c] ?: SUSTITUCIONES[c] ?: c) }
        val soloLetras = sust.filter { it.isLetter() || it == 'ñ' }
        return colapsar(soloLetras)
    }

    private fun colapsar(s: String): String {
        val sb = StringBuilder()
        for (c in s) if (sb.isEmpty() || sb.last() != c) sb.append(c)
        return sb.toString()
    }
}
