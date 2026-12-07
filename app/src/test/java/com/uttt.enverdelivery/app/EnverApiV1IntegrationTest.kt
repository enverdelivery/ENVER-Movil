package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.OrdersRepository
import com.uttt.enverdelivery.app.data.ResultadoPedido
import com.uttt.enverdelivery.app.data.pedido.AdjuntoPublicacion
import com.uttt.enverdelivery.app.data.pedido.FotoPublicacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.MediaApi
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.session.*
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class EnverApiV1IntegrationTest {
    private class Almacen : TokenStorage {
        private var actual: Session? = null
        override fun save(session: Session) { actual = session }
        override fun load() = actual
        override fun clearSession() { actual = null }
        override fun clear() = clearSession()
        override fun saveIdentity(fullName: String, email: String, id: String) = Unit
        override fun loadIdentity(): Identidad? = null
        override fun clearIdentity() = Unit
    }

    private class Peticion(val metodo: String, val ruta: String, val token: String?, val clave: String?, val bytes: ByteArray) {
        val cuerpo get() = bytes.toString(Charsets.UTF_8)
    }
    private class Respuesta(val codigo: Int, val cuerpo: String, val location: String? = null, val retryAfter: String? = null)

    private val sesion = SessionManager(Almacen()) { 1_000_000L }
    private val peticiones = CopyOnWriteArrayList<Peticion>()
    private val diagnostico = CopyOnWriteArrayList<String>()
    private lateinit var servidor: HttpServer
    private lateinit var repo: OrdersRepository
    private var relojNs = 0L
    @Volatile private var responder: (Peticion) -> Respuesta = { Respuesta(201, detalle()) }

    @Before fun configurar() {
        servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { e ->
            try {
                val p = Peticion(e.requestMethod, e.requestURI.path, e.requestHeaders.getFirst("Authorization"),
                    e.requestHeaders.getFirst("Idempotency-Key"), e.requestBody.use { it.readBytes() })
                peticiones += p
                val r = responder(p)
                r.location?.let { e.responseHeaders.add("Location", it) }
                r.retryAfter?.let { e.responseHeaders.add("Retry-After", it) }
                e.responseHeaders.add("Content-Type", "application/json")
                val bytes = r.cuerpo.toByteArray()
                e.sendResponseHeaders(r.codigo, bytes.size.toLong())
                e.responseBody.use { it.write(bytes) }
            } finally { e.close() }
        }
        servidor.start()
        val url = "http://127.0.0.1:${servidor.address.port}"
        val http = EnverHttp(url, true)
        repo = OrdersRepository(EnverApiV1(url, true, diagnostico = { diagnostico += it }), sesion,
            OrdersApi(http), MediaApi(http, sesion), nanoTime = { relojNs })
        abrirSesion()
    }

    @After fun apagar() { servidor.stop(0) }

    private fun abrirSesion() = sesion.guardarSesion(TOKEN, 900)
    private fun flujo() = repo.nuevaPublicacion(checkNotNull(sesion.capturarOperacion()))
    private fun borrador() = PedidoSolicitante("", "", "Comida", "Necesito una torta", "Sin cebolla", "30",
        "Edificio B, salón 302", tiempoEntrega = "Ahora", direccionCampus = "Campus UTTT",
        latitud = 20.0, longitud = -99.0, imageUrl = "content://local/ignorado", esDemo = false)

    @Test fun post_c2_sin_foto_omite_media_y_no_serializa_proyeccion_local() = runBlocking {
        assertEquals(ID, (flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto) as ResultadoPedido.Exito).id)
        val p = peticiones.single()
        assertEquals("POST", p.metodo)
        assertEquals("/api/v1/orders", p.ruta)
        assertEquals("Bearer $TOKEN", p.token)
        assertTrue(UUID.fromString(p.clave).toString() == p.clave)
        assertEquals("""{"selectedCategory":"Comida","orderTitle":"Necesito una torta","specialInstructions":"Sin cebolla","tarifa":"30","locationDetail":"Edificio B, salón 302","selectedAddressLabel":"Campus UTTT","deliveryTime":"Ahora","selectedLat":20.0,"selectedLng":-99.0}""", p.cuerpo)
        assertFalse(listOf("imageResId", "photoPath", "description", "imageUrl", "mediaId").any(p.cuerpo::contains))
        assertTrue(flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Exito)
        assertTrue(p.clave != peticiones.last().clave)
    }

    @Test fun reenvio_con_foto_conserva_clave_bytes_hash_y_no_reserva_de_nuevo() = runBlocking {
        responder = mediaYOrden { Respuesta(503, "{}") }
        val f = flujo()
        val r = f.publicar(borrador(), foto()) as ResultadoPedido.Incierto
        assertTrue(r.permiteReenvio)
        assertFalse(r.permiteLecturaPropia)
        assertTrue(f.conciliar() is ResultadoPedido.Incierto)
        assertTrue(f.publicar(borrador().copy(titulo = "Otro"), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Incierto)
        assertEquals(listOf("POST", "PUT", "POST"), peticiones.map { it.metodo })
        assertEquals("5", r.segundosRestantes.toString())
        assertTrue(f.reenviar() is ResultadoPedido.Incierto)
        relojNs += 5_000_000_000L
        assertEquals(3, peticiones.size)
        responder = { Respuesta(200, detalle(MEDIA)) }
        assertEquals(ID, (f.reenviar() as ResultadoPedido.Exito).id)
        f.reenviar()
        assertEquals(listOf("POST", "PUT", "POST", "POST"), peticiones.map { it.metodo })
        val (original, replay) = peticiones.takeLast(2)
        assertTrue(original.clave == replay.clave)
        assertTrue(original.bytes.contentEquals(replay.bytes))
        val sha = MessageDigest.getInstance("SHA-256")
        assertTrue(sha.digest(original.bytes).contentEquals(sha.digest(replay.bytes)))
        assertTrue(original.cuerpo.contains("\"mediaId\":\"$MEDIA\""))
        assertFalse(original.cuerpo.contains("imageUrl"))
        assertFalse(diagnostico.any { TOKEN in it || "Bearer" in it || "torta" in it || "Comida" in it || original.clave!! in it })
    }

    @Test fun put_no_confirmado_jamas_saca_post_y_omitir_exige_revision() = runBlocking {
        responder = mediaYOrden(put = """{"mediaId":"$ID"}""") { Respuesta(201, detalle()) }
        val f = flujo()
        assertTrue(f.publicar(borrador(), foto()) is ResultadoPedido.Rechazado)
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Rechazado)
        assertEquals(listOf("/api/v1/media/presign", "/api/v1/media/$MEDIA/upload"), peticiones.map { it.ruta })
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto, adjuntoRevisado = true) is ResultadoPedido.Exito)
        assertFalse(peticiones.last().cuerpo.contains("mediaId"))
    }

    @Test fun media_no_utilizable_exige_revision_antes_de_nueva_intencion() = runBlocking {
        responder = mediaYOrden { Respuesta(409, """{"code":"media_not_usable"}""") }
        val f = flujo()
        assertTrue(f.publicar(borrador(), foto()) is ResultadoPedido.Rechazado)
        f.reenviar()
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Rechazado)
        assertEquals(3, peticiones.size)
        val clave = peticiones.last().clave
        responder = { Respuesta(201, detalle()) }
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto, adjuntoRevisado = true) is ResultadoPedido.Exito)
        assertTrue(clave != peticiones.last().clave)
        assertFalse(peticiones.last().cuerpo.contains("mediaId"))
    }

    @Test fun conflicto_no_reenvia_ni_rota_clave() = runBlocking {
        responder = { Respuesta(409, """{"code":"idempotency_conflict"}""") }
        val f = flujo()
        assertEquals(ResultadoPedido.Conflicto, f.publicar(borrador(), AdjuntoPublicacion.SinFoto))
        assertEquals(ResultadoPedido.Conflicto, f.reenviar())
        assertEquals(ResultadoPedido.Conflicto, f.publicar(borrador(), foto(), adjuntoRevisado = true))
        assertEquals(1, peticiones.size)
    }

    @Test fun respuestas_invalidas_y_errores_no_contractuales_no_confirman() = runBlocking {
        val casos = listOf(Respuesta(202, detalle()), Respuesta(200, "{}"), Respuesta(201, """{"id":"$ID"}"""),
            Respuesta(200, detalle() + " basura"), Respuesta(200, detalle(MEDIA)),
            Respuesta(201, detalle(), "/api/v1/orders/$MEDIA"),
            Respuesta(200, detalle().replace(ID, "00000000-0000-0000-0000-000000000000")),
            Respuesta(409, "{}"), Respuesta(422, "{}"), Respuesta(429, "{}"))
        for (r in casos) {
            responder = { r }
            assertTrue(flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Incierto)
        }
        assertEquals(casos.size, peticiones.size)
        assertTrue(diagnostico.any { "op=crearPedido" in it && "http=429" in it })
    }

    @Test fun id_conocido_requiere_detalle_y_titularidad_sin_nuevo_post() = runBlocking {
        for (propio in listOf(true, false)) {
            peticiones.clear()
            responder = { p -> when (p.ruta) {
                "/api/v1/orders" -> if (propio) Respuesta(201, "{}", "/api/v1/orders/$ID", "9")
                    else Respuesta(200, """{"id":"$ID"}""", retryAfter = "9")
                "/api/v1/orders/$ID" -> Respuesta(200, detalle())
                else -> Respuesta(200, """{"items":[{"id":"${if (propio) ID else MEDIA}"}],"nextCursor":null}""")
            } }
            val f = flujo()
            val r = f.publicar(borrador(), AdjuntoPublicacion.SinFoto) as ResultadoPedido.Incierto
            assertTrue(r.permiteLecturaPropia)
            assertFalse(r.permiteReenvio)
            f.reenviar()
            assertEquals("9", r.segundosRestantes.toString())
            f.conciliar()
            assertEquals(1, peticiones.size)
            relojNs += 9_000_000_000L
            val leido = f.conciliar()
            if (propio) assertEquals(ID, (leido as ResultadoPedido.Exito).id)
            else assertTrue(leido is ResultadoPedido.Incierto)
            f.conciliar()
            assertEquals(listOf("/api/v1/orders", "/api/v1/orders/$ID", "/api/v1/orders/mine"), peticiones.map { it.ruta })
            assertEquals(listOf("POST", "GET", "GET"), peticiones.map { it.metodo })
        }
    }

    @Test fun sesion_obsoleta_no_envia_y_401_vigente_limpia() = runBlocking {
        val obsoleto = flujo()
        sesion.cerrarSesionLocal()
        assertEquals(ResultadoPedido.SesionNoVigente, obsoleto.publicar(borrador(), AdjuntoPublicacion.SinFoto))
        assertTrue(peticiones.isEmpty())
        abrirSesion()
        responder = { Respuesta(401, "{}") }
        assertEquals(ResultadoPedido.SesionNoVigente, flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto))
        assertFalse(sesion.haySesion())
    }

    @Test fun respuesta_tardia_mismo_bearer_no_confirma_ni_reenvia() = runBlocking {
        responder = { sesion.cerrarSesionLocal(); abrirSesion(); Respuesta(201, detalle()) }
        val f = flujo()
        assertEquals(ResultadoPedido.SesionNoVigente, f.publicar(borrador(), AdjuntoPublicacion.SinFoto))
        assertEquals(ResultadoPedido.SesionNoVigente, f.reenviar())
        assertTrue(sesion.haySesion())
        assertEquals(1, peticiones.size)
    }

    @Test fun cancelar_despues_del_post_conserva_incertidumbre_y_un_solo_reenvio() = runBlocking {
        val llego = CompletableDeferred<Unit>()
        val liberar = CountDownLatch(1)
        responder = { llego.complete(Unit); check(liberar.await(5, TimeUnit.SECONDS)); Respuesta(503, "{}") }
        val f = flujo()
        val job = launch { f.publicar(borrador(), AdjuntoPublicacion.SinFoto) }
        try {
            withTimeout(5_000) { llego.await() }
            assertEquals(ResultadoPedido.NoDisponible, f.publicar(borrador(), AdjuntoPublicacion.SinFoto))
            job.cancel()
        } finally { liberar.countDown() }
        job.join()
        assertTrue(job.isCancelled)
        assertTrue((f.publicar(borrador(), AdjuntoPublicacion.SinFoto) as ResultadoPedido.Incierto).permiteReenvio)
        relojNs += 5_000_000_000L
        assertFalse((f.reenviar() as ResultadoPedido.Incierto).permiteReenvio)
        f.reenviar()
        assertEquals(2, peticiones.size)
    }

    @Test fun red_caida_es_incierta_y_diagnostica_sin_datos() = runBlocking {
        servidor.stop(0)
        assertTrue(flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Incierto)
        assertTrue(diagnostico.any { "op=crearPedido" in it && "fallo=" in it })
    }

    @Test fun rechazo_del_replay_no_habilita_una_clave_distinta() = runBlocking {
        responder = { Respuesta(503, "{}", retryAfter = "0") }
        val f = flujo()
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Incierto)
        responder = { Respuesta(403, "{}") }
        assertFalse((f.reenviar() as ResultadoPedido.Incierto).permiteReenvio)
        assertTrue(f.publicar(borrador(), foto(), adjuntoRevisado = true) is ResultadoPedido.Incierto)
        assertTrue(sesion.haySesion())
        assertEquals(2, peticiones.size)
        assertTrue(peticiones[0].clave == peticiones[1].clave)
    }

    @Test fun rechazo_concluyente_sin_foto_exige_revision_y_conserva_sesion() = runBlocking {
        responder = { Respuesta(403, "{}") }
        val f = flujo()
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Rechazado)
        assertTrue(sesion.haySesion())
        assertTrue(f.publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Rechazado)
        assertEquals(1, peticiones.size)
    }

    @Test fun redirect_no_transmite_el_post_a_la_ruta_indicada() = runBlocking {
        responder = { Respuesta(307, "{}", "/no-se-debe-seguir") }
        assertTrue(flujo().publicar(borrador(), AdjuntoPublicacion.SinFoto) is ResultadoPedido.Incierto)
        assertEquals("/api/v1/orders", peticiones.single().ruta)
    }

    @Test fun obtencion_de_id_por_location_rechaza_desvios() = runBlocking {
        for (location in listOf("/api/v1/orders/$ID?x=1", "/api/v1/orders/../$ID", "//127.0.0.1/api/v1/orders/$ID")) {
            responder = { Respuesta(201, "{}", location) }
            val f = flujo()
            val r = f.publicar(borrador(), AdjuntoPublicacion.SinFoto) as ResultadoPedido.Incierto
            assertFalse(r.permiteLecturaPropia)
            f.conciliar()
        }
        assertEquals(listOf("POST", "POST", "POST"), peticiones.map { it.metodo })
    }

    @Test fun cliente_solo_creacion_y_https_en_produccion() {
        assertTrue(EnverApiV1().baseUrlComienzaConHttps())
        assertEquals("https://d3htt8nzgp6ksn.cloudfront.net", EnverApiV1.API_BASE_URL)
        assertEquals("/api/v1/orders", EnverApiV1.ORDERS_PATH)
        val nombres = EnverApiV1::class.java.declaredMethods.map { it.name.lowercase() }
        assertTrue(nombres.any { "crearpedido" in it })
        assertFalse(listOf("cancel", "rating", "calificar", "accept", "start", "arrive", "confirm", "completion",
            "presign", "enrollment", "users", "assigned", "mine", "active").any { p -> nombres.any { p in it } })
    }

    private fun foto() = AdjuntoPublicacion.ConFoto(checkNotNull(FotoPublicacion.leer(FotoPublicacion.MIME_JPEG) {
        imagenSintetica(FotoPublicacion.MIME_JPEG).inputStream()
    }))

    private fun mediaYOrden(put: String = """{"mediaId":"$MEDIA"}""", orden: () -> Respuesta): (Peticion) -> Respuesta = { p ->
        when (p.ruta) {
            "/api/v1/media/presign" -> Respuesta(201, """{"mediaId":"$MEDIA","expiresIn":300,"imageUrl":null,"uploadMethod":"PUT","uploadUrl":"/api/v1/media/$MEDIA/upload"}""")
            "/api/v1/media/$MEDIA/upload" -> Respuesta(200, put)
            else -> orden()
        }
    }

    private fun detalle(media: String? = null) =
        """{"id":"$ID","status":"Publicado","category":"Comida","title":"Necesito una torta","cost":"30.00","deliveryTime":"Ahora","mediaId":${media?.let { "\"$it\"" } ?: "null"}}"""

    private companion object {
        const val TOKEN = "jwt.test.orders.1"
        const val ID = "8d9043fa-a540-4426-9a25-3d30f69cb708"
        const val MEDIA = "5cb4215d-ecc6-46ac-b4bb-bfb183715c1b"
    }
}
