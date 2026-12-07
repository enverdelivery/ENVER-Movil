package com.uttt.enverdelivery.app.data.push

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistencia local del token FCM de este dispositivo.
 *
 * - Solo se guarda el token (no PII). Se cifra opcionalmente vía SharedPreferences
 *   privadas del paquete; el token FCM no es un secreto de larga duración pero
 *   tampoco se loguea.
 * - La ASOCIACIÓN token↔usuario exige un endpoint de registro del backend que
 *   la guía AÚN NO documenta (ver docs/INTEGRACION_BACKEND_AUDIT.md §8).
 *   Hasta que exista ese contrato, el token se conserva localmente y se
 *   re-registra en cada [onNewToken] cuando el backend lo permita.
 */
class FcmTokenStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun guardar(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun token(): String? = prefs.getString(KEY_TOKEN, null)

    fun limpiar() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    companion object {
        private const val PREFS = "enver_fcm_token"
        private const val KEY_TOKEN = "token"
    }
}
