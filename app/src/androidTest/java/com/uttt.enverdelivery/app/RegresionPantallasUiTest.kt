package com.uttt.enverdelivery.app

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uttt.enverdelivery.app.data.pedido.DatosBancarios
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.ui.screens.auth.LoginScreen
import com.uttt.enverdelivery.app.ui.screens.auth.RegisterScreen
import com.uttt.enverdelivery.app.ui.screens.pedido.PagoScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DevSecOps (2026-12-07) · Regresión de pantallas en DISPOSITIVO sin Backend ni cuentas.
 * Ninguna prueba llega a la red: el login solo se pulsa con datos que la validación
 * local rechaza. La prueba de la CLABE restaura el portapapeles previo del usuario.
 */
@RunWith(AndroidJUnit4::class)
class RegresionPantallasUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val pedido = PedidoSolicitante(
        id = "pedido-prueba", idUsuario = "usuario-prueba", categoria = "Papelería",
        titulo = "Cuaderno", tarifa = "25", nombreRepartidor = "Ana Prueba"
    )
    private val clabe = "012345678901234567" // ficticia

    @Test
    fun login_valida_localmente_sin_llamar_a_la_red() {
        var navego = false
        compose.setContent { LoginScreen(onLoginClick = { _, _ -> navego = true }) }
        compose.onNodeWithText("Iniciar Sesión en ENVER").performClick()
        compose.onNodeWithText("Escribe un correo electrónico válido.").assertIsDisplayed()
        compose.onNodeWithText("tu.matricula@uttt.edu.mx").performTextInput("qa.prueba@uttt.edu.mx")
        compose.onNodeWithText("Iniciar Sesión en ENVER").performClick()
        compose.onNodeWithText("Escribe tu contraseña.").assertIsDisplayed()
        assertFalse("Sin credenciales válidas no se navega", navego)
    }

    @Test
    fun registro_muestra_el_paso_1_y_el_aviso_de_privacidad() {
        compose.setContent { RegisterScreen() }
        listOf("Paso 1 de 2 · Datos Básicos", "Registro de Estudiante", "Nombre completo", "Correo institucional")
            .forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("🌐 Consultar Aviso de Privacidad Estudiantil").performScrollTo().assertExists()
    }

    @Test
    fun pago_sin_clabe_no_ofrece_copiar() {
        compose.setContent { PagoScreen(pedido = pedido, datos = null, esDemo = true, onAtras = {}) }
        compose.onNodeWithText("Pago al Repartidor").assertExists()
        compose.onNodeWithText("Los datos de transferencia no están disponibles aún.").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Copiar CLABE").assertDoesNotExist()
        compose.onNodeWithContentDescription("Copiar concepto").assertExists() // el concepto sí se puede copiar
    }

    @Test
    fun pago_copia_la_clabe_marcada_como_sensible_y_restaura_el_portapapeles() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            PagoScreen(pedido = pedido, datos = DatosBancarios(titular = "Ana Prueba", clabe = clabe), esDemo = true, onAtras = {})
        }
        compose.onNodeWithText("012 345 678 901 234 567").performScrollTo().assertIsDisplayed()
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val previo = compose.runOnIdle { cm.primaryClip }
        try {
            compose.onNodeWithContentDescription("Copiar CLABE").performClick()
            compose.onNodeWithText("Copiado").assertExists()
            val clip = compose.runOnIdle { cm.primaryClip }!!
            assertEquals(clabe, clip.getItemAt(0).text.toString())
            assertEquals("CLABE", clip.description.label.toString())
            val sensible = clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) ?: false
            assertEquals(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU, sensible)
        } finally {
            compose.runOnIdle {
                if (previo != null) cm.setPrimaryClip(previo) else if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip()
            }
        }
    }
}
