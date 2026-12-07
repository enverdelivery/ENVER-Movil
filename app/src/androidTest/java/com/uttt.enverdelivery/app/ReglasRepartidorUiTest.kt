package com.uttt.enverdelivery.app

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.uttt.enverdelivery.app.data.rescuer.ReglaRepartidor
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import com.uttt.enverdelivery.app.ui.screens.rescuer.RescuerRulesScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Requiere dispositivo o emulador. No abre red ni usa cuentas. */
@RunWith(AndroidJUnit4::class)
class ReglasRepartidorUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun el_paso_1_muestra_la_fuente_de_reglas_y_exige_la_casilla() {
        compose.setContent { RescuerRulesScreen(onAtras = {}, onAceptar = {}, onNoAceptar = {}) }
        val textos = listOf(RescuerReglas.TITULO, RescuerReglas.INTRO, RescuerReglas.TEXTO_ACEPTACION) +
            ReglaRepartidor.entries.flatMap { listOf(it.titulo, it.descripcion, it.etiqueta) }
        textos.forEach { compose.onNodeWithText(it).performScrollTo().assertExists() }
        compose.onNodeWithText("Comenzar").assertIsNotEnabled()
    }
}
