package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite

// Cliente de delivery y calificación (guía §22–§24, §27).
// Transiciones: Bearer, {id} UUID, SIN body JSON, SIN Idempotency-Key;
// respuesta OrderDetail (status). assigned-to-me → {items,nextCursor}.
// rating: body {score:int 1–5, comment?:≤500} → 201 (repetición idéntica 200).
class DeliveryApi(
    private val transporte: TransporteHttp = EnverHttp()
) {

    data class DetalleEntregaDto(
        val id: String?,
        val status: String?,
        /** OrderDetail.cost (importe F2) — presente en increase-reward. */
        val cost: String? = null
    )

    sealed class ResultadoEntrega {
        data class Ok(val detalle: DetalleEntregaDto) : ResultadoEntrega()
        data class Error(val problema: ProblemaHttp) : ResultadoEntrega()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoEntrega()
    }

    sealed class ResultadoPagina {
        data class Ok(val items: List<OrdersApi.ItemFeedDto>, val nextCursor: String?) :
            ResultadoPagina()
        data class Error(val problema: ProblemaHttp) : ResultadoPagina()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoPagina()
    }

    sealed class ResultadoCalificacion {
        data class Ok(val id: String?, val score: Int?) : ResultadoCalificacion()
        data class Error(val problema: ProblemaHttp) : ResultadoCalificacion()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoCalificacion()
    }

    sealed class ResultadoReporte {
        data object Ok : ResultadoReporte()
        data class Error(val problema: ProblemaHttp) : ResultadoReporte()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoReporte()
    }

    // GET /api/v1/orders/assigned-to-me?limit=&cursor= (§22).
    // Alimenta pedidos ya aceptados por el rescatista.
    fun assignedToMe(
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
        val r = transporte.get(
            "pedidosAsignados",
            "$ORDERS_PATH/assigned-to-me?$query",
            accessToken
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    val crudos = JsonLite.objectArrayField(res.body, "items")
                    val items = crudos.map { item ->
                        OrdersApi.ItemFeedDto(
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
                    ResultadoPagina.Ok(items, JsonLite.stringField(res.body, "nextCursor"))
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
    }

    // Aceptar (§23): Publicado → Aceptado. Body null (0 bytes).
    fun accept(accessToken: String, idPedido: String): ResultadoEntrega =
        transicion("aceptarPedido", "accept", accessToken, idPedido)

    internal fun enviarAccept(credencial: String, id: String): EnverHttp.Respuesta =
        transporte.post("aceptarPedido", "$ORDERS_PATH/$id/accept", jsonBody = null, accessToken = credencial)

    internal fun leerTrasAccept(credencial: String, id: String): EnverHttp.Respuesta =
        transporte.get("detallePedido", "$ORDERS_PATH/$id", credencial)

    internal fun detalleDeAccept(r: EnverHttp.Respuesta, id: String): OrdersApi.DetalleDto? {
        val ok = r.resultado as? AuthApi.Resultado.Ok ?: return null
        val body = ok.body ?: return null
        if (r.httpStatus != 200 || ok.code != 200 || r.lecturaFallida || body.length > 65_536 ||
            '\uFFFD' in body) return null
        val campos = ObjetoAccept(body).leer() ?: return null
        fun texto(clave: String) = JsonLite.stringField("{\"v\":${campos[clave]}}", "v")
        if (texto("id") != id) return null
        val location = campos["location"]
        return OrdersApi.DetalleDto(
            id = id, status = texto("status") ?: return null,
            category = texto("category")?.takeIf { it.isNotBlank() } ?: return null,
            title = texto("title")?.takeIf { it.isNotBlank() } ?: return null,
            cost = texto("cost")?.takeIf { IMPORTE.matches(it) } ?: return null,
            deliveryTime = texto("deliveryTime")?.takeIf { it.isNotBlank() } ?: return null,
            specialInstructions = texto("specialInstructions"),
            createdAt = texto("createdAt"), updatedAt = texto("updatedAt"), mediaId = texto("mediaId"),
            locationDetail = JsonLite.stringField(location, "detail"),
            locationAddressLabel = JsonLite.stringField(location, "addressLabel"),
            locationLat = JsonLite.doubleField(location, "lat"),
            locationLng = JsonLite.doubleField(location, "lng"),
            requesterName = texto("requesterName"),
            imageUrl = texto("imageUrl")
        )
    }

    // POST /orders/{id}/increase-reward {incremento} + Idempotency-Key
    // obligatoria (contrato móvil §Rewards). Solo propietario en Publicado.
    fun aumentarRecompensa(
        accessToken: String,
        idPedido: String,
        incremento: String,
        idempotencyKey: String
    ): ResultadoEntrega {
        if (!uuidRecompensaValido(idPedido) || !uuidRecompensaValido(idempotencyKey)) {
            return ResultadoEntrega.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = null
                )
            )
        }
        val inc = normalizarIncremento(incremento)
        if (inc == null) {
            return ResultadoEntrega.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "incremento_invalido",
                    detail = "El incremento es obligatorio."
                )
            )
        }
        val cuerpo = JsonLite.body("incremento" to inc)
        val r = transporte.post(
            "aumentarRecompensa",
            "$ORDERS_PATH/$idPedido/increase-reward",
            jsonBody = cuerpo,
            accessToken = accessToken,
            extras = mapOf("Idempotency-Key" to idempotencyKey)
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok -> {
                val body = res.body
                val campos = if (r.httpStatus == 200 && res.code == 200 && !r.lecturaFallida &&
                    body != null && body.length <= 65_536 && '\uFFFD' !in body
                ) ObjetoAccept(body).leer() else null
                fun texto(clave: String) = JsonLite.stringField("{\"v\":${campos?.get(clave)}}", "v")
                val id = texto("id")
                val total = texto("cost")
                val status = texto("status")
                if (id.equals(idPedido, ignoreCase = true) && total != null && IMPORTE.matches(total) &&
                    total.any { it in '1'..'9' } && !status.isNullOrBlank()
                ) ResultadoEntrega.Ok(DetalleEntregaDto(id, status, total))
                else ResultadoEntrega.Error(ProblemaHttp(TipoProblema.OTRO, r.httpStatus, "recompensa_no_confirmada", null))
            }
            is AuthApi.Resultado.Http ->
                ResultadoEntrega.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                if (r.httpStatus == 401) ResultadoEntrega.Error(ProblemaHttp(TipoProblema.SESION_INVALIDA, 401, null, null))
                else ResultadoEntrega.Red(res.tipo)
        }
    }

    // POST /orders/{id}/reports {category,description} → 201 ReportDetail.
    // Solo solicitante en Aceptado/En camino/Llegué/Esperando confirmación.
    // Sin mediaId en este binario (proveedor de evidencia deshabilitado).
    fun reportar(
        accessToken: String,
        idPedido: String,
        categoria: String,
        descripcion: String
    ): ResultadoReporte {
        if (idPedido.isBlank()) {
            return ResultadoReporte.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = "Identificador de pedido vacío."
                )
            )
        }
        val cuerpo = JsonLite.body(
            "category" to categoria,
            "description" to descripcion
        )
        val r = transporte.post(
            "reportarPedido",
            "$ORDERS_PATH/$idPedido/reports",
            jsonBody = cuerpo,
            accessToken = accessToken
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) ResultadoReporte.Ok
                else ResultadoReporte.Error(
                    ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Http ->
                ResultadoReporte.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoReporte.Red(res.tipo)
        }
    }

    // Iniciar entrega (§23): Aceptado → En camino.
    fun startDelivery(accessToken: String, idPedido: String): ResultadoEntrega =
        transicion("iniciarEntrega", "start-delivery", accessToken, idPedido)

    // Llegar (§23): En camino → Llegué.
    fun arrive(accessToken: String, idPedido: String): ResultadoEntrega =
        transicion("llegarPedido", "arrive", accessToken, idPedido)

    // Solicitar confirmación (§23): Llegué → Esperando confirmación.
    fun requestCompletion(accessToken: String, idPedido: String): ResultadoEntrega =
        transicion("solicitarConfirmacion", "request-completion", accessToken, idPedido)

    // Confirmar recepción (§23/§24): Esperando → Completado. Actor: solicitante.
    fun confirmCompletion(accessToken: String, idPedido: String): ResultadoEntrega =
        transicion("confirmarRecepcion", "confirm-completion", accessToken, idPedido)

    // POST /orders/{id}/rating (§27): score integer 1–5; comment opcional ≤500.
    // Éxito solo 2xx (201 nuevo, 200 repetición idéntica). 409 honesto.
    fun calificar(
        accessToken: String,
        idPedido: String,
        score: Int,
        comment: String? = null
    ): ResultadoCalificacion {
        if (idPedido.isBlank()) {
            return ResultadoCalificacion.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = "Identificador de pedido vacío."
                )
            )
        }
        if (score !in 1..5) {
            return ResultadoCalificacion.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "score_invalido",
                    detail = "La puntuación debe estar entre 1 y 5."
                )
            )
        }
        val comentario = comment?.takeIf { it.isNotBlank() }?.take(500)
        val cuerpo = JsonLite.bodyPares(
            "score" to score.toString(),
            "comment" to comentario
        ).replace("\"score\":\"$score\"", "\"score\":$score")
        val r = transporte.post(
            "calificarPedido",
            "$ORDERS_PATH/$idPedido/rating",
            jsonBody = cuerpo,
            accessToken = accessToken
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoCalificacion.Ok(
                        id = JsonLite.stringField(res.body, "id"),
                        score = JsonLite.intField(res.body, "score")
                    )
                } else {
                    ResultadoCalificacion.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoCalificacion.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoCalificacion.Red(res.tipo)
        }
    }

    private fun transicion(
        op: String,
        sufijo: String,
        accessToken: String,
        idPedido: String
    ): ResultadoEntrega {
        if (idPedido.isBlank()) {
            return ResultadoEntrega.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "id_invalido",
                    detail = "Identificador de pedido vacío."
                )
            )
        }
        val r = transporte.post(
            op,
            "$ORDERS_PATH/$idPedido/$sufijo",
            jsonBody = null,
            accessToken = accessToken
        )
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoEntrega.Ok(
                        DetalleEntregaDto(
                            id = JsonLite.stringField(res.body, "id"),
                            status = JsonLite.stringField(res.body, "status")
                        )
                    )
                } else {
                    ResultadoEntrega.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoEntrega.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoEntrega.Red(res.tipo)
        }
    }

    companion object {
        private val IMPORTE = Regex("[0-9]{1,5}\\.[0-9]{2}")
        private val UUID_RECOMPENSA = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
        private val DELTA_RECOMPENSA = Regex("[0-9]+(?:\\.[0-9]{1,2})?")

        internal fun uuidRecompensaValido(id: String): Boolean =
            UUID_RECOMPENSA.matches(id) && id != "00000000-0000-0000-0000-000000000000"

        internal fun normalizarIncremento(valor: String): String? {
            if (valor.length > 128 || !DELTA_RECOMPENSA.matches(valor)) return null
            val entero = valor.substringBefore('.').trimStart('0').ifEmpty { "0" }
            val decimal = valor.substringAfter('.', "").padEnd(2, '0')
            return if (entero.length <= 5 && (entero != "0" || decimal != "00")) "$entero.$decimal" else null
        }
        const val ORDERS_PATH = "/api/v1/orders"
        const val ASSIGNED_PATH = "/api/v1/orders/assigned-to-me"
    }
}

