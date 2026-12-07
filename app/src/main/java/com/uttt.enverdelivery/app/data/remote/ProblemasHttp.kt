package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite
import com.uttt.enverdelivery.app.data.session.SessionManager
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

// Problem Details de la guía §28 (status/code/detail). Campos extraídos
// defensivamente: cualquier ausencia queda null, nunca se inventa.
data class ApiProblemDetails(
    val status: Int?,
    val code: String?,
    val detail: String?
)

// Clasificación de problemas HTTP para que cada flujo elija un mensaje
// honesto sin duplicar el mapa de códigos.
enum class TipoProblema {
    VALIDACION,
    SESION_INVALIDA,
    DENEGADO,
    NO_ENCONTRADO,
    CONFLICTO,
    LIMITE,
    SERVIDOR,
    INDISPONIBLE,
    RED,
    OTRO
}

// Problema normalizado hacia la UI/repositorio. `detail` viene del
// servidor (truncateado a 200); nunca se parsea ni expone traceId ni
// otros identificadores internos de infraestructura.
data class ProblemaHttp(
    val tipo: TipoProblema,
    val httpStatus: Int?,
    val code: String?,
    val detail: String?,
    val retryAfterSegundos: Int? = null
)

object ProblemasHttp {

    private const val DETALLE_MAX = 200

    // Solo tras leer el body completo, y sin incorporar la correlación al problema de UI.
    internal fun correlacionDeEnvelope(
        bytes: ByteArray?, httpStatus: Int, contentType: String?, formato: FormatoCorrelacion
    ): CorrelacionHttp? {
        if (formato == FormatoCorrelacion.DESACTIVADO || httpStatus !in 400..599 ||
            contentType == null || !TIPO_PROBLEMA.matches(contentType.trim(' ', '\t')) ||
            bytes == null || bytes.size > 3 * MAX_ENVELOPE
        ) return null
        val body = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            return null
        }
        return formato.validar(CampoDeProblema(body, httpStatus).leer())
    }

    private const val TOKEN_MIME = "[A-Za-z0-9!#\$%&'*+.^_`|~-]+"
    private val TIPO_PROBLEMA = Regex(
        """application/problem\+json(?:[ \t]*;[ \t]*$TOKEN_MIME=(?:$TOKEN_MIME|"(?:[^"\\\x00-\x08\x0a-\x1f\x7f]|\\[\t -~])*+"))*+""",
        RegexOption.IGNORE_CASE
    )

    // Extrae status/code/detail de un Problem Details (guía §28).
    fun parsearCuerpo(body: String?): ApiProblemDetails = ApiProblemDetails(
        status = JsonLite.intField(body, "status"),
        code = JsonLite.stringField(body, "code"),
        detail = mensajeUtilizable(body, "detail")
            ?: mensajeUtilizable(body, "message")
    )

    // null SOLO cuando hay éxito 2xx. Para cualquier otro resultado
    // (incluido Ok con código no-2xx, defensivo) devuelve el problema
    // clasificado. Un fallo de red se clasifica como RED.
    fun de(
        resultado: AuthApi.Resultado,
        retryAfterSegundos: Int? = null
    ): ProblemaHttp? = when (resultado) {
        is AuthApi.Resultado.Ok ->
            if (resultado.code in 200..299) null
            else clasificarHttp(resultado.code, parsearCuerpo(resultado.body), retryAfterSegundos)
        is AuthApi.Resultado.Http ->
            clasificarHttp(resultado.code, parsearCuerpo(resultado.body), retryAfterSegundos)
        is AuthApi.Resultado.Red ->
            ProblemaHttp(TipoProblema.RED, null, null, null, null)
    }

    fun clasificarHttp(
        httpStatus: Int,
        detalle: ApiProblemDetails,
        retryAfterSegundos: Int? = null
    ): ProblemaHttp = ProblemaHttp(
        tipo = tipoHttp(httpStatus),
        httpStatus = httpStatus,
        code = detalle.code,
        detail = detalle.detail,
        retryAfterSegundos = retryAfterSegundos
    )

    private fun tipoHttp(httpStatus: Int): TipoProblema = when (httpStatus) {
            400 -> TipoProblema.VALIDACION
            401 -> TipoProblema.SESION_INVALIDA
            403 -> TipoProblema.DENEGADO
            404 -> TipoProblema.NO_ENCONTRADO
            409 -> TipoProblema.CONFLICTO
            429 -> TipoProblema.LIMITE
            503 -> TipoProblema.INDISPONIBLE
            in 500..599 -> TipoProblema.SERVIDOR
            else -> TipoProblema.OTRO
    }

    // API FT-13: no usa el parser tolerante ni propaga texto del servidor.
    // Null significa transporte 2xx completo; el consumidor aún valida el DTO y el status esperado.
    fun de(respuesta: EnverHttp.Respuesta, operacion: OperacionHttp): ProblemaOperacionHttp? {
        val status = respuesta.httpStatus
        if (status in 200..299 && !respuesta.lecturaFallida && respuesta.resultado is AuthApi.Resultado.Ok) {
            return null
        }
        val tipo = when {
            status == null || (status in 200..299 && respuesta.lecturaFallida) -> TipoProblema.RED
            status in listOf(413, 415) && operacion.admiteTamanoYFormato -> TipoProblema.VALIDACION
            else -> tipoHttp(status)
        }
        val body = (respuesta.resultado as? AuthApi.Resultado.Http)?.body
        // Solo los códigos que cambian una decisión se reconocen, por ficha y HTTP real.
        val conflicto = if (status == 409 && !respuesta.lecturaFallida) {
            CampoDeProblema(body).leer()?.let { code -> operacion.conflictos.firstOrNull { it.code == code } }
        } else null
        return ProblemaOperacionHttp(tipo, status, conflicto, respuesta.retryAfter, operacion)
    }

    // Mensaje del servidor apto para mostrar: ≤200 caracteres y no vacío.
    // No incluye claves internas (traceId, etc.): solo detail/message.
    private fun mensajeUtilizable(body: String?, clave: String): String? =
        JsonLite.stringField(body, clave)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.take(DETALLE_MAX)
}

