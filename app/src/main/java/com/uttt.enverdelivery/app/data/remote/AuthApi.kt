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

// Cliente HTTP de autenticación contra la API real de ENVER.
// Contrato (único permitido):
//   POST /api/v1/auth/register  {fullName,email,password}  -> 201
//   POST /api/v1/auth/login     {email,password}           -> 200 {accessToken,tokenType,expiresIn}
//   POST /api/v1/auth/logout    (Authorization: Bearer)    -> 204 sin cuerpo
// El transporte es HttpURLConnection (stdlib de Android): sin dependencias nuevas.
// Diagnóstico temporal inyectable (lo cablea AuthGraph con Logcat): registra SOLO
// operación, etapa, código HTTP o tipo de excepción y duración. NUNCA cuerpos,
// correos, contraseñas ni tokens (cubierto por pruebas automatizadas).
class AuthApi(
    private val baseUrl: String = AUTH_BASE_URL,
    allowInsecureHttpForTests: Boolean = false,
    private val timeoutMs: Int = TIMEOUT_MS,
    // Por defecto no-op: las pruebas JVM inyectan su propio capturador porque
    // android.util.Log no está disponible allí (isReturnDefaultValues=false).
    private val diagnostico: (String) -> Unit = {}
) {
    init {
        // Producción: SOLO HTTPS. El permiso http existe únicamente para que las
        // pruebas unitarias apunten a un servidor local simulado.
        if (!allowInsecureHttpForTests) {
            require(baseUrl.startsWith("https://")) {
                "El endpoint de autenticación debe usar HTTPS."
            }
        }
    }

    // Resultado crudo del transporte; el mapeo a mensajes vive en el repositorio.
    sealed class Resultado {
        data class Ok(val code: Int, val body: String?) : Resultado()
        data class Http(val code: Int, val body: String?) : Resultado()
        // Fallo de red clasificado para elegir un mensaje de usuario
        // diferenciado (timeout / sin conexión / TLS) sin exponer detalles.
        data class Red(val tipo: TipoRed) : Resultado()
    }

    // Causa aproximada del fallo de transporte. Suficiente para diferenciar el
    // mensaje al usuario; no contiene mensajes técnicos ni datos de la petición.
    enum class TipoRed { TIMEOUT, CONEXION, TLS, OTRO }

    // phone opcional en E.164 (guía §7.1): si no hay teléfono se OMITE la
    // propiedad (nunca "phone": null). La normalización es del repositorio.
    fun registrar(
        fullName: String,
        email: String,
        password: String,
        phone: String? = null
    ): Resultado {
        val campos = mutableListOf(
            "fullName" to fullName,
            "email" to email,
            "password" to password
        )
        if (!phone.isNullOrBlank()) {
            campos.add("phone" to phone)
        }
        val payload = JsonLite.body(*campos.toTypedArray())
        return post("registrar", REGISTER_PATH, payload, accessToken = null)
    }

    fun iniciarSesion(email: String, password: String): Resultado {
        val payload = JsonLite.body(
            "email" to email,
            "password" to password
        )
        return post("login", LOGIN_PATH, payload, accessToken = null)
    }

    fun cerrarSesion(accessToken: String): Resultado =
        post("cerrarSesion", LOGOUT_PATH, jsonBody = null, accessToken = accessToken)

    // Uso de pruebas: comprueba que la base configurada es HTTPS.
    fun baseUrlComienzaConHttps(): Boolean = baseUrl.startsWith("https://")

    private fun post(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?
    ): Resultado {
        val inicioMs = System.currentTimeMillis()
        var etapa = "conexion"
        var connection: HttpURLConnection? = null
        try {
            val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
            connection = conn
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            // Sin seguimiento automático de redirecciones: una 3xx debe quedar
            // visible como respuesta inesperada, no reescribirse silenciosamente.
            conn.instanceFollowRedirects = false
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            if (accessToken != null) {
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
            }
            // Conexión TCP/TLS explícita para que los fallos de red (DNS,
            // rechazo, handshake) queden etiquetados con la etapa "conexion".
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
                Resultado.Ok(code, body)
            } else {
                Resultado.Http(code, body)
            }
        } catch (e: IOException) {
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return Resultado.Red(clasificarRed(e))
        } catch (e: Exception) {
            // Cualquier otro fallo se trata como red; nunca se propaga
            // información técnica ni tokens hacia la UI.
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return Resultado.Red(TipoRed.OTRO)
        } finally {
            connection?.disconnect()
        }
    }

    // Clasifica el fallo de red para diferenciar el mensaje mostrado al usuario.
    private fun clasificarRed(e: IOException): TipoRed = when (e) {
        is SocketTimeoutException -> TipoRed.TIMEOUT
        is SSLException -> TipoRed.TLS
        is UnknownHostException, is ConnectException, is NoRouteToHostException ->
            TipoRed.CONEXION
        else -> TipoRed.OTRO
    }

    companion object {
        // Base URL única y exclusiva de la API real (HTTPS).
        const val AUTH_BASE_URL = "https://d3htt8nzgp6ksn.cloudfront.net"
        const val REGISTER_PATH = "/api/v1/auth/register"
        const val LOGIN_PATH = "/api/v1/auth/login"
        const val LOGOUT_PATH = "/api/v1/auth/logout"
        private const val TIMEOUT_MS = 10_000
    }
}
