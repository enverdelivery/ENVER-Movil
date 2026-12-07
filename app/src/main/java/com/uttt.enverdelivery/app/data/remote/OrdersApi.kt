package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite
import java.net.URLEncoder

// Cliente de pedidos (guía §15–§16, §17 detalle, §20 mine, §21 cancel).
// Feed/mine devuelven {items,nextCursor}; el feed NO lleva status (§15).
// Cancelar es POST con body vacío (0 bytes), sin motivo (§21).
// DTOs defensivos: campos ausentes o null se conservan como null.
class OrdersApi(
    private val transporte: TransporteHttp = EnverHttp()
) {

    data class ItemFeedDto(
        val id: String?,
        val category: String?,
        val title: String?,
        val cost: String?,
        val is100PercentYours: Boolean?,
        val requesterName: String?,
        val rating: String?,
        val faculty: String?,
        val imageUrl: String?,
        // Presente en mine/detalle cuando el backend lo envía; el feed
        // público NO lo trae (§15). null = desconocido (no inventar).
        val status: String?,
        /** updatedAt de OrderSummary (UTC ISO-8601); base de rachas y estadísticas. */
        val updatedAt: String? = null
    )

    data class PaginaDto(
        val items: List<ItemFeedDto>,
        val nextCursor: String?
    )

    data class DetalleDto(
        val id: String?,
        val status: String?,
        val category: String?,
        val title: String?,
        val cost: String?,
        val deliveryTime: String?,
        val specialInstructions: String?,
        val createdAt: String?,
        val updatedAt: String?,
        val mediaId: String?,
        val locationDetail: String?,
        val locationAddressLabel: String?,
        val locationLat: Double?,
        val locationLng: Double?,
        /** OrderDetail.requesterName (contrato): nombre real del solicitante. */
        val requesterName: String?,
        /** OrderDetail.imageUrl: URL de la foto devuelta por el servidor (no ruta local). */
        val imageUrl: String? = null
    )

    sealed class ResultadoPagina {
        data class Ok(val pagina: PaginaDto) : ResultadoPagina()
        data class Error(val problema: ProblemaHttp) : ResultadoPagina()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoPagina()
    }

    sealed class ResultadoDetalle {
        data class Ok(val detalle: DetalleDto) : ResultadoDetalle()
        data class Error(val problema: ProblemaHttp) : ResultadoDetalle()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoDetalle()
    }

    sealed class ResultadoCancelacion {
        data object Ok : ResultadoCancelacion()
        data class Error(val problema: ProblemaHttp) : ResultadoCancelacion()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoCancelacion()
    }

    // GET /api/v1/orders?limit=&cursor= — cursor opaco tal cual (§16).
    // limit 1–50; sin page/offset.
    fun feed(
        accessToken: String,
        limit: Int = 20,
        cursor: String? = null
    ): ResultadoPagina {
        val limite = limit.coerceIn(1, 50)
        val query = buildString {
            append("limit=").append(limite)
            if (!cursor.isNullOrEmpty()) {
                append("&cursor=").append(cursor)
            }
        }
        return mapearPagina(
            transporte.get("feedPedidos", "$ORDERS_PATH?$query", accessToken)
        )
    }

    // GET /api/v1/orders/mine — listado del usuario con limit/cursor (§20).
    fun mine(
        accessToken: String,
        limit: Int = 20,
        cursor: String? = null
    ): ResultadoPagina {
        val limite = limit.coerceIn(1, 50)
        val query = buildString {
            append("limit=").append(limite)
            if (!cursor.isNullOrEmpty()) {
                append("&cursor=").append(cursor)
            }
        }
        return mapearPagina(
            transporte.get("misPedidos", "$MINE_PATH?$query", accessToken)
        )
    }

    // GET /api/v1/orders/{id} — detalle con status (§17). location puede
    // ser null para quien no participa: no es error.
    fun detalle(accessToken: String, idPedido: String): ResultadoDetalle {
        if (idPedido.isBlank()) {
            return ResultadoDetalle.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = "Identificador de pedido vacío."
                )
            )
        }
        return mapearDetalle(
            transporte.get("detallePedido", "$ORDERS_PATH/$idPedido", accessToken)
        )
    }

    // Aviso y refresco del repartidor comparten la lectura exacta del detalle.
    internal fun leerDetalleAviso(token: String, id: String): EnverHttp.Respuesta =
        leerDetalleExacto(token, id)

    internal fun leerDetalleExacto(token: String, id: String): EnverHttp.Respuesta =
        transporte.get("detallePedido", "$ORDERS_PATH/$id", token)

    internal fun detalleDeAviso(respuesta: EnverHttp.Respuesta, id: String): DetalleDto? =
        detalleExacto(respuesta, id)

    internal fun detalleExacto(respuesta: EnverHttp.Respuesta, id: String): DetalleDto? {
        val body = cuerpoAviso(respuesta) ?: return null
        val campos = JsonAviso(body).objeto() ?: return null
        val idLeido = textoAviso(campos["id"]) ?: return null
        if (!idLeido.equals(id, ignoreCase = true)) return null
        val status = textoAviso(campos["status"]) ?: return null
        return parsearDetalle(body).copy(
            id = idLeido,
            status = status,
            requesterName = textoAviso(campos["requesterName"])?.takeIf { it.isNotBlank() }
        )
    }

    internal fun leerVinculoAviso(token: String, delSolicitante: Boolean, cursor: String?): EnverHttp.Respuesta {
        val ruta = if (delSolicitante) MINE_PATH else "$ORDERS_PATH/assigned-to-me"
        val query = cursor?.let { "&cursor=${URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        val op = if (delSolicitante) "misPedidos" else "pedidosAsignados"
        return transporte.get(op, "$ruta?limit=50$query", token)
    }

    internal class VinculoAviso(val encontrado: Boolean, val cursor: String?)

    internal fun vinculoDeAviso(respuesta: EnverHttp.Respuesta, id: String): VinculoAviso? {
        val campos = JsonAviso(cuerpoAviso(respuesta) ?: return null).objeto() ?: return null
        val items = JsonAviso(campos["items"] ?: return null).array() ?: return null
        val ids = items.map {
            val item = JsonAviso(it).objeto() ?: return null
            textoAviso(item["id"]) ?: return null
        }
        val cursor = campos["nextCursor"].takeUnless { it == "null" }
        val siguiente = if (cursor == null) null else textoAviso(cursor) ?: return null
        return VinculoAviso(ids.any { it.equals(id, ignoreCase = true) }, siguiente?.takeIf { it.isNotEmpty() })
    }

    private fun cuerpoAviso(r: EnverHttp.Respuesta): String? {
        val ok = r.resultado as? AuthApi.Resultado.Ok ?: return null
        return ok.body?.takeIf { r.httpStatus == 200 && ok.code == 200 && !r.lecturaFallida && '\uFFFD' !in it }
    }

    // POST /api/v1/orders/{id}/cancel — body vacío, sin motivo (§21).
    // Solo el propietario y solo en Publicado; 409 order_state_conflict.
    fun cancelar(accessToken: String, idPedido: String): ResultadoCancelacion {
        if (idPedido.isBlank()) {
            return ResultadoCancelacion.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = "Identificador de pedido vacío."
                )
            )
        }
        val r = transporte.post(
            "cancelarPedido",
            "$ORDERS_PATH/$idPedido/$CANCEL_PATH_SUFFIX",
            jsonBody = null,
            accessToken = accessToken
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoCancelacion.Ok
                } else {
                    ResultadoCancelacion.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoCancelacion.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoCancelacion.Red(res.tipo)
        }
    }

    private fun mapearPagina(r: EnverHttp.Respuesta): ResultadoPagina =
        when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoPagina.Ok(parsearPagina(res.body))
                } else {
                    ResultadoPagina.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoPagina.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoPagina.Red(res.tipo)
        }

    private fun mapearDetalle(r: EnverHttp.Respuesta): ResultadoDetalle =
        when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoDetalle.Ok(parsearDetalle(res.body))
                } else {
                    ResultadoDetalle.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoDetalle.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoDetalle.Red(res.tipo)
        }

    private fun parsearPagina(body: String?): PaginaDto {
        val crudos = JsonLite.objectArrayField(body, "items")
        val items = crudos.map { item ->
            ItemFeedDto(
                id = JsonLite.stringField(item, "id"),
                category = JsonLite.stringField(item, "category"),
                title = JsonLite.stringField(item, "title"),
                cost = JsonLite.stringField(item, "cost"),
                is100PercentYours = JsonLite.boolField(item, "is100PercentYours"),
                requesterName = JsonLite.stringField(item, "requesterName"),
                rating = JsonLite.rawField(item, "rating"),
                faculty = JsonLite.stringField(item, "faculty"),
                imageUrl = JsonLite.stringField(item, "imageUrl"),
                status = JsonLite.stringField(item, "status"),
                updatedAt = JsonLite.stringField(item, "updatedAt")
            )
        }
        return PaginaDto(
            items = items,
            nextCursor = JsonLite.stringField(body, "nextCursor")
        )
    }

    private fun parsearDetalle(body: String?): DetalleDto {
        val location = JsonLite.rawObjectField(body, "location")
        return DetalleDto(
            id = JsonLite.stringField(body, "id"),
            status = JsonLite.stringField(body, "status"),
            category = JsonLite.stringField(body, "category"),
            title = JsonLite.stringField(body, "title")
                ?: JsonLite.stringField(body, "orderTitle"),
            cost = JsonLite.stringField(body, "cost")
                ?: JsonLite.stringField(body, "tarifa"),
            deliveryTime = JsonLite.stringField(body, "deliveryTime"),
            specialInstructions = JsonLite.stringField(body, "specialInstructions"),
            createdAt = JsonLite.stringField(body, "createdAt"),
            updatedAt = JsonLite.stringField(body, "updatedAt"),
            mediaId = JsonLite.stringField(body, "mediaId"),
            locationDetail = JsonLite.stringField(location, "detail"),
            locationAddressLabel = JsonLite.stringField(location, "addressLabel"),
            locationLat = JsonLite.doubleField(location, "lat"),
            locationLng = JsonLite.doubleField(location, "lng"),
            requesterName = JsonLite.stringField(body, "requesterName"),
            imageUrl = JsonLite.stringField(body, "imageUrl")
        )
    }

    companion object {
        const val ORDERS_PATH = "/api/v1/orders"
        const val MINE_PATH = "/api/v1/orders/mine"
        // Sufijo de cancel: "/cancel" tras el id (guía §21).
        const val CANCEL_PATH_SUFFIX = "cancel"
    }
}