enum class ConflictoHttp(internal val code: String, internal val mensaje: String) {
    TELEFONO("rescuer_phone_required", "Actualiza tu teléfono en Perfil antes de inscribirte."),
    REGLAS("rescuer_rules_version_conflict", "Revisa y acepta las reglas vigentes antes de inscribirte."),
    ESTADO_PEDIDO("order_state_conflict", "El estado del pedido cambió. Verifica su estado actual."),
    MEDIA("media_not_usable", "No pudimos confirmar la foto. Revisa la reserva antes de adjuntarla."),
    IDEMPOTENCIA("idempotency_conflict", "Verifica la acción original antes de volver a intentarlo.")
}

enum class OperacionHttp(
    internal val admiteTamanoYFormato: Boolean = false,
    internal val conflictos: Set<ConflictoHttp> = emptySet()
) {
    PERFIL(true), ELEGIBILIDAD, DETALLE_PEDIDO,
    ALTA(true, setOf(ConflictoHttp.TELEFONO, ConflictoHttp.REGLAS)),
    ACEPTAR(conflictos = setOf(ConflictoHttp.ESTADO_PEDIDO)),
    TRANSICION_PEDIDO(conflictos = setOf(ConflictoHttp.ESTADO_PEDIDO)),
    RECOMPENSA(true, setOf(ConflictoHttp.ESTADO_PEDIDO, ConflictoHttp.IDEMPOTENCIA)),
    PUBLICAR(true, setOf(ConflictoHttp.MEDIA, ConflictoHttp.IDEMPOTENCIA)),
    RESERVAR_MEDIA(true), SUBIR_MEDIA(true, setOf(ConflictoHttp.MEDIA))
}

const val MENSAJE_PEDIDO_NO_DISPONIBLE =
    "Este pedido ya no está disponible porque otro repartidor lo aceptó o el solicitante lo canceló."

class ProblemaOperacionHttp internal constructor(
    val tipo: TipoProblema,
    val httpStatus: Int?,
    val conflicto: ConflictoHttp?,
    val retryAfter: PlazoHttp?,
    internal val operacion: OperacionHttp
) {
    val mensaje: String get() = if (operacion == OperacionHttp.ACEPTAR && conflicto == ConflictoHttp.ESTADO_PEDIDO) {
        MENSAJE_PEDIDO_NO_DISPONIBLE
    } else conflicto?.mensaje ?: when (tipo) {
        TipoProblema.VALIDACION -> when (httpStatus) {
            413 -> "El archivo o los datos exceden el tamaño permitido."
            415 -> "Usa un formato compatible."
            else -> "Revisa los datos e inténtalo de nuevo."
        }
        TipoProblema.SESION_INVALIDA -> "Vuelve a iniciar sesión para continuar."
        TipoProblema.DENEGADO -> "Tu cuenta no está habilitada para esta acción."
        TipoProblema.NO_ENCONTRADO -> if (operacion == OperacionHttp.SUBIR_MEDIA) {
            "No pudimos usar la reserva de la foto. Verifica tu sesión y la reserva."
        } else "No pudimos acceder a este recurso."
        TipoProblema.CONFLICTO -> "No pudimos completar la acción. Verifica el estado actual."
        TipoProblema.LIMITE -> "Espera antes de volver a intentarlo."
        TipoProblema.SERVIDOR -> "No pudimos completar la acción en este momento."
        TipoProblema.INDISPONIBLE -> "El servicio no está disponible en este momento."
        TipoProblema.RED -> "No pudimos confirmar la respuesta. Revisa tu conexión."
        TipoProblema.OTRO -> "No pudimos confirmar la acción."
    }
}

