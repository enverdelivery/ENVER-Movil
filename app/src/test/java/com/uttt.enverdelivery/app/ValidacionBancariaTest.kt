package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.rescuer.ValidacionBancaria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionBancariaTest {

    // --- limpiarNombre ---
    @Test
    fun limpiar_nombre_quita_digitos_y_simbolos() {
        assertEquals("Ana Maria", ValidacionBancaria.limpiarNombre("Ana María".replace("í", "i")))
        assertEquals("Ana Maria Lopez", ValidacionBancaria.limpiarNombre("Ana  Maria   Lopez 99"))
    }

    @Test
    fun limpiar_nombre_trunca_al_tope() {
        val largo = "A".repeat(ValidacionBancaria.NOMBRE_MAX + 10)
        assertEquals(ValidacionBancaria.NOMBRE_MAX, ValidacionBancaria.limpiarNombre(largo).length)
    }

    // --- limpiarClabe ---
    @Test
    fun limpiar_clabe_solo_digitos_y_tope_18() {
        assertEquals("1234567890", ValidacionBancaria.limpiarClabe("12-345 67890"))
        assertEquals(ValidacionBancaria.CLABE_LONGITUD, ValidacionBancaria.limpiarClabe("9".repeat(30)).length)
    }

    // --- errorNombre ---
    @Test
    fun nombre_blanco_tiene_error() {
        assertNotNull(ValidacionBancaria.errorNombre(""))
        assertNotNull(ValidacionBancaria.errorNombre("   "))
    }

    @Test
    fun nombre_con_todo_letras_es_valido() {
        assertNull(ValidacionBancaria.errorNombre("Ana María López"))
        assertTrue(ValidacionBancaria.esNombreValido("Roberto"))
    }

    @Test
    fun nombre_largo_rechazado() {
        assertNotNull(ValidacionBancaria.errorNombre("A".repeat(ValidacionBancaria.NOMBRE_MAX + 1)))
    }

    // --- errorClabe ---
    @Test
    fun clabe_vacia_tiene_error() {
        assertNotNull(ValidacionBancaria.errorClabe(""))
    }

    @Test
    fun longitudes_10_y_16_son_validas_sin_checksum() {
        assertNull(ValidacionBancaria.errorClabe("1234567890"))
        assertNull(ValidacionBancaria.errorClabe("4152314323143214"))
        assertEquals("Cuenta", ValidacionBancaria.tipoDeCuenta("1234567890"))
        assertEquals("Tarjeta", ValidacionBancaria.tipoDeCuenta("4152314323143214"))
    }

    @Test
    fun longitudes_invalidas_rechazadas() {
        assertNotNull(ValidacionBancaria.errorClabe("123"))
        assertNotNull(ValidacionBancaria.errorClabe("123456789"))
        assertNotNull(ValidacionBancaria.errorClabe("12345678901234567")) // 17
        assertFalse(ValidacionBancaria.esCuentaValida("123"))
    }

    @Test
    fun clabe_18_con_checksum_valido_aceptada() {
        // 012180000118359713 → dígito verificador 3 (mod 10 SPEI)
        val clabe = "012180000118359713"
        assertNull(ValidacionBancaria.errorClabe(clabe))
        assertTrue(ValidacionBancaria.esCuentaValida(clabe))
        assertEquals("CLABE", ValidacionBancaria.tipoDeCuenta(clabe))
    }

    @Test
    fun clabe_18_con_checksum_invalido_rechazada() {
        val clabeMala = "012180000118359710" // verificador 0 ≠ 3
        assertNotNull(ValidacionBancaria.errorClabe(clabeMala))
        assertFalse(ValidacionBancaria.esCuentaValida(clabeMala))
    }

    // --- bancoDeClabe: sin catálogo aprobado → siempre null (honesto) ---
    @Test
    fun banco_de_clabe_siempre_null_sin_catalogo() {
        assertNull(ValidacionBancaria.bancoDeClabe("012180000118359713"))
        assertNull(ValidacionBancaria.bancoDeClabe("1234567890"))
    }
}
