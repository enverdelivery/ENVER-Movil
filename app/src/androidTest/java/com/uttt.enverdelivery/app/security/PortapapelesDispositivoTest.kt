package com.uttt.enverdelivery.app.security

import android.content.ClipDescription
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.uttt.enverdelivery.app.data.seguridad.PortapapelesSensible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DevSecOps (2026-12-07) · CLABE copiada como dato sensible en Android 13+.
 * Solo construye el ClipData: NO escribe en el portapapeles del usuario del teléfono.
 */
@RunWith(AndroidJUnit4::class)
class PortapapelesDispositivoTest {

    private val clabe = "000000000000000000" // ficticia

    @Test
    fun la_clabe_conserva_el_texto_y_se_marca_sensible_solo_en_android_13_o_superior() {
        val clip = PortapapelesSensible.clip("CLABE", clabe)
        assertEquals(clabe, clip.getItemAt(0).text.toString())
        assertEquals("CLABE", clip.description.label.toString())
        assertTrue(clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN))
        val sensible = clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) ?: false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertTrue("En API ${Build.VERSION.SDK_INT} debe ir marcado como sensible", sensible)
        } else {
            assertFalse("En API < 33 no se añade la marca", sensible)
        }
    }
}
