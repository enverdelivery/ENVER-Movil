package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

// Cliente HTTP para endpoints V1 confirmados del PDF móvil v3.
// Esta ejecución (T1.1) implementa SOLO:
//   POST /api/v1/orders  body literal PDF → 2xx (response body no requerido)
// NO implementa rating, cancel, delivery, users, media ni enrollment (CAPEND).
// Transporte idéntico al patrón de AuthApi (HttpURLConnection, sin deps).
// Diagnóstico: solo op/etapa/http-o-fallo/duración — nunca cuerpos ni tokens.
class EnverApiV1(
    private val baseUrl: String = EnverApiV1.API_BASE_URL,
    allowInsecureHttpForTests: Boolean = false,
    private val timeoutMs: Int = TIMEOUT_MS,
    private val diagnostico: (String) -> Unit = {}
) {
    init {
        if (!allowInsecureHttpForTests) {
            require(baseUrl.startsWith("https://")) {
                "El endpoint de la API V1 debe usar HTTPS."
            }
        }
    }

    // Reutiliza el mismo shape de resultado que AuthApi (Ok/Http/Red) para no
    // duplicar semántica de errores ni tocar la clase de autenticación.
    fun crearPedido(
        accessToken: String,
        selectedCategory: String,
        orderTitle: String,
        specialInstructions: String,
        tarifa: String,
        deliveryTime: String,
        mediaId: String? = null
    ): AuthApi.Resultado {
        // Orden exacto del PDF v3. Nunca imageResId ni photoPath.
        val payload = JsonLite.bodyPares(
            "selectedCategory" to selectedCategory,
            "orderTitle" to orderTitle,
            "specialInstructions" to specialInstructions,
            "tarifa" to tarifa,
            "deliveryTime" to deliveryTime,
            "mediaId" to mediaId
        )
        return post("crearPedido", ORDERS_PATH, payload, accessToken)
    }

    fun baseUrlComienzaConHttps(): Boolean = baseUrl.startsWith("https://")

    private fun post(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String
    ): AuthApi.Resultado {
        val inicioMs = System.currentTimeMillis()
        var etapa = "conexion"
        var connection: HttpURLConnection? = null
        try {
            val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
            connection = conn
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = false
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $accessToken")
            conn.connect()
            val bytes = (jsonBody ?: "").toByteArray(Charsets.UTF_8)
            etapa = "envio"
            conn.outputStream.use { it.write(bytes) }

            etapa = "respuesta"
            val code = conn.responseCode
            diagnostico(
                "op=$op etapa=$etapa http=$code " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            etapa = "lectura"
            val body = if (code in 200..299) {
                conn.inputStream?.use { it.readBytes().toString(Charsets.UTF_8) }
            } else {
                conn.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }
            }
            return if (code in 200..299) {
                AuthApi.Resultado.Ok(code, body)
            } else {
                AuthApi.Resultado.Http(code, body)
            }
        } catch (e: IOException) {
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return AuthApi.Resultado.Red(clasificarRed(e))
        } catch (e: Exception) {
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return AuthApi.Resultado.Red(AuthApi.TipoRed.OTRO)
        } finally {
            connection?.disconnect()
        }
    }

    private fun clasificarRed(e: IOException): AuthApi.TipoRed = when (e) {
        is SocketTimeoutException -> AuthApi.TipoRed.TIMEOUT
        is SSLException -> AuthApi.TipoRed.TLS
        is UnknownHostException, is ConnectException, is NoRouteToHostException ->
            AuthApi.TipoRed.CONEXION
        else -> AuthApi.TipoRed.OTRO
    }

    companion object {
        // Misma base HTTPS única que AuthApi.AUTH_BASE_URL.
        const val API_BASE_URL = "https://d3htt8nzgp6ksn.cloudfront.net"
        const val ORDERS_PATH = "/api/v1/orders"
        private const val TIMEOUT_MS = 10_000
    }
}