// Duración relativa al reloj monotónico que recibió la cabecera (no al fin del body).
// Se resta antes de convertir unidades; no hay multiplicación ni deadline Long del servidor.
class PlazoHttp internal constructor(val segundos: BigInteger, private val recibidoNs: Long) {
    internal fun restantes(ahoraNs: Long): BigInteger = (
        segundos - BigInteger.valueOf((ahoraNs - recibidoNs).coerceAtLeast(0) / 1_000_000_000)
    ).max(BigInteger.ZERO)
}

// Una instancia por recuperación pendiente. No ejecuta red, no habilita escritura,
// no se rearma por fallo del GET. El consumidor conserva la incertidumbre y usa T2.1
// al despachar y aplicar la lectura. Al abandonar el contexto, descartar la instancia.
class RecuperacionHttp private constructor(
    private val sesiones: SessionManager,
    private val ambito: Ambito,
    retryAfter: PlazoHttp?,
    tipo: TipoProblema?,
    getContratado: Boolean,
    private val nanoTime: () -> Long
) {
    // También permite reconciliar un 2xx que el flujo todavía no puede confirmar.
    // El consumidor decide si corresponde ese GET según el contrato de la operación.
    constructor(
        sesiones: SessionManager,
        ambito: Ambito,
        respuesta: EnverHttp.Respuesta,
        getContratado: Boolean,
        nanoTime: () -> Long = System::nanoTime
    ) : this(sesiones, ambito, respuesta.retryAfter,
        ProblemasHttp.de(respuesta, ambito.operacion)?.tipo, getContratado, nanoTime)

    constructor(
        sesiones: SessionManager,
        ambito: Ambito,
        problema: ProblemaOperacionHttp,
        getContratado: Boolean,
        nanoTime: () -> Long = System::nanoTime
    ) : this(sesiones, ambito, problema.also { require(it.operacion == ambito.operacion) }.retryAfter,
        problema.tipo, getContratado, nanoTime)

    class Ambito(
        internal val sesion: SessionManager.ContextoOperacion,
        internal val operacion: OperacionHttp,
        internal val recurso: String? = null
    )

    private val plazo = retryAfter ?: when (tipo) {
        TipoProblema.LIMITE, TipoProblema.SERVIDOR, TipoProblema.INDISPONIBLE, TipoProblema.RED ->
            PlazoHttp(BigInteger.valueOf(5), nanoTime()) // D3
        else -> null
    }
    private var getPendiente = getContratado

    private fun coincide(actual: Ambito): Boolean =
        ambito.sesion.generacion === actual.sesion.generacion &&
            ambito.operacion == actual.operacion && ambito.recurso == actual.recurso

    // Null: ámbito ajeno/caducado. Cero solo significa que terminó la espera.
    fun segundosRestantes(actual: Ambito): BigInteger? =
        if (coincide(actual) && sesiones.esVigente(actual.sesion)) restantes() else null

    private fun restantes() = plazo?.restantes(nanoTime()) ?: BigInteger.ZERO

    fun tomarGetDiferido(actual: Ambito): Boolean {
        if (!coincide(actual)) return false
        var tomar = false
        sesiones.aplicarSiVigente(actual.sesion) {
            if (getPendiente && restantes().signum() == 0) {
                getPendiente = false
                tomar = true
            }
        }
        return tomar
    }
}

// D4: ninguna de las propuestas es una política de producción confirmada.
internal enum class FormatoCorrelacion(private val patron: Regex?, private val longitud: Int = 0) {
    DESACTIVADO(null),
    UUID_CANONICO(Regex("[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}"), 36),
    HEX_ASCII_32(Regex("[0-9a-fA-F]{32}"), 32);

    fun validar(candidato: String?): CorrelacionHttp? =
        if (candidato != null && candidato.length == longitud && patron?.matches(candidato) == true) {
            CorrelacionHttp(candidato)
        } else null
}

internal class CorrelacionHttp(private val valor: String) {
    override fun equals(other: Any?): Boolean = other is CorrelacionHttp && valor == other.valor
    override fun hashCode(): Int = valor.hashCode()
    override fun toString(): String = "CorrelacionHttp(redactada)"
}

