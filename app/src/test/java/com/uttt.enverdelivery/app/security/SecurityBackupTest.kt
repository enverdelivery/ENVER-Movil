package com.uttt.enverdelivery.app.security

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

    private val prefsSensibles = listOf("enver_session_secure", "enver_rescuer_secure")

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
