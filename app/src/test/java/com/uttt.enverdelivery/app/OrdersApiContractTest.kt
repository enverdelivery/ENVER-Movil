package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAviso
import com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

// FT-12 T2.1 · Contrato de OrdersApi (guía §15–§16, §17, §20, §21) con
// doble de TransporteHttp: método/ruta/query, Bearer, parseo defensivo de
// {items,nextCursor} (feed sin status), detalle con location nullable,
// cancel con body null y errores clasificados sin éxito falso.
class OrdersApiContractTest {

    private class Llamada(
        val metodo: String,
        val op: String,
        val path: String,
        val jsonBody: String?,
        val accessToken: String?
    )

    private class TransporteFalso(
        private val respuesta: EnverHttp.Respuesta
    ) : TransporteHttp {
        val llamadas = mutableListOf<Llamada>()

        private fun registrar(
            metodo: String,
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?
        ): EnverHttp.Respuesta {
            llamadas.add(Llamada(metodo, op, path, jsonBody, accessToken))
            return respuesta
        }

        override fun get(op: String, path: String, accessToken: String?) =
            registrar("GET", op, path, null, accessToken)

        override fun post(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String>
        ) = registrar("POST", op, path, jsonBody, accessToken)

        override fun put(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?,
            extras: Map<String, String>
        ) = registrar("PUT", op, path, jsonBody, accessToken)

        override fun patch(
            op: String,
            path: String,
            jsonBody: String?,
            accessToken: String?
        ) = registrar("PATCH", op, path, jsonBody, accessToken)

        override fun delete(
            op: String,
            path: String,
            accessToken: String?
        ) = registrar("DELETE", op, path, null, accessToken)
    }

    private fun ok(code: Int, body: String?) =
        EnverHttp.Respuesta(AuthApi.Resultado.Ok(code, body))

    private fun http(code: Int, body: String?, retryAfter: Int? = null) =
        EnverHttp.Respuesta(AuthApi.Resultado.Http(code, body), retryAfter)

    private fun red(tipo: AuthApi.TipoRed) =
        EnverHttp.Respuesta(AuthApi.Resultado.Red(tipo))

    private fun api(respuesta: EnverHttp.Respuesta): Pair<OrdersApi, TransporteFalso> {
        val transporte = TransporteFalso(respuesta)
        return OrdersApi(transporte) to transporte
    }

    private val avisoA = "10000000-0000-0000-0000-000000000001"
    private val avisoB = "10000000-0000-0000-0000-000000000002"

    @Test fun avisoSoloAdmite200CompletoConIdSuperiorExacto() {
        val correcto = """{"id":"$avisoA","status":"Publicado"}"""
        val (api, _) = api(ok(200, correcto))
        assertEquals(avisoA, api.detalleDeAviso(ok(200, correcto), avisoA)?.id)
        for (r in listOf(
            ok(201, correcto), ok(200, correcto.dropLast(1)), ok(200, """{"status":"Publicado"}"""),
            ok(200, correcto.replace(avisoA, avisoB)),
            ok(200, """{"location":{"id":"$avisoA"},"status":"Publicado"}"""),
            ok(200, """{"id":"$avisoA","id":"$avisoB","status":"Publicado"}""")
        )) assertNull(api.detalleDeAviso(r, avisoA))
        assertNull(api.vinculoDeAviso(ok(200, """{"items":[{"nested":{"id":"$avisoA"}}]}"""), avisoA))
    }

    @Test fun avisoPublicadoAbreFueraDelFeedConUnaSolaLectura() = runBlocking {
        val (api, transporte) = api(ok(200, """{"id":"$avisoA","status":"Publicado"}"""))
        val sesiones = sesionesAvisoFixture()
        val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
        val r = repo.resolverAviso(checkNotNull(sesiones.capturarOperacion()), avisoA, false) { true }
        assertEquals(avisoA, (r as ResultadoAviso.Abierto).pedido.id)
        assertEquals(listOf("/api/v1/orders/$avisoA"), transporte.llamadas.map { it.path })
    }

