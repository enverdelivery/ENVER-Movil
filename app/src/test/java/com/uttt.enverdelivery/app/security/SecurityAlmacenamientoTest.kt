package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.InMemoryRescuerStateStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * FT-09 T-C2 · Riesgos: almacenamiento cifrado y datos bancarios.
 * Verificación posible en JVM: doble del store + inspección de las fuentes de
 * KeystoreRescuerStore/KeystoreTokenStorage (sin Android aquí). Lo que exige
 * dispositivo (Keystore real, BackupManager) queda como pendiente declarado.
 */
class SecurityAlmacenamientoTest {

    private val clabeDePrueba = "012180000118359713"

    @Test
    fun estado_bancario_roundtrip_por_cuenta() {
        val store = InMemoryRescuerStateStore()
        val estado = EstadoPerfilRepartidor(
            activado = true,
            enGuardia = true,
            titular = "Ana Maria Lopez",
            cuenta = clabeDePrueba
        )
        store.save("email:ana@uttt.edu.mx", estado)
        assertEquals(estado, store.load("email:ana@uttt.edu.mx"))
        assertTrue(store.load("email:ana@uttt.edu.mx")!!.tieneDatosBancarios())
    }

    @Test
    fun estado_sin_bancos_no_inventa_valores() {
        val e = EstadoPerfilRepartidor(activado = true)
        assertFalse(e.tieneDatosBancarios())
        assertNull(e.titular)
        assertNull(e.cuenta)
    }

    @Test
    fun keystore_store_cifra_aes_gcm_y_no_imprime_valores() {
        val fuente = SecurityTestSupport.kotlinFiles()
            .first { it.name == "KeystoreRescuerStore.kt" }
            .readText()
        assertTrue(fuente.contains("AES/GCM/NoPadding"))
        assertTrue(fuente.contains("AndroidKeyStore"))
        // Sin logs: la fuente no debe contener llamadas de log.
        assertFalse(fuente.contains("Log.d") || fuente.contains("Log.e") || fuente.contains("println"))
        // Las claves de prefs no son el dato plano del CLABE.
        assertTrue(fuente.contains("prefKey"))
    }

    @Test
    fun token_storage_no_imprime_token_en_su_fuente() {
        val fuente = SecurityTestSupport.kotlinFiles()
            .first { it.name == "KeystoreTokenStorage.kt" }
            .readText()
        assertFalse(fuente.contains("Log.") || fuente.contains("println"))
        assertTrue(fuente.contains("AES/GCM") || fuente.contains("GCM"))
    }

    @Test
    fun pref_de_repartidor_tiene_nombre_fijo_para_backup_rules() {
        // Contrato con backup_rules.xml / data_extraction_rules.xml.
        val fuente = SecurityTestSupport.kotlinFiles()
            .first { it.name == "KeystoreRescuerStore.kt" }
            .readText()
        assertTrue(fuente.contains("enver_rescuer_secure"))
        val archivo: File = SecurityTestSupport.xmlFile("backup_rules.xml")
        assertTrue(archivo.readText().contains("enver_rescuer_secure"))
    }
}