private fun textoAviso(raw: String?): String? = JsonLite.stringField("{\"v\":$raw}", "v")

// Conserva valores crudos para no confundir IDs anidados ni duplicados con
// evidencia de identidad en las lecturas exactas de detalle y vínculo.
private class JsonAviso(private val body: String) {
    private var i = 0

    fun objeto(): Map<String, String>? = leerObjeto(0)?.takeIf { fin() }
    fun array(): List<String>? = leerArray(0)?.takeIf { fin() }

    private fun espacios() { while (i < body.length && body[i] in " \t\r\n") i++ }
    private fun fin(): Boolean { espacios(); return i == body.length }
    private fun tomar(c: Char): Boolean {
        espacios()
        if (body.getOrNull(i) != c) return false
        i++
        return true
    }

    private fun token(patron: Regex): String? {
        val t = patron.matchAt(body, i) ?: return null
        i += t.value.length
        return t.value
    }

    private fun valor(nivel: Int): String? {
        if (nivel > 32) return null
        espacios()
        val inicio = i
        when (body.getOrNull(i)) {
            '{' -> leerObjeto(nivel) ?: return null
            '[' -> leerArray(nivel) ?: return null
            '"' -> token(CADENA) ?: return null
            else -> token(ESCALAR) ?: return null
        }
        return body.substring(inicio, i)
    }

    private fun leerObjeto(nivel: Int): Map<String, String>? {
        if (!tomar('{')) return null
        val campos = mutableMapOf<String, String>()
        if (!tomar('}')) {
            do {
                espacios()
                val clave = textoAviso(token(CADENA) ?: return null) ?: return null
                if (!tomar(':') || clave in campos) return null
                campos[clave] = valor(nivel + 1) ?: return null
            } while (tomar(','))
            if (!tomar('}')) return null
        }
        return campos
    }

    private fun leerArray(nivel: Int): List<String>? {
        if (!tomar('[')) return null
        val items = mutableListOf<String>()
        if (!tomar(']')) {
            do { items.add(valor(nivel + 1) ?: return null) } while (tomar(','))
            if (!tomar(']')) return null
        }
        return items
    }

    companion object {
        private val CADENA = Regex(""""(?:[^"\\\x00-\x1F]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+"""")
        private val ESCALAR = Regex("""true|false|null|-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")
    }
}
