package com.uttt.enverdelivery.app.security

import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uttt.enverdelivery.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DevSecOps Fase 4 · MainActivity está exportada (LAUNCHER): cualquier app puede abrirla
 * con extras arbitrarios (MASVS-PLATFORM / M1). Con identificadores manipulados la
 * actividad debe seguir viva y no abrir ningún pedido. Solo se usan formatos NO válidos,
 * así que no se consulta ningún pedido real del Backend.
 */
@RunWith(AndroidJUnit4::class)
class DeepLinkDispositivoTest {

    private val maliciosos = listOf(
        "../../shared_prefs/enver_session_secure", "' OR 1=1 --", "<script>alert(1)</script>",
        "00000000-0000-0000-0000-00000000000G", "x".repeat(100_000), "", "\u0000‮"
    )

    @Test
    fun extras_manipulados_no_cierran_ni_desvian_la_app() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        maliciosos.forEach { id ->
            val intent = Intent(ctx, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ORDER_ID, id)
                .putExtra(MainActivity.EXTRA_PUSH_ROLE, "admin\"; DROP TABLE")
            ActivityScenario.launch<MainActivity>(intent).use { escenario ->
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                assertEquals("La app debe seguir abierta con <${id.take(40)}>",
                    Lifecycle.State.RESUMED, escenario.state)
            }
        }
    }
}
