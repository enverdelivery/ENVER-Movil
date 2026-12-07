package com.uttt.enverdelivery.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DevSecOps Fase 2 · Prueba de COMPORTAMIENTO de la supresión de logs en release
 * (MASVS-CODE / M7). Complementa a SecurityLogsTest, que analiza el código fuente.
 */
class RegistroDiagnosticoTest {

    private val emitidos = mutableListOf<Pair<String, String>>()
    private val sumidero: (String, String) -> Unit = { tag, msg -> emitidos += tag to msg }

    @Test
    fun deshabilitado_como_en_release_no_emite_nada() {
        val registro = registroDiagnostico("EnverAuth", habilitado = false, sumidero = sumidero)
        registro("op=login etapa=respuesta http=200 duracionMs=12")
        registro("op=logout etapa=envio fallo=IOException duracionMs=3")
        assertTrue("En release no debe emitirse ningún diagnóstico: $emitidos", emitidos.isEmpty())
    }

    @Test
    fun habilitado_como_en_debug_emite_el_mensaje_sin_modificar() {
        val registro = registroDiagnostico("EnverUsers", habilitado = true, sumidero = sumidero)
        registro("op=GET etapa=respuesta http=503 duracionMs=485")
        assertEquals(listOf("EnverUsers" to "op=GET etapa=respuesta http=503 duracionMs=485"), emitidos)
    }

    @Test
    fun cada_registro_conserva_su_propia_etiqueta() {
        registroDiagnostico("EnverAlta", true, sumidero)("a")
        registroDiagnostico("EnverFoto", true, sumidero)("b")
        assertEquals(listOf("EnverAlta" to "a", "EnverFoto" to "b"), emitidos)
    }

    @Test
    fun en_las_pruebas_debug_el_valor_por_defecto_sigue_el_build_config() {
        // La variante de pruebas unitarias es debug: BuildConfig.DEBUG = true.
        assertTrue(com.uttt.enverdelivery.app.BuildConfig.DEBUG)
    }
}
