package com.uttt.enverdelivery.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C4 · Riesgo: extracción de datos sensibles por backup
 * (OWASP M2/A05). Verifica que los XML de reglas excluyen las prefs de
 * sesión y repartidor en ambos esquemas (API ≤30 fullBackupContent y
 * API 31+ dataExtractionRules).
 * Limitación declarada: la ejecución real de BackupManager requiere
 * dispositivo/emulador (pendiente con connectedAndroidTest).
 */
class SecurityBackupTest {

    // H21 (2026-12-07): se añade el token FCM; el resto de datos se sigue respaldando.
    private val prefsSensibles = listOf("enver_session_secure", "enver_rescuer_secure", "enver_fcm_token")
    private val excludeRegex = Regex("""<exclude\s+domain="([^"]+)"\s+path="([^"]+)"\s*/>""")
    private fun sinComentarios(xml: String) = xml.replace(Regex("""<!--[\s\S]*?-->"""), "")

    @Test
    fun backup_rules_excluye_prefs_sensibles() {
        val xml = SecurityTestSupport.xmlFile("backup_rules.xml").readText()
        assertTrue(xml.contains("<full-backup-content>"))
        for (pref in prefsSensibles) {
            assertTrue("Falta exclude de $pref en backup_rules.xml", xml.contains(pref))
            assertTrue(xml.contains("<exclude domain=\"sharedpref\" path=\"$pref.xml\" />"))
        }
    }

    @Test
    fun data_extraction_rules_excluye_prefs_sensibles_en_cloud_y_transfer() {
        val xml = SecurityTestSupport.xmlFile("data_extraction_rules.xml").readText()
        assertTrue(xml.contains("<cloud-backup>"))
        assertTrue(xml.contains("<device-transfer>"))
        for (pref in prefsSensibles) {
            assertTrue("Falta exclude de $pref en data_extraction_rules.xml", xml.contains(pref))
        }
        // Dos excludes por pref (cloud + transfer).
        for (pref in prefsSensibles) {
            val ocurrencias = xml.split("path=\"$pref.xml\"").size - 1
            assertTrue("$pref debe excluirse en cloud y transfer (2); hay $ocurrencias", ocurrencias == 2)
        }
    }

    @Test
    fun las_exclusiones_son_exactamente_las_prefs_sensibles_y_no_hay_includes() {
        // Un <include> limitaría el respaldo a lo incluido y una exclusión de más dejaría
        // fuera datos del usuario: ambas cosas alterarían el respaldo del resto de datos.
        val esperadas = prefsSensibles.map { "sharedpref:$it.xml" }.toSet()
        val backup = sinComentarios(SecurityTestSupport.xmlFile("backup_rules.xml").readText())
        assertEquals(esperadas, excludeRegex.findAll(backup).map { "${it.groupValues[1]}:${it.groupValues[2]}" }.toSet())
        assertFalse(backup.contains("<include"))
        val extraccion = sinComentarios(SecurityTestSupport.xmlFile("data_extraction_rules.xml").readText())
        assertFalse(extraccion.contains("<include"))
        for (seccion in listOf("cloud-backup", "device-transfer")) {
            val cuerpo = Regex("""<$seccion[^>]*>([\s\S]*?)</$seccion>""").find(extraccion)!!.groupValues[1]
            assertEquals("Exclusiones en $seccion", esperadas,
                excludeRegex.findAll(cuerpo).map { "${it.groupValues[1]}:${it.groupValues[2]}" }.toSet())
        }
    }

    @Test
    fun el_nombre_del_archivo_del_token_fcm_coincide_con_la_regla() {
        val fuente = java.io.File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/data/push/FcmTokenStore.kt").readText()
        assertTrue("FcmTokenStore cambió de archivo: actualiza las reglas de respaldo",
            fuente.contains("PREFS = \"enver_fcm_token\""))
    }

    @Test
    fun manifest_referencia_ambas_reglas_y_nsc() {
        val manifest = SecurityTestSupport.srcMain.let { java.io.File(it, "AndroidManifest.xml") }.readText()
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        assertTrue(manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\""))
    }

    @Test
    fun nsc_deniega_cleartext() {
        val nsc = SecurityTestSupport.xmlFile("network_security_config.xml").readText()
        assertTrue(nsc.contains("cleartextTrafficPermitted=\"false\""))
        assertTrue(nsc.contains("<base-config"))
    }
}
