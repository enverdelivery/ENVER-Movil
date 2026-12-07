package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.session.SessionManager
import java.util.UUID

/** C2: una cadena reserva → PUT; nunca expone el ID de una reserva sin confirmar. */
class MediaApi internal constructor(
    private val http: EnverHttp,
    private val sesiones: SessionManager,
    private val nanoTime: () -> Long = System::nanoTime
) {
    sealed interface Resultado {
        data class Confirmada(val mediaId: UUID) : Resultado
        data class Fallo(val problema: ProblemaOperacionHttp) : Resultado
        data object RespuestaInvalida : Resultado
        data object ReservaVencida : Resultado
        data object SesionNoVigente : Resultado
        data object SesionRechazada : Resultado
    }

    /**
     * Diagnóstico técnico de la ÚLTIMA operación (sin tokens, URLs ni contenido): etapa, HTTP,
     * motivo, MIME, bytes y duración. Permite distinguir si falla la reserva, la subida o la
     * interpretación de la respuesta; solo va al registro de desarrollo (nunca a la interfaz).
     */
    @Volatile var ultimoDiagnostico: String? = null
        private set

    private fun diag(etapa: String, http: Int?, motivo: String, foto: FotoPublicacion, inicio: Long, resp: EnverHttp.Respuesta? = null) {
        val op = if (etapa == "reserva") "POST /api/v1/media/presign" else "PUT /api/v1/media/{id}/upload"
        val ev = if (resp != null && http != null && http !in 200..299) " " + evidenciaDeError(resp) else ""
        ultimoDiagnostico = "op=$op host=${this.http.hostDestino} etapa=$etapa http=${http ?: "-"} motivo=$motivo$ev mime=${foto.contentType} " +
            "bytes=${foto.longitud} ms=${(nanoTime() - inicio) / 1_000_000}"
    }

    private fun motivoDe(r: Resultado, resp: EnverHttp.Respuesta): String = when (r) {
        is Resultado.Fallo -> "${r.problema.tipo}${r.problema.conflicto?.let { "/" + it.code } ?: ""}"
        Resultado.RespuestaInvalida -> "http_inesperado_${resp.httpStatus}"
        else -> r.toString()
    }

    /** Síncrono: el flujo llamador ejecuta en IO y vuelve a validar al aplicar. */
    fun reservarYSubir(contexto: SessionManager.ContextoOperacion, foto: FotoPublicacion): Resultado {
        ultimoDiagnostico = null
        val inicio = nanoTime() // Cota conservadora: la reserva no pudo empezar antes del POST.
        val reserva = sesiones.despacharSiVigente(contexto) { token ->
            http.reservarMedia(JsonLite.body("fileName" to foto.fileName, "contentType" to foto.contentType), token)
        } ?: return Resultado.SesionNoVigente
        revisarRespuesta(contexto, reserva, OperacionHttp.RESERVAR_MEDIA, 201)?.let {
            diag("reserva", reserva.httpStatus, motivoDe(it, reserva), foto, inicio, reserva); return it
        }
        val campos = leerCampos(reserva) ?: run {
            diag("reserva", reserva.httpStatus, "cuerpo_no_es_objeto_json_plano", foto, inicio)
            return Resultado.RespuestaInvalida
        }
        val idRaw = cadena(campos["mediaId"])
        val id = uuid(idRaw) ?: run {
            diag("reserva", reserva.httpStatus, "mediaId_ausente_o_no_uuid", foto, inicio)
            return Resultado.RespuestaInvalida
        }
        val ruta = EnverHttp.rutaSubidaMedia(requireNotNull(idRaw))
        // C2 solo entrega path relativo al origen. Igualdad cruda: ni URL absoluta,
        // ni authority, escape, query, fragmento o normalización de segmentos.
        if (campos.keys != CAMPOS_RESERVA || campos["expiresIn"] != "300" ||
            campos["imageUrl"] != "null" || cadena(campos["uploadMethod"]) != "PUT" ||
            cadena(campos["uploadUrl"]) != ruta
        ) {
            val motivo = when {
                campos.keys != CAMPOS_RESERVA -> "campos_distintos_al_contrato(" + campos.keys.sorted().joinToString(",") + ")"
                campos["expiresIn"] != "300" -> "expiresIn_distinto_de_300"
                campos["imageUrl"] != "null" -> "imageUrl_no_nulo"
                cadena(campos["uploadMethod"]) != "PUT" -> "uploadMethod_distinto_de_PUT"
                else -> "uploadUrl_distinta_de_la_ruta_relativa_esperada"
            }
            diag("reserva", reserva.httpStatus, motivo, foto, inicio)
            return Resultado.RespuestaInvalida
        }

        fun vencida() = nanoTime() - inicio >= TTL_NS
        if (vencida()) {
            diag("reserva", reserva.httpStatus, "reserva_vencida_antes_de_subir", foto, inicio)
            return Resultado.ReservaVencida
        }
        val subida = sesiones.despacharSiVigente(contexto) { token ->
            http.subirMedia(ruta, foto, token)
        } ?: return Resultado.SesionNoVigente
        revisarRespuesta(contexto, subida, OperacionHttp.SUBIR_MEDIA, 200)?.let {
            diag("subida", subida.httpStatus, motivoDe(it, subida), foto, inicio, subida); return it
        }
        if (vencida()) {
            diag("subida", subida.httpStatus, "reserva_vencida_tras_subir", foto, inicio)
            return Resultado.ReservaVencida
        }
        val confirmacion = leerCampos(subida)
        if (confirmacion?.keys != CAMPOS_SUBIDA || uuid(cadena(confirmacion["mediaId"])) != id) {
            diag("subida", subida.httpStatus, "http200_sin_el_mediaId_esperado(" +
                (confirmacion?.keys?.sorted()?.joinToString(",") ?: "cuerpo_no_json") + ")", foto, inicio)
            return Resultado.RespuestaInvalida
        }
        diag("subida", subida.httpStatus, "ok", foto, inicio)
        return if (sesiones.esVigente(contexto)) Resultado.Confirmada(id) else Resultado.SesionNoVigente
    }

    private fun revisarRespuesta(
        contexto: SessionManager.ContextoOperacion,
        respuesta: EnverHttp.Respuesta,
        operacion: OperacionHttp,
        esperado: Int
    ): Resultado? {
        if (sesiones.invalidarPorHttp(contexto, respuesta.httpStatus)) return Resultado.SesionRechazada
        if (!sesiones.esVigente(contexto)) return Resultado.SesionNoVigente
        ProblemasHttp.de(respuesta, operacion)?.let { return Resultado.Fallo(it) }
        return if (respuesta.httpStatus != esperado) Resultado.RespuestaInvalida else null
    }

    // DTO C2 plano, con strings/null/entero. Consumir el documento entero y
    // rechazar claves duplicadas, anidamiento y valores parcialmente leídos.
    private fun leerCampos(respuesta: EnverHttp.Respuesta): Map<String, String>? {
        val body = (respuesta.resultado as? AuthApi.Resultado.Ok)?.body ?: return null
        var i = ESPACIO.matchAt(body, 0)!!.range.last + 1
        if (body.getOrNull(i++) != '{') return null
        val campos = mutableMapOf<String, String>()
        while (true) {
            val campo = CAMPO.matchAt(body, i) ?: return null
            val clave = cadena(campo.groupValues[1]) ?: return null
            if (campos.put(clave, campo.groupValues[2]) != null) return null
            i = campo.range.last + 1
            when (body.getOrNull(i++)) {
                ',' -> continue
                '}' -> return campos.takeIf { ESPACIO.matchAt(body, i)!!.range.last + 1 == body.length }
                else -> return null
            }
        }
    }

    private fun cadena(raw: String?): String? =
        raw?.takeIf { it.startsWith('"') }?.let { JsonLite.stringField("{\"v\":$it}", "v") }

    private fun uuid(raw: String?): UUID? = raw?.takeIf(FORMATO_UUID::matches)
        ?.let(UUID::fromString)?.takeUnless { it == UUID(0, 0) }

    private companion object {
        const val TTL_NS = 300_000_000_000L
        val FORMATO_UUID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val CAMPOS_RESERVA = setOf("mediaId", "expiresIn", "imageUrl", "uploadMethod", "uploadUrl")
        val CAMPOS_SUBIDA = setOf("mediaId")
        const val WS = "[ \\t\\r\\n]*+"
        const val STRING = """"(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+""""
        val ESPACIO = Regex(WS)
        val CAMPO = Regex("$WS($STRING)$WS:$WS($STRING|null|(?:0|[1-9][0-9]*+))$WS")
    }
}
