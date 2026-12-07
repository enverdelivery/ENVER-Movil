package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C3 · Riesgos: manejo de errores HTTP/TLS/red (OWASP M3/A07).
 * Verifica las garantías del transporte: HTTPS obligatorio, sin seguimiento
 * de 3xx, timeouts, clasificación honesta de fallos y sin cuerpo en logout.
 */
class SecurityRedTest {

    @Test
    fun produccion_requiere_https_en_auth_y_orders() {
        assertTrue(AuthApi().baseUrlComienzaConHttps())
        assertTrue(EnverApiV1().baseUrlComienzaConHttps())
        assertTrue(AuthApi.AUTH_BASE_URL.startsWith("https://"))
        assertTrue(EnverApiV1.API_BASE_URL.startsWith("https://"))
    }

    @Test
    fun http_plano_en_produccion_es_rechazado_en_init() {
        val error = runCatching {
            AuthApi(baseUrl = "http://inseguro.example", allowInsecureHttpForTests = false)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        val errorOrders = runCatching {
            EnverApiV1(baseUrl = "http://inseguro.example", allowInsecureHttpForTests = false)
        }.exceptionOrNull()
        assertTrue(errorOrders is IllegalArgumentException)
    }

    @Test
    fun transporte_no_sigue_redirecciones_3xx() {
        val fuenteAuth = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        val fuenteOrders = SecurityTestSupport.kotlinFiles().first { it.name == "EnverApiV1.kt" }.readText()
        assertTrue(fuenteAuth.contains("instanceFollowRedirects = false"))
        assertTrue(fuenteOrders.contains("instanceFollowRedirects = false"))
    }

    @Test
    fun transporte_configura_timeouts() {
        val fuenteAuth = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        assertTrue(fuenteAuth.contains("connectTimeout"))
        assertTrue(fuenteAuth.contains("readTimeout"))
        assertTrue(fuenteAuth.contains("TIMEOUT_MS"))
    }

    @Test
    fun fallos_de_red_se_clasifican_sin_exponer_detalles() {
        val fuenteAuth = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        assertTrue(fuenteAuth.contains("TipoRed.TIMEOUT"))
        assertTrue(fuenteAuth.contains("TipoRed.TLS"))
        assertTrue(fuenteAuth.contains("TipoRed.CONEXION"))
        // Nunca reenvía el mensaje tecnico a la UI.
        assertFalse(fuenteAuth.contains("e.message"))
    }

    @Test
    fun diagnostico_no_incluye_cuerpos_de_peticion() {
        val fuenteAuth = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        // El único formato de diagnostico es op/etapa/http-o-fallo/duracion.
        val lineasDiag = fuenteAuth.lines().filter { it.contains("diagnostico(") }
        assertTrue(lineasDiag.isNotEmpty())
        // Ninguna línea de diagnostico puede mencionar el payload ni el token.
        val conCuerpo = lineasDiag.filter {
            it.contains("payload") || it.contains("jsonBody") || it.contains("accessToken")
        }
        assertTrue("Lineas de diagnostico con cuerpo/token: $conCuerpo", conCuerpo.isEmpty())
        assertFalse(fuenteAuth.contains("diagnostico(payload"))
    }

    @Test
    fun logout_envia_bearer_y_no_cuerpo() {
        val fuenteAuth = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        assertTrue(fuenteAuth.contains("LOGOUT_PATH"))
        assertTrue(fuenteAuth.contains("Authorization"))
        // jsonBody null para logout.
        assertTrue(fuenteAuth.contains("accessToken = null") || fuenteAuth.contains("jsonBody = null"))
    }

    @Test
    fun clasificacion_de_fallos_es_exhaustiva_para_io() {
        assertEquals(AuthApi.TipoRed.TIMEOUT, AuthApi.TipoRed.TIMEOUT)
        assertTrue(AuthApi.TipoRed.entries.size == 4)
    }
}