private const val MAX_ENVELOPE = 16_384

// Lexer acotado de objeto JSON completo. Para code conserva la semántica T2.2;
// para traceId exige además el envelope de error con los campos requeridos de C2.
private class CampoDeProblema(private val body: String?, private val statusEnvelope: Int? = null) {
    private var pos = 0
    private val campo = if (statusEnvelope == null) "code" else "traceId"
    private var encontrado: String? = null
    private val pendientes = statusEnvelope?.let { mutableSetOf("type", "title", "status", "code", "traceId") }
    private val clavesEnvelope = statusEnvelope?.let { mutableSetOf<String>() }

    fun leer(): String? {
        if (body == null || body.length > MAX_ENVELOPE || !objeto(0) || !fin()) return null
        if (pendientes?.isNotEmpty() == true) return null
        return encontrado
    }

    private fun espacios() {
        while (body?.getOrNull(pos) in listOf(' ', '\t', '\r', '\n')) pos++
    }

    private fun fin(): Boolean {
        espacios()
        return pos == body?.length
    }

    private fun tomar(c: Char): Boolean {
        espacios()
        if (body?.getOrNull(pos) != c) return false
        pos++
        return true
    }

    private fun token(regex: Regex): String? {
        espacios()
        val token = regex.matchAt(body ?: return null, pos)?.value ?: return null
        pos += token.length
        return token
    }

    private fun objeto(nivel: Int): Boolean {
        if (!tomar('{')) return false
        if (tomar('}')) return true
        do {
            val clave = token(CADENA) ?: return false
            if (!tomar(':')) return false
            val nombre = if (nivel == 0) decodificar(clave) else null
            if (nombre != null && clavesEnvelope?.add(nombre) == false) return false
            when {
                nombre != null && nombre == campo -> {
                    if (encontrado != null) return false
                    encontrado = token(CADENA)?.let(::decodificar) ?: return false
                    pendientes?.remove(nombre)
                }
                nombre != null && pendientes?.remove(nombre) == true -> {
                    if (nombre == "status") {
                        if (token(ESCALAR)?.toIntOrNull() != statusEnvelope) return false
                    } else if (token(CADENA) == null) return false
                }
                statusEnvelope != null && nombre in listOf("detail", "instance") -> {
                    if (token(CADENA) == null && token(NULO) == null) return false
                }
                statusEnvelope != null && nombre == "errors" -> if (!errores()) return false
                !valor(nivel + 1) -> return false
            }
        } while (tomar(','))
        return tomar('}')
    }

    private fun errores(): Boolean {
        if (token(NULO) != null) return true
        if (!tomar('{')) return false
        if (tomar('}')) return true
        val campos = mutableSetOf<String>()
        do {
            val campo = token(CADENA)?.let(::decodificar) ?: return false
            if (!campos.add(campo) || !tomar(':') || !tomar('[')) return false
            if (!tomar(']')) {
                do { if (token(CADENA) == null) return false } while (tomar(','))
                if (!tomar(']')) return false
            }
        } while (tomar(','))
        return tomar('}')
    }

    private fun valor(nivel: Int): Boolean {
        if (nivel > 16) return false
        espacios()
        return when (body?.getOrNull(pos)) {
            '{' -> objeto(nivel)
            '[' -> {
                pos++
                if (tomar(']')) return true
                do { if (!valor(nivel + 1)) return false } while (tomar(','))
                tomar(']')
            }
            '"' -> token(CADENA) != null
            else -> token(ESCALAR) != null
        }
    }

    private fun decodificar(token: String) = JsonLite.stringField("{\"v\":$token}", "v")

    companion object {
        private val NULO = Regex("null")
        private val CADENA = Regex(""""(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+"""")
        private val ESCALAR = Regex("""true|false|null|-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")
    }
}

/**
 * Evidencia SANITIZADA de una respuesta de error para diagnóstico de desarrollo: ¿es el envelope de
 * error de la API (code reconocible) o algo distinto (intermediario/HTML)? No incluye cuerpo ni URLs.
 */
internal fun evidenciaDeError(respuesta: EnverHttp.Respuesta): String {
    val body = (respuesta.resultado as? AuthApi.Resultado.Http)?.body
    val code = CampoDeProblema(body).leer()?.takeIf { Regex("[a-z_]{3,40}").matches(it) }
    return "envelope_api=${if (code != null) "si" else "no"} code=${code ?: "-"} " +
        "traceId=${if (respuesta.correlacion != null) "si" else "no"} retryAfter=${if (respuesta.retryAfter != null) "si" else "no"}"
}
