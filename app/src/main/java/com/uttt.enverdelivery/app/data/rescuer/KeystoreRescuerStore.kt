package com.uttt.enverdelivery.app.data.rescuer

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Estado de repartidor cifrado con Android Keystore (AES-256/GCM), patrón de
 * [com.uttt.enverdelivery.app.data.session.KeystoreTokenStorage] sin duplicar
 * la clave de sesión.
 * - Prefs propias: NO se limpian en logout (sobrevive a cerrar sesión).
 * - Cada cuenta tiene su propia entrada bajo la clave derivada de accountKey.
 * - Fallo de cifrado/descifrado → se descarta esa entrada (falla segura).
 * - Sin logs de valores (titular/cuenta jamás se imprimen).
 */
class KeystoreRescuerStore(context: Context) : RescuerStateStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun load(accountKey: String): EstadoPerfilRepartidor? {
        val key = prefKey(accountKey)
        val datos = prefs.getString(key, null) ?: return null
        val ivB64 = prefs.getString("${key}_iv", null) ?: run {
            clearEntry(key); return null
        }
        return try {
            deserializar(descifrar(ivB64, datos))
        } catch (_: Exception) {
            clearEntry(key)
            null
        }
    }

    override fun save(accountKey: String, state: EstadoPerfilRepartidor) {
        val key = prefKey(accountKey)
        val (iv, datos) = cifrar(serializar(state))
        prefs.edit()
            .putString(key, datos)
            .putString("${key}_iv", iv)
            .commit()
    }

    private fun clearEntry(key: String) {
        prefs.edit().remove(key).remove("${key}_iv").commit()
    }

    // Serialización mínima "campo=valor" por línea; nunca en claro en prefs.
    private fun serializar(s: EstadoPerfilRepartidor): String = buildString {
        append("activado=").append(if (s.activado) "1" else "0").append('\n')
        append("reglasEn=").append(s.reglasAceptadasEnMillis ?: "").append('\n')
        append("verReglas=").append(s.versionReglasAceptada ?: "").append('\n')
        append("guardia=").append(if (s.enGuardia) "1" else "0").append('\n')
        append("titular=").append(s.titular ?: "").append('\n')
        append("cuenta=").append(s.cuenta ?: "")
    }

    private fun deserializar(plano: String): EstadoPerfilRepartidor {
        val map = plano.lines().mapNotNull { linea ->
            val i = linea.indexOf('=')
            if (i <= 0) null else linea.substring(0, i) to linea.substring(i + 1)
        }.toMap()
        return EstadoPerfilRepartidor(
            activado = map["activado"] == "1",
            reglasAceptadasEnMillis = map["reglasEn"]?.takeIf { it.isNotEmpty() }?.toLongOrNull(),
            versionReglasAceptada = map["verReglas"]?.takeIf { it.isNotEmpty() },
            enGuardia = map["guardia"] == "1",
            titular = map["titular"]?.takeIf { it.isNotEmpty() },
            cuenta = map["cuenta"]?.takeIf { it.isNotEmpty() }
        )
    }

    private fun cifrar(plain: String): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtainOrCreateKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) to
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun descifrar(ivB64: String, datosB64: String): String {
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val encrypted = Base64.decode(datosB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, obtainOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun obtainOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private fun prefKey(accountKey: String): String = "state_" + accountKey.hashCode().toUInt().toString(16)

    private companion object {
        const val FILE_NAME = "enver_rescuer_secure"
        const val KEY_ALIAS = "enver_rescuer_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
