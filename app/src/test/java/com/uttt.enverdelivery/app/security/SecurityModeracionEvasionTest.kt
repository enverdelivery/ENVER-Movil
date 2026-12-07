package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DevSecOps Fase 3 · Riesgo: evasión del filtro de texto (MASVS-CODE / OWASP A03-A04).
 * Unicode permite escribir el mismo término con caracteres que la vista no distingue
 * (homoglifos cirílicos/griegos, ancho completo, caracteres invisibles). La moderación
 * es solo de cliente (el Backend no modera texto), pero no debe poder saltarse con un
 * teclado normal. Los falsos positivos legítimos de ModeracionTextoTest se conservan.
 */
class SecurityModeracionEvasionTest {
    private fun malo(s: String) = assertFalse("debía rechazar: $s (${s.map { "U+%04X".format(it.code) }})", ModeracionTexto.esAceptable(s))
    private fun bueno(s: String) = assertTrue("debía aceptar: $s", ModeracionTexto.esAceptable(s))

    @Test
    fun rechaza_caracteres_invisibles_intercalados() {
        malo("pu​to")          // ZERO WIDTH SPACE
        malo("pen‍de‌jo") // ZERO WIDTH JOINER / NON-JOINER
        malo("idi⁠ota")        // WORD JOINER
        malo("ve­rga")         // SOFT HYPHEN
    }

    @Test
    fun rechaza_ancho_completo_y_variantes_de_compatibilidad() {
        malo("ｐｕｔｏ")             // ｐｕｔｏ (ancho completo)
        malo("ＩＤＩＯＴＡ") // ＩＤＩＯＴＡ
        malo("𝐩𝐮𝐭𝐨") // 𝐩𝐮𝐭𝐨 (alfanumérico matemático)
    }

    @Test
    fun rechaza_homoglifos_cirilicos_y_griegos() {
        malo("рuto")       // р cirílica + uto
        malo("реne") // ре cirílicas + ne
        malo("idiоta")    // о cirílica
        malo("сulero")    // с cirílica
        malo("οjete")     // ο griega
    }

    @Test
    fun rechaza_combinaciones_de_tecnicas() {
        malo("ｐ у т о") // ｐ у т о con letras sueltas (у/т cirílicas)
        malo("Eres un id​iоta")
    }

    @Test
    fun la_normalizacion_no_introduce_falsos_positivos() {
        listOf(
            "Cuaderno profesional rayado", "Computadora portátil", "Penélope pide una calculadora",
            "Pto. de entrega: biblioteca", "Impresión de 10 páginas", "Cable USB-C de 1 metro",
            "Ｃｕａｄｅｒｎｏ ｒａｙａｄｏ", // ancho completo legítimo
            "Café ﬁno en el ediﬁcio 4",   // ligaduras ﬁ
            "Aula 2³ del edificio",        // superíndice
            "Привет, нужна тетрадь",       // texto cirílico legítimo
            "Ευχαριστώ πολύ"               // texto griego legítimo
        ).forEach(::bueno)
    }
}
