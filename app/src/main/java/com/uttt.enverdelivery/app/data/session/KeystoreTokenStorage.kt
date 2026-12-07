package com.uttt.enverdelivery.app.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Almacenamiento de la sesión cifrada con Android Keystore (AES-256/GCM).
// - La clave vive SOLO en el keystore del dispositivo (no exportable).
// - En SharedPreferences sólo se guardan: IV + datos CIFRADOS + expiración
//   (nunca el token ni la identidad en texto plano).
// - La identidad (fullName + email) se cifra con la misma clave y se limpia
//   junto con el cierre de sesión; la expiración del token NO la borra.
// - Cualquier fallo de cifrado/descifrado limpia lo afectado (falla segura).
// - Sin logs: no se imprime el token, la identidad ni sus derivados.
// DevSecOps Fase 4 (2026-12-07): fileName y keyAlias son parámetros SOLO para que las
// pruebas instrumentadas usen un archivo y una clave propios sin tocar la sesión real
// del dispositivo. La app usa siempre los valores por defecto (comportamiento idéntico).
class KeystoreTokenStorage(
    context: Context,
    private val fileName: String = FILE_NAME,
    private val keyAlias: String = KEY_ALIAS
) : TokenStorage {

    private val prefs = context.applicationContext
        .getSharedPreferences(fileName, Context.MODE_PRIVATE)

    override fun save(session: Session) {
        val (iv, datos) = encrypt(session.accessToken)
        prefs.edit()
            .putString(KEY_TOKEN, datos)
            .putString(KEY_IV, iv)
            .putLong(KEY_EXPIRES, session.expiresAtMillis)
            .commit()
    }

    override fun load(): Session? {
        val tokenB64 = prefs.getString(KEY_TOKEN, null) ?: return null
        val ivB64 = prefs.getString(KEY_IV, null) ?: run { clearSession(); return null }
        val expires = prefs.getLong(KEY_EXPIRES, -1L).takeIf { it > 0 } ?: run {
            clearSession(); return null
        }
        return try {
            Session(decrypt(ivB64, tokenB64), expires)
        } catch (_: Exception) {
            // Clave rotada, datos corruptos o intento de manipulación:
            // se descarta la sesión para no dejar estado incoherente.
            clearSession()
            null
        }
    }

    override fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_IV)
            .remove(KEY_EXPIRES)
            .commit()
    }

    override fun clear() {
        clearSession()
        clearIdentity()
    }

    override fun saveIdentity(fullName: String, email: String, id: String) {
        // Un sólo blob cifrado: "id\nfullName\nemail" (email validado sin
        // saltos de línea; id UUID del registro, vacío si no se confirmó).
        val (iv, datos) = encrypt("$id\n$fullName\n$email")
        prefs.edit()
            .putString(KEY_IDENTITY, datos)
            .putString(KEY_IDENTITY_IV, iv)
            .commit()
    }

    override fun loadIdentity(): Identidad? {
        val datos = prefs.getString(KEY_IDENTITY, null) ?: return null
        val ivB64 = prefs.getString(KEY_IDENTITY_IV, null) ?: run { clearIdentity(); return null }
        return try {
            val plano = decrypt(ivB64, datos)
            val lineas = plano.split('\n')
            when (lineas.size) {
                // Formato anterior (sin id): fullName\nemail
                2 -> Identidad(
                    fullName = lineas[0],
                    email = lineas[1],
                    id = ""
                )
                // Formato actual: id\nfullName\nemail
                3 -> Identidad(
                    fullName = lineas[1],
                    email = lineas[2],
                    id = lineas[0]
                )
                else -> {
                    clearIdentity()
                    null
                }
            }
        } catch (_: Exception) {
            clearIdentity()
            null
        }
    }

    override fun clearIdentity() {
        prefs.edit()
            .remove(KEY_IDENTITY)
            .remove(KEY_IDENTITY_IV)
            .commit()
    }

    private fun encrypt(plain: String): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtainOrCreateKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) to
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(ivB64: String, datosB64: String): String {
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val encrypted = Base64.decode(datosB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, obtainOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun obtainOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val FILE_NAME = "enver_session_secure"
        const val KEY_ALIAS = "enver_session_aes_key"
        const val KEY_TOKEN = "token_enc"
        const val KEY_IV = "token_iv"
        const val KEY_EXPIRES = "expires_at"
        const val KEY_IDENTITY = "identity_enc"
        const val KEY_IDENTITY_IV = "identity_iv"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
