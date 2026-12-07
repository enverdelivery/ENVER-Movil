package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.session.Identidad

/**
 * Clave estable de cuenta para aislar el estado de repartidor.
 * Orden de preferencia (encargo §3):
 * 1. `sub` del JWT si es accesible (parse LOCAL del payload — solo keying,
 *    NO verifica firma y NO se usa como autenticación).
 * 2. email de la identidad/login en minúsculas (identificador que la
 *    arquitectura actual demuestra estable entre sesiones del mismo usuario).
 * 3. Si no hay ninguna → null: NO se persiste estado (evita mezcla).
 * Nunca se usa solo el nombre visible como clave.
 * Decodificación base64url pura (JVM-testable; sin android.util.Base64).
 */
object RescuerAccountKey {

    fun from(token: String?, identidad: Identidad?): String? {
        subDelJwt(token)?.let { sub ->
            if (sub.isNotEmpty()) return "sub:$sub"
        }
        val email = identidad?.email?.trim()?.lowercase()
        if (!email.isNullOrEmpty() && email.contains('@')) return "email:$email"
        return null
    }

    /** Extrae el claim `sub` del payload JWT (base64url) sin verificar. */
    fun subDelJwt(token: String?): String? {
        val t = token?.trim().orEmpty()
        if (t.isEmpty()) return null
        val partes = t.split('.')
        if (partes.size < 2) return null
        return try {
            val json = base64UrlDecode(partes[1]) ?: return null
            Regex("\"sub\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)
        } catch (_: Exception) {
            null
        }
    }

    internal fun base64UrlDecode(input: String): String? {
        // Decodificador base64url puro (sin java.util.Base64: requiere API 26
        // y minSdk es 24; sin android.util.Base64: no testeable en JVM).
        val alfabeto = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val normalizado = input.replace('-', '+').replace('_', '/')
        val limpia = normalizado.filter { it != '=' }
        if (limpia.isEmpty()) return ""
        try {
            val salida = StringBuilder(limpia.length * 3 / 4)
            var acumulado = 0
            var bits = 0
            for (ch in limpia) {
                val valor = alfabeto.indexOf(ch)
                if (valor < 0) return null
                acumulado = (acumulado shl 6) or valor
                bits += 6
                if (bits >= 8) {
                    bits -= 8
                    salida.append(((acumulado shr bits) and 0xFF).toChar())
                }
            }
            // Base64 estándar produce bytes; aquí interpretamos como Latin-1
            // intermedio y re-codificamos a UTF-8 para claims ASCII/UTF-8.
            val bytes = ByteArray(salida.length)
            for (i in salida.indices) bytes[i] = salida[i].code.toByte()
            return String(bytes, Charsets.UTF_8)
        } catch (_: Exception) {
            return null
        }
    }
}