    @Test fun avisoNoAbreCon403404OEstadoNoVisible() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        for (r in listOf(http(403, "{}"), http(404, "{}"),
            ok(200, """{"id":"$avisoA","status":"Desconocido"}"""),
            ok(200, """{"id":"$avisoA","status":"Cancelado"}""")
        )) {
            val (api, transporte) = api(r)
            val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
            assertEquals(ResultadoAviso.NoDisponible, repo.resolverAviso(contexto, avisoA, false) { true })
            assertEquals(1, transporte.llamadas.size)
            assertTrue(sesiones.esVigente(contexto))
        }
    }

    @Test fun avisoTitularYAsignacionUsanListasPrivadasConElMismoBearer() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val peticiones = CopyOnWriteArrayList<List<Any?>>()
        try {
            servidor.createContext("/api/v1/orders/") { intercambio ->
                intercambio.use {
                    val uri = it.requestURI
                    peticiones += listOf(it.requestMethod, uri.toString(), it.requestBody.use { b -> b.readBytes().size },
                        it.requestHeaders.getFirst("Authorization"))
                    val json = when (uri.path.substringAfterLast('/')) {
                        avisoA -> """{"id":"$avisoA","status":"Aceptado"}"""
                        "mine" -> """{"items":[{"id":"$avisoB"}],"nextCursor":null}"""
                        "assigned-to-me" -> if (uri.rawQuery.contains("&cursor=")) {
                            """{"items":[{"id":"$avisoA"}],"nextCursor":null}"""
                        } else """{"items":[{"id":"$avisoB"}],"nextCursor":"p&x"}"""
                        else -> error("Ruta no autorizada en fixture")
                    }
                    val bytes = json.toByteArray()
                    it.sendResponseHeaders(200, bytes.size.toLong())
                    it.responseBody.use { b -> b.write(bytes) }
                }
            }
            servidor.start()
            val repo = ApiPedidoSolicitanteRepository(ordersApi = OrdersApi(EnverHttp(
                baseUrl = "http://127.0.0.1:${servidor.address.port}", allowInsecureHttpForTests = true
            )), sesiones = sesiones)
            assertEquals(ResultadoAviso.NoDisponible, repo.resolverAviso(contexto, avisoA, true) { true })
            assertEquals(avisoA, (repo.resolverAviso(contexto, avisoA, false) { true } as ResultadoAviso.Abierto).pedido.id)
            assertEquals(listOf(avisoA, "mine?limit=50", avisoA, "assigned-to-me?limit=50", "assigned-to-me?limit=50&cursor=p%26x")
                .map { listOf("GET", "/api/v1/orders/$it", 0, "Bearer token-fixture") }, peticiones.toList())
        } finally {
            servidor.stop(0)
        }
    }

    @Test fun avisoSinVinculoPositivoNoAbreNiConfundeDosRoles() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        val rutas = mutableListOf<String>()
        val stub = TransporteFalso(ok(200, "{}"))
        val api = OrdersApi(object : TransporteHttp by stub {
            override fun get(op: String, path: String, accessToken: String?): EnverHttp.Respuesta {
                rutas += path
                return ok(200, when (path) {
                    "/api/v1/orders/$avisoA" -> """{"id":"$avisoA","status":"Aceptado"}"""
                    "/api/v1/orders/mine?limit=50" -> """{"items":[{"id":"$avisoA"}]}"""
                    "/api/v1/orders/assigned-to-me?limit=50" -> """{"items":[{"id":"$avisoB"}]}"""
                    else -> error("No consultar feed ni otro pedido")
                })
            }
        })
        val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
        assertEquals(avisoA, (repo.resolverAviso(contexto, avisoA, true) { true } as ResultadoAviso.Abierto).pedido.id)
        assertEquals(ResultadoAviso.NoDisponible, repo.resolverAviso(contexto, avisoA, false) { true })
        assertEquals(listOf("$avisoA", "mine?limit=50", "$avisoA", "assigned-to-me?limit=50")
            .map { "/api/v1/orders/$it" }, rutas)
    }

    @Test fun avisoNoDespachaVinculoSiCambiaLaSesionDuranteElDetalle() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        val rutas = mutableListOf<String>()
        val stub = TransporteFalso(ok(200, "{}"))
        val api = OrdersApi(object : TransporteHttp by stub {
            override fun get(op: String, path: String, accessToken: String?): EnverHttp.Respuesta {
                rutas += path
                sesiones.guardarSesion("token-cuenta-nueva", 60)
                return ok(200, """{"id":"$avisoA","status":"Aceptado"}""")
            }
        })
        val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
        assertEquals(ResultadoAviso.Descartado, repo.resolverAviso(contexto, avisoA, false) { true })
        assertEquals(listOf("/api/v1/orders/$avisoA"), rutas)
    }

    // ================================================================
    // GET /orders — feed paginado (guía §15–§16)
    // ================================================================

    @Test
    fun feed_parsea_items_next_cursor_sin_status() {
        val (api, transporte) = api(
            ok(
                200,
                """
                {"items":[
                  {"id":"a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
                   "category":"Comida","title":"Necesito una torta",
                   "cost":"30.00","is100PercentYours":false,
                   "requesterName":"Ana Ejemplo","rating":null,
                   "faculty":null,"imageUrl":null},
                  {"id":"b1eebc99-9c0b-4ef8-bb6d-6bb9bd380a22",
                   "category":"Papelería","title":"Cartulina",
                   "cost":"40.00","is100PercentYours":true,
                   "requesterName":"Luis","rating":4.5,
                   "faculty":"TICs","imageUrl":"https://cdn/x.jpg"}
                ],
                "nextCursor":"cursor-opaco-1"}
                """.trimIndent()
            )
        )
        val resultado = api.feed("jwt.feed.1", limit = 20, cursor = null)
        assertTrue(resultado is OrdersApi.ResultadoPagina.Ok)
        val pagina = (resultado as OrdersApi.ResultadoPagina.Ok).pagina
        assertEquals(2, pagina.items.size)
        assertEquals("a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11", pagina.items[0].id)
        assertEquals("Comida", pagina.items[0].category)
        assertEquals("Necesito una torta", pagina.items[0].title)
        assertEquals("30.00", pagina.items[0].cost)
        assertEquals(false, pagina.items[0].is100PercentYours)
        assertEquals("Ana Ejemplo", pagina.items[0].requesterName)
        assertNull(pagina.items[0].rating)
        assertNull(pagina.items[0].faculty)
        assertNull(pagina.items[0].imageUrl)
        assertEquals(true, pagina.items[1].is100PercentYours)
        assertEquals("4.5", pagina.items[1].rating)
        assertEquals("https://cdn/x.jpg", pagina.items[1].imageUrl)
        assertEquals("cursor-opaco-1", pagina.nextCursor)

        val llamada = transporte.llamadas.single()
        assertEquals("GET", llamada.metodo)
        assertEquals("/api/v1/orders?limit=20", llamada.path)
        assertEquals("jwt.feed.1", llamada.accessToken)
        assertNull(llamada.jsonBody)
    }

    @Test
    fun feed_con_cursor_lo_reutiliza_opaco_en_query() {
        val (api, transporte) = api(ok(200, """{"items":[],"nextCursor":null}"""))
        api.feed("t", limit = 10, cursor = "abc+def/ghi==")
        assertEquals(
            "/api/v1/orders?limit=10&cursor=abc+def/ghi==",
            transporte.llamadas.single().path
        )
    }

    @Test
    fun feed_limit_fuera_de_rango_se_acota_a_1_50() {
        val (api, transporte) = api(ok(200, """{"items":[]}"""))
        api.feed("t", limit = 999)
        assertTrue(transporte.llamadas.single().path.contains("limit=50"))
        api.feed("t", limit = 0)
        assertTrue(transporte.llamadas.last().path.contains("limit=1"))
    }

    @Test
    fun feed_items_vacios_y_next_cursor_null_es_ok_honesto() {
        val (api, _) = api(ok(200, """{"items":[],"nextCursor":null}"""))
        val r = api.feed("t") as OrdersApi.ResultadoPagina.Ok
        assertTrue(r.pagina.items.isEmpty())
        assertNull(r.pagina.nextCursor)
    }

    // ================================================================
    // GET /orders/mine (guía §20)
    // ================================================================

    @Test
    fun mine_usa_ruta_mine_con_limit_y_bearer() {
        val (api, transporte) = api(
            ok(200, """{"items":[{"id":"m1","title":"Mío"}],"nextCursor":null}""")
        )
        val r = api.mine("jwt.mine.1") as OrdersApi.ResultadoPagina.Ok
        assertEquals(1, r.pagina.items.size)
        assertEquals("m1", r.pagina.items[0].id)
        val llamada = transporte.llamadas.single()
        assertEquals("GET", llamada.metodo)
        assertEquals("/api/v1/orders/mine?limit=20", llamada.path)
        assertEquals("jwt.mine.1", llamada.accessToken)
    }

    // ================================================================
    // GET /orders/{id} — detalle (guía §17–§18)
    // ================================================================

    @Test
    fun detalle_parsea_status_y_location_completa() {
        val (api, transporte) = api(
            ok(
                200,
                """
                {"id":"uuid-1","status":"En camino","category":"Comida",
                 "title":"Torta","cost":"30.00","deliveryTime":"Ahora",
                 "specialInstructions":"Sin cebolla",
                 "requesterName":"Ana López",
                 "createdAt":"2026-12-03T10:00:00Z",
                 "updatedAt":"2026-12-03T10:05:00Z",
                 "mediaId":null,
                 "location":{"detail":"Edificio A","lat":20.0,"lng":-99.0,
                   "addressLabel":"Campus Central","habitualPlaceLabel":"Biblioteca"}}
                """.trimIndent()
            )
        )
        val r = api.detalle("jwt.d", "uuid-1")
        assertTrue(r is OrdersApi.ResultadoDetalle.Ok)
        val d = (r as OrdersApi.ResultadoDetalle.Ok).detalle
        assertEquals("uuid-1", d.id)
        assertEquals("En camino", d.status)
        assertEquals("Comida", d.category)
        assertEquals("Torta", d.title)
        assertEquals("30.00", d.cost)
        assertEquals("Ahora", d.deliveryTime)
        assertEquals("Sin cebolla", d.specialInstructions)
        assertEquals("Ana López", d.requesterName)
        assertEquals("Edificio A", d.locationDetail)
        assertEquals("Campus Central", d.locationAddressLabel)
        assertEquals(20.0, d.locationLat!!, 0.0001)
        assertEquals(-99.0, d.locationLng!!, 0.0001)
        assertNull(d.mediaId)

        val llamada = transporte.llamadas.single()
        assertEquals("GET", llamada.metodo)
        assertEquals("/api/v1/orders/uuid-1", llamada.path)
    }

    @Test
    fun detalle_sin_requesterName_no_inventa_nombre() {
        val (api, _) = api(
            ok(200, """{"id":"u","status":"Publicado","location":null}""")
        )
        val d = (api.detalle("t", "u") as OrdersApi.ResultadoDetalle.Ok).detalle
        assertNull(d.requesterName)
    }

    @Test fun refrescoProyectaSoloNombreSuperiorNoVacioDelDetalle200() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        for ((campo, esperado) in listOf(
            """"requesterName":"Nombre nuevo", """ to "Nombre nuevo",
            """"requesterName":"", """ to null,
            """"requesterName":" \t", """ to null,
            """"requesterName":null, """ to null,
            "" to null
        )) {
            val (api, transporte) = api(ok(200, """{$campo"id":"$avisoA","status":"Aceptado",
                "location":{"requesterName":"Dato anidado"}}"""))
            val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
            val pedido = checkNotNull(repo.refrescarDetalleRepartidor(contexto, avisoA))
            assertEquals(avisoA, pedido.id)
            assertEquals(esperado, pedido.nombreSolicitante)
            val llamada = transporte.llamadas.single()
            assertEquals("GET", llamada.metodo)
            assertEquals("/api/v1/orders/$avisoA", llamada.path)
            assertEquals("token-fixture", llamada.accessToken)
            assertNull(llamada.jsonBody)
        }
    }

    @Test fun refrescoNoAtribuyeUnNombreSiElIdNoEsElDelPedidoAbierto() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        for (campoId in listOf(""""id":"$avisoB", """, "", """"location":{"id":"$avisoA"}, """)) {
            val (api, transporte) = api(ok(200, """{$campoId"status":"Aceptado","requesterName":"Otro nombre"}"""))
            val repo = ApiPedidoSolicitanteRepository(ordersApi = api, sesiones = sesiones)
            assertNull(repo.refrescarDetalleRepartidor(contexto, avisoA))
            assertEquals("/api/v1/orders/$avisoA", transporte.llamadas.single().path)
        }
    }

    @Test
    fun detalle_location_null_no_es_error() {
        val (api, _) = api(
            ok(200, """{"id":"u","status":"Publicado","location":null}""")
        )
        val d = (api.detalle("t", "u") as OrdersApi.ResultadoDetalle.Ok).detalle
        assertNull(d.locationDetail)
        assertNull(d.locationLat)
        assertNull(d.locationLng)
        assertEquals("Publicado", d.status)
    }

    @Test
    fun detalle_id_vacio_no_abre_red() {
        val (api, transporte) = api(ok(200, "{}"))
        val r = api.detalle("t", "  ")
        assertTrue(r is OrdersApi.ResultadoDetalle.Error)
        assertEquals(
            TipoProblema.VALIDACION,
            (r as OrdersApi.ResultadoDetalle.Error).problema.tipo
        )
        assertTrue(transporte.llamadas.isEmpty())
    }

    // ================================================================
    // POST /orders/{id}/cancel — body vacío (guía §21)
    // ================================================================

    @Test
    fun cancelar_envia_post_sin_body_y_ruta_correcta() {
        val (api, transporte) = api(ok(200, "{}"))
        val r = api.cancelar("jwt.c", "uuid-9")
        assertTrue(r is OrdersApi.ResultadoCancelacion.Ok)
        val llamada = transporte.llamadas.single()
        assertEquals("POST", llamada.metodo)
        assertEquals("/api/v1/orders/uuid-9/cancel", llamada.path)
        assertNull(llamada.jsonBody)
        assertEquals("jwt.c", llamada.accessToken)
    }

    @Test
    fun cancelar_409_order_state_conflict_es_conflicto() {
        val (api, _) = api(
            http(409, """{"code":"order_state_conflict","detail":"Ya cambió."}""")
        )
        val r = api.cancelar("t", "uuid-1")
        assertTrue(r is OrdersApi.ResultadoCancelacion.Error)
        val p = (r as OrdersApi.ResultadoCancelacion.Error).problema
        assertEquals(TipoProblema.CONFLICTO, p.tipo)
        assertEquals("order_state_conflict", p.code)
        assertEquals("Ya cambió.", p.detail)
    }

    @Test
    fun cancelar_503_es_indisponible_sin_exito_falso() {
        val (api, _) = api(
            http(503, """{"code":"temporarily_unavailable",
                "detail":"El servicio no está disponible temporalmente."}""")
        )
        val r = api.cancelar("t", "uuid-1")
        assertTrue(r is OrdersApi.ResultadoCancelacion.Error)
        assertEquals(
            TipoProblema.INDISPONIBLE,
            (r as OrdersApi.ResultadoCancelacion.Error).problema.tipo
        )
    }

    @Test
    fun cancelar_401_y_red_se_clasifican() {
        val (api401, _) = api(http(401, """{"code":"authentication_failed"}"""))
        val r401 = api401.cancelar("t", "u")
        assertEquals(
            TipoProblema.SESION_INVALIDA,
            (r401 as OrdersApi.ResultadoCancelacion.Error).problema.tipo
        )

        val (apiRed, _) = api(red(AuthApi.TipoRed.CONEXION))
        val rRed = apiRed.cancelar("t", "u")
        assertTrue(rRed is OrdersApi.ResultadoCancelacion.Red)
        assertEquals(
            AuthApi.TipoRed.CONEXION,
            (rRed as OrdersApi.ResultadoCancelacion.Red).tipo
        )
    }

    @Test
    fun cancelar_id_vacio_no_abre_red() {
        val (api, transporte) = api(ok(200, "{}"))
        val r = api.cancelar("t", "")
        assertTrue(r is OrdersApi.ResultadoCancelacion.Error)
        assertTrue(transporte.llamadas.isEmpty())
    }

    @Test
    fun cancel_solicitante_envia_cero_bytes_y_devuelve_error_si_hay_conflicto() = runBlocking {
        data class Peticion(val metodo: String, val ruta: String, val bytes: Int, val autorizacion: String?)

        val id = "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"
        val peticiones = CopyOnWriteArrayList<Peticion>()
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            servidor.createContext("/") { intercambio ->
                try {
                    peticiones += Peticion(
                        intercambio.requestMethod,
                        intercambio.requestURI.toString(),
                        intercambio.requestBody.use { it.readBytes().size },
                        intercambio.requestHeaders.getFirst("Authorization")
                    )
                    val cuerpo = """{"status":409,"code":"order_state_conflict"}""".toByteArray()
                    intercambio.responseHeaders.add("Content-Type", "application/problem+json")
                    intercambio.sendResponseHeaders(409, cuerpo.size.toLong())
                    intercambio.responseBody.use { it.write(cuerpo) }
                } finally {
                    intercambio.close()
                }
            }
            servidor.start()
            val transporte = EnverHttp(
                baseUrl = "http://127.0.0.1:${servidor.address.port}",
                allowInsecureHttpForTests = true
            )
            val repo = ApiPedidoSolicitanteRepository(
                ordersApi = OrdersApi(transporte),
                tokenProvider = { "token-fixture" }
            )

            val resultado = repo.cancelar(id, motivo = "Otro motivo", detalle = "Solo local")

            assertTrue(resultado is ResultadoCancelacion.Error)
            assertEquals(
                listOf(Peticion("POST", "/api/v1/orders/$id/cancel", 0, "Bearer token-fixture")),
                peticiones.toList()
            )
        } finally {
            servidor.stop(0)
        }
    }

    @Test
    fun repartidor_real_no_envia_cancel_ni_transiciones_demo() = runBlocking {
        val transporte = TransporteFalso(ok(200, "{}"))
        val repo = ApiPedidoSolicitanteRepository(
            ordersApi = OrdersApi(transporte),
            deliveryApi = DeliveryApi(transporte),
            tokenProvider = { "token-fixture" }
        )

        assertEquals(
            ResultadoCancelacion.SinContrato,
            repo.cancelarRepartidor("uuid-1", motivo = "Otro motivo", detalle = "Solo local")
        )
        assertEquals(ResultadoRecepcion.SinContrato, repo.marcarConsiguiendo("uuid-1"))
        assertEquals(ResultadoRecepcion.SinContrato, repo.marcarProductoConseguido("uuid-1"))
        assertTrue("El repositorio real no debe emitir ninguna solicitud", transporte.llamadas.isEmpty())
    }

    // ================================================================
    // Errores de feed/mine
    // ================================================================

    @Test
    fun feed_503_y_401_se_clasifican_sin_exito_falso() {
        val (api503, _) = api(
            http(503, """{"code":"temporarily_unavailable"}""")
        )
        val r503 = api503.feed("t")
        assertTrue(r503 is OrdersApi.ResultadoPagina.Error)
        assertEquals(
            TipoProblema.INDISPONIBLE,
            (r503 as OrdersApi.ResultadoPagina.Error).problema.tipo
        )

        val (api401, _) = api(http(401, """{"code":"authentication_failed"}"""))
        val r401 = api401.mine("t")
        assertEquals(
            TipoProblema.SESION_INVALIDA,
            (r401 as OrdersApi.ResultadoPagina.Error).problema.tipo
        )
    }

    @Test
    fun feed_429_conserva_retry_after() {
        val (api, _) = api(http(429, """{"detail":"slow"}""", retryAfter = 20))
        val r = api.feed("t") as OrdersApi.ResultadoPagina.Error
        assertEquals(TipoProblema.LIMITE, r.problema.tipo)
        assertEquals(20, r.problema.retryAfterSegundos)
    }

    @Test
    fun feed_red_es_tipo_red() {
        val (api, _) = api(red(AuthApi.TipoRed.TIMEOUT))
        val r = api.feed("t")
        assertTrue(r is OrdersApi.ResultadoPagina.Red)
        assertEquals(
            AuthApi.TipoRed.TIMEOUT,
            (r as OrdersApi.ResultadoPagina.Red).tipo
        )
    }

    @Test
    fun detalle_503_no_inventa_estado() {
        val (api, _) = api(http(503, """{"code":"temporarily_unavailable"}"""))
        val r = api.detalle("t", "uuid-x")
        assertTrue(r is OrdersApi.ResultadoDetalle.Error)
        assertFalse(r is OrdersApi.ResultadoDetalle.Ok)
    }
}
