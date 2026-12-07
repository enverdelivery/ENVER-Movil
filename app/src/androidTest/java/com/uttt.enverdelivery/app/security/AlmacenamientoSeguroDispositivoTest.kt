package com.uttt.enverdelivery.app.security

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uttt.enverdelivery.app.data.session.KeystoreTokenStorage
import com.uttt.enverdelivery.app.data.session.Session
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore
import javax.crypto.SecretKey

/**
 * DevSecOps Fase 4 · MASVS-STORAGE / MASVS-CRYPTO (M2/M5) en DISPOSITIVO REAL.
 * Las pruebas JVM no pueden ejecutar AndroidKeyStore; aquí se prueba el cifrado real.
 * Usa un archivo y un alias PROPIOS: nunca toca la sesión real del usuario
 * (enver_session_secure / enver_session_aes_key) y lo borra todo al terminar.
 */
@RunWith(AndroidJUnit4::class)
class AlmacenamientoSeguroDispositivoTest {

    private val archivo = "enver_prueba_instrumentada_sesion"
    private val alias = "enver_prueba_instrumentada_aes"
    private val token = "valor-de-sesion-ficticio-prueba-instrumentada"
    private lateinit var context: Context
    private lateinit var almacen: KeystoreTokenStorage

    @Before
    fun preparar() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        limpiar()
        almacen = KeystoreTokenStorage(context, fileName = archivo, keyAlias = alias)
    }

    @After
    fun limpiar() {
        context.deleteSharedPreferences(archivo)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias)
    }

    private fun xmlEnDisco(): String =
        File(context.applicationInfo.dataDir, "shared_prefs/$archivo.xml").takeIf { it.exists() }?.readText().orEmpty()

    @Test
    fun ida_y_vuelta_conserva_token_y_expiracion() {
        almacen.save(Session(token, 1_900_000_000_000L))
        val leida = KeystoreTokenStorage(context, archivo, alias).load()
        assertNotNull(leida)
        assertEquals(token, leida!!.accessToken)
        assertEquals(1_900_000_000_000L, leida.expiresAtMillis)
    }

    @Test
    fun en_disco_no_hay_token_ni_identidad_en_claro() {
        almacen.save(Session(token, 1_900_000_000_000L))
        almacen.saveIdentity("Mateo Alarcón", "alumno@uttt.edu.mx", "00000000-0000-0000-0000-0000000000a1")
        val xml = xmlEnDisco()
        assertTrue("El archivo de preferencias debe existir", xml.isNotEmpty())
        listOf(token, "prueba-instrumentada", "Mateo", "alumno@uttt.edu.mx", "0000000000a1").forEach {
            assertFalse("Dato en claro en disco: $it", xml.contains(it))
        }
    }

    @Test
    fun la_clave_vive_en_android_keystore_y_no_es_exportable() {
        almacen.save(Session(token, 1_900_000_000_000L))
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val clave = (ks.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey as SecretKey
        assertEquals("AES", clave.algorithm)
        assertNull("El material de la clave no debe poder extraerse", clave.encoded)
    }

    @Test
    fun un_cifrado_manipulado_descarta_la_sesion_sin_fallar() {
        almacen.save(Session(token, 1_900_000_000_000L))
        val prefs = context.getSharedPreferences(archivo, Context.MODE_PRIVATE)
        val original = prefs.getString("token_enc", null)!!
        val manipulado = (if (original[0] == 'A') 'B' else 'A') + original.substring(1)
        prefs.edit().putString("token_enc", manipulado).commit()
        assertNull("GCM debe rechazar datos alterados", KeystoreTokenStorage(context, archivo, alias).load())
        assertNull("La sesión manipulada se limpia", prefs.getString("token_enc", null))
    }

    @Test
    fun cada_guardado_usa_un_iv_distinto() {
        almacen.save(Session(token, 1L))
        val prefs = context.getSharedPreferences(archivo, Context.MODE_PRIVATE)
        val iv1 = prefs.getString("token_iv", null)
        val c1 = prefs.getString("token_enc", null)
        almacen.save(Session(token, 1L))
        assertFalse("Reutilizar el IV rompe AES-GCM", iv1 == prefs.getString("token_iv", null))
        assertFalse(c1 == prefs.getString("token_enc", null))
    }

    @Test
    fun clear_borra_sesion_e_identidad() {
        almacen.save(Session(token, 1_900_000_000_000L))
        almacen.saveIdentity("Mateo Alarcón", "alumno@uttt.edu.mx", "id")
        almacen.clear()
        assertNull(almacen.load())
        assertNull(almacen.loadIdentity())
        assertFalse(xmlEnDisco().contains("token_enc"))
    }
}
