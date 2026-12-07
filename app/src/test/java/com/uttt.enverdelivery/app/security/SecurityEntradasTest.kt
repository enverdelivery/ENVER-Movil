package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.rescuer.ValidacionBancaria
import com.uttt.enverdelivery.app.ui.screens.auth.ValidacionEntrada
import com.uttt.enverdelivery.app.ui.screens.createorder.ValidacionTarifa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C3 · Riesgo: entradas sin límite (OWASP A03/A07).
 * Verifica topes y sanitización reales de auth, tarifa y datos bancarios.
 */
class SecurityEntradasTest {

    @Test
    fun password_requiere_minimo_12() {
        assertFalse(ValidacionEntrada.esPasswordSegura("corta12"))
        assertFalse(ValidacionEntrada.esPasswordSegura("12345678901"))
        assertTrue(ValidacionEntrada.esPasswordSegura("123456789012"))
    }

    @Test
    fun email_institucional_solo_dominio_exacto() {
        assertTrue(ValidacionEntrada.esEmailInstitucional("alumno@uttt.edu.mx"))
        assertFalse(ValidacionEntrada.esEmailInstitucional("alumno@uttt.edu.mx.evil.com"))
        assertFalse(ValidacionEntrada.esEmailInstitucional("alumno@gmail.com"))
        assertFalse(ValidacionEntrada.esEmailInstitucional("sin@uttt"))
    }

    @Test
    fun telefono_exactamente_10_digitos() {
        assertTrue(ValidacionEntrada.esTelefonoValido("5512345678"))
        assertFalse(ValidacionEntrada.esTelefonoValido("551234567"))
        assertFalse(ValidacionEntrada.esTelefonoValido("55123456789"))
        assertFalse(ValidacionEntrada.esTelefonoValido("55abcdefgh"))
    }

    @Test
    fun tarifa_sanitiza_inyeccion_de_caracteres() {
        assertEquals("1234", ValidacionTarifa.sanitize("12ab3c4<script>"))
        assertEquals("99999.99", ValidacionTarifa.sanitize("999999.999999"))
        assertEquals("", ValidacionTarifa.sanitize("abc; DROP TABLE"))
        // Segundo punto decimal se descarta; los dígitos siguen como decimales.
        assertEquals("12.59", ValidacionTarifa.sanitize("12.5.9"))
    }

    @Test
    fun tarifa_rango_y_maximo() {
        assertTrue(ValidacionTarifa.esValida("50"))
        assertTrue(ValidacionTarifa.esValida("99999.99"))
        assertFalse(ValidacionTarifa.esValida("100000"))
        assertFalse(ValidacionTarifa.esValida("0"))
        assertFalse(ValidacionTarifa.esValida("abc"))
    }

    @Test
    fun nombre_bancario_tope_40_y_sin_digitos() {
        assertEquals(40, ValidacionBancaria.limpiarNombre("A".repeat(80)).length)
        assertTrue(ValidacionBancaria.limpiarNombre("Ana 123").none { it.isDigit() })
    }

    @Test
    fun cuenta_bancaria_solo_digitos_tope_18() {
        assertEquals("123456789012345678", ValidacionBancaria.limpiarClabe("12ab34 56-78 90123456789012"))
        assertTrue(ValidacionBancaria.limpiarClabe("abcdefghij").isEmpty())
    }

    @Test
    fun longitudes_bancarias_invalidas_rechazadas() {
        assertTrue(ValidacionBancaria.errorClabe("12345") != null)
        assertTrue(ValidacionBancaria.errorClabe("") != null)
        assertTrue(ValidacionBancaria.errorClabe("012180000118359710") != null) // checksum
    }
}
