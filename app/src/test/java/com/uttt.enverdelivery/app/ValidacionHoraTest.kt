package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.ui.screens.createorder.ValidacionHora
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionHoraTest {

    // --- Formato 24 h HH:mm ---
    @Test
    fun formatoValido_acepta_00_00_a_23_59() {
        assertTrue(ValidacionHora.formatoValido("00:00"))
        assertTrue(ValidacionHora.formatoValido("14:30"))
        assertTrue(ValidacionHora.formatoValido("23:59"))
    }

    @Test
    fun formatoValido_rechaza_horas_imposibles_y_formatos() {
        assertFalse(ValidacionHora.formatoValido("25:70"))
        assertFalse(ValidacionHora.formatoValido("24:00"))
        assertFalse(ValidacionHora.formatoValido("12:60"))
        assertFalse(ValidacionHora.formatoValido("7:30"))
        assertFalse(ValidacionHora.formatoValido("14:3"))
        assertFalse(ValidacionHora.formatoValido("ab:cd"))
        assertFalse(ValidacionHora.formatoValido(""))
        assertFalse(ValidacionHora.formatoValido("1430"))
    }

    // --- Futura respecto a la hora local (actual inyectada: determinista) ---
    @Test
    fun esFutura_requiere_posterior_a_ahora() {
        assertTrue(ValidacionHora.esFutura("14:01", 14, 0))
        assertTrue(ValidacionHora.esFutura("15:00", 14, 0))
        assertFalse(ValidacionHora.esFutura("14:00", 14, 0))
        assertFalse(ValidacionHora.esFutura("13:59", 14, 0))
        assertFalse(ValidacionHora.esFutura("09:30", 14, 0))
    }

    @Test
    fun esFutura_rechaza_formato_invalido() {
        assertFalse(ValidacionHora.esFutura("25:70", 14, 0))
        assertFalse(ValidacionHora.esFutura("xx:xx", 14, 0))
    }
}
