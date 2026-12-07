package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.pedido.IntencionPublicacion
import com.uttt.enverdelivery.app.data.json.JsonLite
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL

// Cliente HTTP de creación C2: transmite la instantánea del POST /api/v1/orders.
// NO implementa rating, cancel, delivery, users, media ni enrollment
// (esos viven en OrdersApi/DeliveryApi/UsersApi/MediaApi).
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

    fun baseUrlComienzaConHttps(): Boolean = baseUrl.startsWith("https://")

    internal class RespuestaCreacion(
        val httpStatus: Int?, val body: String?, val idLocation: java.util.UUID?, val retryAfter: BigInteger?
    )

    internal fun crearPedido(accessToken: String, intencion: IntencionPublicacion): RespuestaCreacion {
        val op = "crearPedido"
        val inicioMs = System.currentTimeMillis()
        var etapa = "conexion"
        var status: Int? = null
        var idLocation: java.util.UUID? = null
        var retryAfter: BigInteger? = null
        var connection: HttpURLConnection? = null
        try {
            val conn = URL(baseUrl + ORDERS_PATH).openConnection() as HttpURLConnection
            connection = conn
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = false
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json, application/problem+json")
            conn.setRequestProperty("Authorization", "Bearer $accessToken")
            conn.setRequestProperty("Idempotency-Key", intencion.clave.toString())
            conn.setFixedLengthStreamingMode(intencion.longitudPayload)
            conn.connect()
            etapa = "envio"
            conn.outputStream.use(intencion::escribirEn)

            etapa = "respuesta"
            val code = conn.responseCode
            status = code.takeIf { it >= 100 }
            retryAfter = conn.headerFields.entries.filter { it.key.equals("Retry-After", true) }
                .flatMap { it.value }.singleOrNull()?.trim(' ', '\t')
                ?.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toBigIntegerOrNull()
            if (code == 201) {
                val location = conn.headerFields.entries.filter { it.key.equals("Location", true) }
                    .flatMap { it.value }.singleOrNull()
                idLocation = location?.takeIf { it.startsWith("$ORDERS_PATH/") }
                    ?.removePrefix("$ORDERS_PATH/")?.let(IntencionPublicacion::uuid)
            }
            diagnostico(
                "op=$op etapa=$etapa http=$code " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            etapa = "lectura"
            val entrada = if (code in 200..299) conn.inputStream else conn.errorStream
            val bytesRecibidos = entrada?.use {
                val salida = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (salida.size() <= MAX_RESPUESTA) {
                    val n = it.read(buffer, 0, minOf(buffer.size, MAX_RESPUESTA + 1 - salida.size()))
                    if (n < 0) break
                    if (n == 0) throw IOException("Lectura sin progreso")
                    salida.write(buffer, 0, n)
                }
                salida.toByteArray().takeIf { b -> b.size <= MAX_RESPUESTA }
            }
            val longitud = conn.getHeaderField("Content-Length")?.toLongOrNull()
            val body = bytesRecibidos?.takeIf {
                longitud == null || conn.getHeaderField("Transfer-Encoding") != null || it.size.toLong() == longitud
            }?.toString(Charsets.UTF_8)?.takeUnless { '\uFFFD' in it }
            return RespuestaCreacion(status, body, idLocation, retryAfter)
        } catch (e: IOException) {
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return RespuestaCreacion(status, null, idLocation, retryAfter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostico(
                "op=$op etapa=$etapa fallo=${e.javaClass.simpleName} " +
                    "duracionMs=${System.currentTimeMillis() - inicioMs}"
            )
            return RespuestaCreacion(status, null, idLocation, retryAfter)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        // Misma base HTTPS única que AuthApi.AUTH_BASE_URL.
        const val API_BASE_URL = "https://d3htt8nzgp6ksn.cloudfront.net"
        const val ORDERS_PATH = "/api/v1/orders"
        private const val TIMEOUT_MS = 10_000
        private const val MAX_RESPUESTA = 64 * 1024
    }
}

/** Campos raíz de un documento completo, sin duplicados ni extracción de campos anidados. */
internal class CamposCreacion private constructor(private val campos: Map<String, String>) {
    fun texto(key: String): String? = campos[key]?.let(::cadena)
    fun nuloOAusente(key: String): Boolean = campos[key].let { it == null || it == "null" }

    companion object {
        fun leer(body: String?): CamposCreacion? = body?.let { Lector(it).raiz()?.let(::CamposCreacion) }
        private fun cadena(raw: String): String? = JsonLite.stringField("{\"v\":$raw}", "v")
        private val STRING = Regex(""""(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+"""")
        private val ESCALAR = Regex("""null|true|false|-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")
    }

    private class Lector(private val body: String) {
        private var pos = 0
        private fun espacios() { while (body.getOrNull(pos)?.let { it in " \t\r\n" } == true) pos++ }
        private fun tomar(c: Char): Boolean {
            espacios()
            if (body.getOrNull(pos) != c) return false
            pos++
            return true
        }
        private fun token(regex: Regex): String? {
            espacios()
            return regex.matchAt(body, pos)?.value?.also { pos += it.length }
        }
        fun raiz(): Map<String, String>? = objeto(0)?.also { espacios() }?.takeIf { pos == body.length }
        private fun objeto(nivel: Int): Map<String, String>? {
            if (!tomar('{')) return null
            val mapa = mutableMapOf<String, String>()
            if (tomar('}')) return mapa
            do {
                val clave = token(STRING)?.let(::cadena) ?: return null
                if (!tomar(':') || clave in mapa) return null
                mapa[clave] = valor(nivel + 1) ?: return null
            } while (tomar(','))
            return mapa.takeIf { tomar('}') }
        }
        private fun valor(nivel: Int): String? {
            if (nivel > 32) return null
            espacios()
            val inicio = pos
            when (body.getOrNull(pos)) {
                '{' -> objeto(nivel) ?: return null
                '[' -> {
                    pos++
                    if (!tomar(']')) {
                        do { valor(nivel + 1) ?: return null } while (tomar(','))
                        if (!tomar(']')) return null
                    }
                }
                '"' -> token(STRING) ?: return null
                else -> token(ESCALAR) ?: return null
            }
            return body.substring(inicio, pos)
        }
    }
}
