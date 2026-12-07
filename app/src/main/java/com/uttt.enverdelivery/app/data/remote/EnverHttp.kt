package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.math.BigInteger
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

// Transporte HTTP compartido de la API V1 (FT-12 Fase 1). Reutiliza
// AuthApi.Resultado para no duplicar semántica de errores. Cabeceras:
// Accept, Content-Type (peticiones con método de cuerpo), Authorization
// Bearer opcional y extras del contrato (p. ej. Idempotency-Key). NUNCA
// envía headers de infraestructura (X-Enver-Origin-Verify, x-amz-*).
// Diagnóstico: solo op/etapa/http-o-fallo/duración — nunca cuerpos ni
// tokens. La interfaz TransporteHttp permite verificar el contrato de
// cada cliente (p. ej. PATCH) con un doble en pruebas JVM.
interface TransporteHttp {
    fun get(op: String, path: String, accessToken: String?): EnverHttp.Respuesta

    fun post(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?,
        extras: Map<String, String> = emptyMap()
    ): EnverHttp.Respuesta

    fun put(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?,
        extras: Map<String, String> = emptyMap()
    ): EnverHttp.Respuesta

    fun patch(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?
    ): EnverHttp.Respuesta

    fun delete(
        op: String,
        path: String,
        accessToken: String?
    ): EnverHttp.Respuesta
}

