package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.ui.screens.pedido.numeroMarcable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * DevSecOps H22 (2026-12-07) · Inyección de códigos MMI/USSD en el marcador (CWE-20).
 * El teléfono del repartidor viene del perfil de otro usuario: al marcador solo
 * debe llegar «+» inicial y dígitos.
 */
class SecurityMarcadorTest {

    @Test
    fun los_numeros_legitimos_se_conservan() {
        assertEquals("7711234567", numeroMarcable("7711234567"))
        assertEquals("+527711234567", numeroMarcable("+52 771 123 4567"))
        assertEquals("7711234567", numeroMarcable("(771) 123-4567"))
        assertEquals("+527711234567", numeroMarcable("  +52-771-123-4567  "))
    }

    @Test
    fun codigos_mmi_y_ussd_no_llegan_al_marcador() {
        listOf("*21*666 12345678#", "**21*12345678#", "#31#7711234567", "*#06#12345678",
            "12345678,,*21*666#", "7711234567;ext=*72", "tel:7711234567#frag").forEach { malicioso ->
            val r = numeroMarcable(malicioso)!!
            val permitido = Regex("""\+?[0-9]+""")
            assert(permitido.matches(r)) { "Con <$malicioso> llegó <$r>" }
        }
        assertEquals("2166612345678", numeroMarcable("*21*666 12345678#"))
    }

    @Test
    fun la_regla_de_minimo_ocho_digitos_no_cambia() {
        assertNull(numeroMarcable(null))
        assertNull(numeroMarcable(""))
        assertNull(numeroMarcable("1234567"))
        assertNull(numeroMarcable("+52 123"))
        assertNull(numeroMarcable("*#*#4636#*#*"))
        assertEquals("12345678", numeroMarcable("12345678"))
    }
}