/** Valida el JSON completo antes de extraer campos superiores (sin coerción ni duplicados). */
private class ObjetoAccept(private val json: String) {
    private var i = 0

    fun leer(): Map<String, String>? {
        val campos = linkedMapOf<String, String>()
        return campos.takeIf { objeto(0, campos) && actual() == null }
    }

    private fun actual(): Char? {
        while (when (json.getOrNull(i)) { ' ', '\t', '\r', '\n' -> true; else -> false }) i++
        return json.getOrNull(i)
    }

    private fun tomar(c: Char): Boolean = (actual() == c).also { if (it) i++ }

    private fun token(patron: Regex): String? {
        actual()
        return patron.matchAt(json, i)?.value?.also { i += it.length }
    }

    private fun objeto(nivel: Int, campos: MutableMap<String, String> = hashMapOf()): Boolean {
        if (!tomar('{')) return false
        if (tomar('}')) return true
        do {
            val clave = token(CADENA) ?: return false
            val nombre = JsonLite.stringField("{\"v\":$clave}", "v") ?: return false
            if (nombre in campos || !tomar(':')) return false
            actual()
            val inicio = i
            if (!valor(nivel + 1)) return false
            campos[nombre] = json.substring(inicio, i)
        } while (tomar(','))
        return tomar('}')
    }

    private fun valor(nivel: Int): Boolean {
        if (nivel > 16) return false
        return when (actual()) {
            '{' -> objeto(nivel)
            '[' -> {
                i++
                if (tomar(']')) return true
                do { if (!valor(nivel + 1)) return false } while (tomar(','))
                tomar(']')
            }
            '"' -> token(CADENA) != null
            else -> token(PRIMITIVO) != null
        }
    }

    companion object {
        private val CADENA = Regex(""""(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+"""" )
        private val PRIMITIVO = Regex("""(?:true|false|null|-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)""")
    }
}