class EnverHttp internal constructor(
    private val baseUrl: String,
    private val allowInsecureHttpForTests: Boolean,
    private val timeoutMs: Int,
    private val nanoTime: () -> Long,
    private val diagnostico: (String) -> Unit,
    private val formatoCorrelacion: FormatoCorrelacion = FormatoCorrelacion.DESACTIVADO
) : TransporteHttp {

    private val origenFixture = if (formatoCorrelacion != FormatoCorrelacion.DESACTIVADO) URL(baseUrl) else null

    constructor(
        baseUrl: String = EnverApiV1.API_BASE_URL,
        allowInsecureHttpForTests: Boolean = false,
        diagnostico: (String) -> Unit = {}
    ) : this(baseUrl, allowInsecureHttpForTests, TIMEOUT_MS, System::nanoTime, diagnostico)

    init {
        if (origenFixture != null) {
            require(allowInsecureHttpForTests && origenFixture.esLoopbackFixture()) {
                "Los formatos de correlación propuestos son solo para el fixture loopback."
            }
        }
        if (!allowInsecureHttpForTests) {
            require(baseUrl.startsWith("https://")) {
                "El transporte de la API V1 debe usar HTTPS."
            }
        }
    }

    /** Solo el host del origen de la API (nunca rutas firmadas ni query). */
    internal val hostDestino: String get() = runCatching { java.net.URI.create(baseUrl).host }.getOrNull() ?: "?"

    data class Respuesta(
        val resultado: AuthApi.Resultado,
        // Vista de compatibilidad FT-12: los plazos mayores no caben en Int.
        val retryAfterSegundos: Int? = null,
        val httpStatus: Int? = when (resultado) {
            is AuthApi.Resultado.Ok -> resultado.code
            is AuthApi.Resultado.Http -> resultado.code
            is AuthApi.Resultado.Red -> null
        },
        val lecturaFallida: Boolean = false,
        val retryAfter: PlazoHttp? = null
    ) {
        // No pertenece a la proyección pública ni se propaga al copiar una respuesta.
        internal var correlacion: CorrelacionHttp? = null
            private set

        internal constructor(
            resultado: AuthApi.Resultado,
            retryAfterSegundos: Int?,
            httpStatus: Int?,
            lecturaFallida: Boolean,
            retryAfter: PlazoHttp?,
            correlacion: CorrelacionHttp?
        ) : this(resultado, retryAfterSegundos, httpStatus, lecturaFallida, retryAfter) {
            this.correlacion = correlacion
        }

        override fun toString(): String = "Respuesta(http=$httpStatus, lecturaFallida=$lecturaFallida)"
    }

    override fun get(op: String, path: String, accessToken: String?): Respuesta =
        enviar("GET", path, jsonBody = null, accessToken, extras = emptyMap())

    override fun post(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?,
        extras: Map<String, String>
    ): Respuesta = enviar("POST", path, jsonBody, accessToken, extras)

    override fun put(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?,
        extras: Map<String, String>
    ): Respuesta = enviar("PUT", path, jsonBody, accessToken, extras)

    override fun patch(
        op: String,
        path: String,
        jsonBody: String?,
        accessToken: String?
    ): Respuesta = enviar("PATCH", path, jsonBody, accessToken, extras = emptyMap())

    override fun delete(
        op: String,
        path: String,
        accessToken: String?
    ): Respuesta = enviar("DELETE", path, jsonBody = null, accessToken, extras = emptyMap())

    // Uso de pruebas: comprueba que la base configurada es HTTPS.
    fun baseUrlComienzaConHttps(): Boolean = baseUrl.startsWith("https://")

    internal fun reservarMedia(jsonBody: String, token: String): Respuesta =
        enviar("POST", RESERVAR_MEDIA, jsonBody, token, emptyMap(), media = true)

    internal fun subirMedia(path: String, foto: FotoPublicacion, token: String): Respuesta =
        enviar("PUT", path, null, token, emptyMap(), media = true, foto = foto)

    // Solo los paths de Media C2 se concatenan al origen validado. El permiso
    // histórico de HTTP en tests no habilita un destino de media arbitrario.
    private fun destinoMedia(path: String, metodo: String, token: String?): URL {
        val origen = URI.create(baseUrl)
        val fixtureLocal = allowInsecureHttpForTests && origen.scheme == "http" &&
            origen.host == "127.0.0.1" && origen.port in 1..65535
        require((origen.scheme == "https" || fixtureLocal) && !origen.host.isNullOrBlank() &&
            (origen.port == -1 || origen.port in 1..65535) && origen.rawAuthority?.endsWith(':') == false &&
            origen.rawUserInfo == null && origen.rawPath.isNullOrEmpty() &&
            origen.rawQuery == null && origen.rawFragment == null)
        require(!token.isNullOrBlank() && token.all { it in '!'..'~' })
        require((metodo == "POST" && path == RESERVAR_MEDIA) || (metodo == "PUT" && RUTA_SUBIDA.matches(path)))
        return origen.resolve(path).toURL()
    }

    private fun enviar(
        metodo: String,
        path: String,
        jsonBody: String?,
        accessToken: String?,
        extras: Map<String, String>,
        media: Boolean = false,
        foto: FotoPublicacion? = null
    ): Respuesta {
        val inicioNs = nanoTime()
        var etapa = "conexion"
        var connection: HttpURLConnection? = null
        var status: Int? = null
        var retryAfter: PlazoHttp? = null
        var correlacion: CorrelacionHttp? = null
        fun respuesta(resultado: AuthApi.Resultado, lecturaFallida: Boolean = false) = Respuesta(
            resultado, retryAfter?.segundos?.takeIf { it.bitLength() <= 31 }?.toInt(),
            status, lecturaFallida, retryAfter, correlacion
        )
        fun fallo(tipo: AuthApi.TipoRed): Respuesta {
            diagnostico("op=$metodo etapa=$etapa fallo=${tipo.name} duracionMs=${(nanoTime() - inicioNs) / 1_000_000}")
            val code = status
            // Un 2xx con lectura fallida nunca llega como Ok a los consumidores anteriores.
            val resultado = if (code != null && code !in 200..299) AuthApi.Resultado.Http(code, null)
                else AuthApi.Resultado.Red(tipo)
            return respuesta(resultado, lecturaFallida = code != null)
        }
        try {
            val url = if (media) destinoMedia(path, metodo, accessToken) else URL(baseUrl + path)
            val fixture = origenFixture
            if (fixture != null && (!url.esLoopbackFixture() || url.puertoEfectivo() != fixture.puertoEfectivo())) {
                throw IOException("Destino fuera del fixture loopback")
            }
            val conn = (if (media || fixture != null) url.openConnection(Proxy.NO_PROXY) else url.openConnection())
                as HttpURLConnection
            connection = conn
            fijarMetodo(conn, metodo)
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            // Sin seguimiento automático de redirecciones: una 3xx debe
            // quedar visible como respuesta inesperada.
            conn.instanceFollowRedirects = false
            // GET viaja sin cuerpo; POST/PUT/PATCH siempre con doOutput
            // (0 bytes si jsonBody es null: mismas transiciones/cancel de
            // la guía, que exigen body de 0 bytes y no "{}").
            conn.doOutput = metodo != "GET"
            conn.setRequestProperty("Content-Type", foto?.contentType ?: "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            if (accessToken != null) {
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
            }
            for ((nombre, valor) in extras) {
                conn.setRequestProperty(nombre, valor)
            }
            val bytes = (jsonBody ?: "").toByteArray(Charsets.UTF_8)
            // Evita que el cliente JVM almacene un cuerpo para reenviarlo ante un fallo.
            if (metodo != "GET") conn.setFixedLengthStreamingMode(foto?.longitud ?: bytes.size)
            conn.connect()
            if (metodo != "GET") {
                etapa = "envio"
                conn.outputStream.use { if (foto == null) it.write(bytes) else foto.escribirEn(it) }
            }

            etapa = "respuesta"
            val code = conn.responseCode
            if (code < 100) throw IOException("Respuesta sin HTTP")
            status = code
            val recibidoNs = nanoTime()
            val headers = conn.headerFields.entries
            val segundos = headers
                .filter { it.key.equals("Retry-After", ignoreCase = true) }
                .flatMap { it.value }.singleOrNull()?.trim(' ', '\t')
            if (segundos != null && segundos.isNotEmpty() && segundos.all { it in '0'..'9' }) {
                retryAfter = PlazoHttp(BigInteger(segundos), recibidoNs)
            }
            if (formatoCorrelacion != FormatoCorrelacion.DESACTIVADO) {
                val candidato = headers.filter { it.key.equals("X-Correlation-ID", ignoreCase = true) }
                    .flatMap { it.value }.singleOrNull()
                correlacion = formatoCorrelacion.validar(candidato)
            }
            etapa = "lectura"
            val longitud = conn.getHeaderField("Content-Length")?.toLongOrNull()
            val bytesRecibidos = (if (code < 400) conn.inputStream else conn.errorStream)
                ?.use { if (media) it.leerRespuestaMedia() else it.readBytes() }
            if (code != 204 && code != 304 && longitud != null && longitud >= 0 &&
                conn.getHeaderField("Transfer-Encoding") == null &&
                longitud != (bytesRecibidos?.size?.toLong() ?: 0L)
            ) {
                throw IOException("Cuerpo HTTP incompleto")
            }
            val body = bytesRecibidos?.toString(Charsets.UTF_8)
            if (fixture != null && correlacion == null) {
                val contentType = headers.filter { it.key.equals("Content-Type", ignoreCase = true) }
                    .flatMap { it.value }.singleOrNull()
                correlacion = ProblemasHttp.correlacionDeEnvelope(bytesRecibidos, code, contentType, formatoCorrelacion)
            }
            val resultado = if (code in 200..299) {
                AuthApi.Resultado.Ok(code, body)
            } else {
                AuthApi.Resultado.Http(code, body)
            }
            diagnostico("op=$metodo etapa=$etapa http=$code duracionMs=${(nanoTime() - inicioNs) / 1_000_000}")
            return respuesta(resultado)
        } catch (e: IOException) {
            return fallo(clasificarRed(e))
        } catch (e: Exception) {
            return fallo(AuthApi.TipoRed.OTRO)
        } finally {
            connection?.disconnect()
        }
    }

    private fun InputStream.leerRespuestaMedia(): ByteArray {
        val salida = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (salida.size() <= MAX_RESPUESTA_MEDIA) {
            val n = read(buffer, 0, minOf(buffer.size, MAX_RESPUESTA_MEDIA + 1 - salida.size()))
            if (n < 0) return salida.toByteArray()
            if (n == 0) break
            salida.write(buffer, 0, n)
        }
        throw IOException("Respuesta de media fuera de límite")
    }

    private fun URL.esLoopbackFixture(): Boolean =
        protocol == "http" && host == "127.0.0.1" && userInfo == null && puertoEfectivo() in 1..65535

    private fun URL.puertoEfectivo(): Int = if (port == -1) defaultPort else port

    // Tanto Android como el JDK rechazan PATCH en setRequestMethod (lista
    // fija de métodos). El campo protegido "method" de
    // java.net.HttpURLConnection admite setAccessible en Android (runtime
    // sin módulos JPMS): es el workaround estándar de PATCH sobre
    // HttpURLConnection. En JVM de pruebas sin --add-opens el acceso está
    // denegado por módulos y el fallo queda como Red honesto (nunca un
    // éxito falso); el contrato PATCH se verifica en la capa
    // TransporteHttp con un doble, y la escritura en red queda pendiente
    // de verificación en dispositivo.
    private fun fijarMetodo(conn: HttpURLConnection, metodo: String) {
        try {
            conn.requestMethod = metodo
        } catch (e: ProtocolException) {
            fijarMetodoPorReflexion(conn, metodo)
        }
    }

    private fun fijarMetodoPorReflexion(conn: HttpURLConnection, metodo: String) {
        var clase: Class<*>? = conn.javaClass
        while (clase != null) {
            try {
                val campo = clase.getDeclaredField("method")
                campo.isAccessible = true
                campo.set(conn, metodo)
                return
            } catch (e: NoSuchFieldException) {
                clase = clase.superclass
            }
        }
        throw ProtocolException("No se pudo aplicar el método HTTP")
    }

    // Clasifica el fallo de red para diferenciar el mensaje mostrado al usuario.
    private fun clasificarRed(e: IOException): AuthApi.TipoRed = when (e) {
        is SocketTimeoutException -> AuthApi.TipoRed.TIMEOUT
        is SSLException -> AuthApi.TipoRed.TLS
        is UnknownHostException, is ConnectException, is NoRouteToHostException ->
            AuthApi.TipoRed.CONEXION
        else -> AuthApi.TipoRed.OTRO
    }

    companion object {
        private const val TIMEOUT_MS = 10_000
        private const val MAX_RESPUESTA_MEDIA = 16 * 1024
        private const val MEDIA = "/api/v1/media"
        private const val RESERVAR_MEDIA = "$MEDIA/presign"
        private val RUTA_SUBIDA = Regex("$MEDIA/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}/upload")
        internal fun rutaSubidaMedia(id: String): String = "$MEDIA/$id/upload"
    }
}
