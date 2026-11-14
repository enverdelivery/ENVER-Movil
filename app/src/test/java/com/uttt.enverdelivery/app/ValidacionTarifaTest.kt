package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.ui.screens.createorder.ValidacionTarifa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionTarifaTest {

    // --- Entrada (sanitize): dígitos, un punto, 5 enteros, 2 decimales ---
    @Test
    fun sanitize_acepta_formatos_validos() {
        assertEquals("0", ValidacionTarifa.sanitize("0"))
        assertEquals("15", ValidacionTarifa.sanitize("15"))
        assertEquals("125.5", ValidacionTarifa.sanitize("125.5"))
        assertEquals("125.50", ValidacionTarifa.sanitize("125.50"))
        assertEquals("99999", ValidacionTarifa.sanitize("99999"))
        assertEquals("99999.99", ValidacionTarifa.sanitize("99999.99"))
    }

    @Test
    fun sanitize_corta_5_digitos_enteros() {
        // Trunca por caracteres (nunca cambia el importe silenciosamente);
        // el límite de valor 99999.99 lo aplica esValida antes de continuar.
        assertEquals("10000", ValidacionTarifa.sanitize("100000"))
        assertEquals("12345", ValidacionTarifa.sanitize("123456789"))
    }

    @Test
    fun sanitize_corta_2_decimales() {
        assertEquals("99999.99", ValidacionTarifa.sanitize("99999.999"))
        assertEquals("12.34", ValidacionTarifa.sanitize("12.345"))
    }

    @Test
    fun sanitize_descarta_letras_simbolos_y_negativos() {
        assertEquals("125", ValidacionTarifa.sanitize("12a5"))
        assertEquals("125", ValidacionTarifa.sanitize("12$5"))
        assertEquals("125", ValidacionTarifa.sanitize("-125"))
        // La coma se descarta como carácter; los dígitos posteriores sí se añaden
        assertEquals("1255", ValidacionTarifa.sanitize("125,5"))
    }

    @Test
    fun sanitize_permite_un_solo_punto() {
        // El segundo punto se ignora; los dígitos posteriores cuentan como decimales
        assertEquals("12.56", ValidacionTarifa.sanitize("12.5.6"))
        // Un punto inicial (campo aún vacío) no se introduce
        assertEquals("", ValidacionTarifa.sanitize("."))
    }

    @Test
    fun sanitize_mantiene_editable_al_borrar() {
        // Borrar el punto deja solo dígitos (se cortan a 5 enteros)
        assertEquals("99999", ValidacionTarifa.sanitize("999999"))
        // Borrar los decimales deja el punto final: el valor queda inválido
        // ("125.") y esValida impide avanzar hasta completar el formato
        assertEquals("125.", ValidacionTarifa.sanitize("125."))
        assertFalse(ValidacionTarifa.esValida("125."))
    }

    // --- Validación previa a continuar ---
    @Test
    fun esValida_acepta_importes_dentro_del_rango() {
        assertTrue(ValidacionTarifa.esValida("15"))
        assertTrue(ValidacionTarifa.esValida("125.5"))
        assertTrue(ValidacionTarifa.esValida("125.50"))
        assertTrue(ValidacionTarifa.esValida("99999"))
        assertTrue(ValidacionTarifa.esValida("99999.99"))
        assertTrue(ValidacionTarifa.esValida("0.01"))
    }

    @Test
    fun esValida_rechaza_fuera_de_rango_o_formato() {
        assertFalse(ValidacionTarifa.esValida("100000"))
        assertFalse(ValidacionTarifa.esValida("99999.999"))
        assertFalse(ValidacionTarifa.esValida("12.345"))
        assertFalse(ValidacionTarifa.esValida("-5"))
        assertFalse(ValidacionTarifa.esValida("0"))
        assertFalse(ValidacionTarifa.esValida("0.0"))
        assertFalse(ValidacionTarifa.esValida("0.00"))
        assertFalse(ValidacionTarifa.esValida(""))
        assertFalse(ValidacionTarifa.esValida("abc"))
        assertFalse(ValidacionTarifa.esValida("12a"))
    }
}
