package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.FormatoCorrelacion
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.PlazoHttp
import com.uttt.enverdelivery.app.data.remote.ProblemaHttp
import com.uttt.enverdelivery.app.data.remote.ProblemasHttp
import com.uttt.enverdelivery.app.data.remote.RecuperacionHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

// FT-12 T1.2 · Clasificación central de problemas HTTP (guía §28).
// Cubre el mapa 400/401/403/404/409/429/500/503, Problem Details,
// Retry-After y que NUNCA se exponga traceId ni otros identificadores
// internos de infraestructura.
class ProblemasHttpTest {

    @Test
    fun ok_2xx_no_produce_problema() {
        assertNull(ProblemasHttp.de(AuthApi.Resultado.Ok(200, "{}")))
        assertNull(ProblemasHttp.de(AuthApi.Resultado.Ok(201, "{}")))
        assertNull(ProblemasHttp.de(AuthApi.Resultado.Ok(204, null)))
    }

    @Test
    fun clasifica_codigos_principales_de_la_guia() {
        val casos = mapOf(
            400 to TipoProblema.VALIDACION,
            401 to TipoProblema.SESION_INVALIDA,
            403 to TipoProblema.DENEGADO,
            404 to TipoProblema.NO_ENCONTRADO,
            409 to TipoProblema.CONFLICTO,
            429 to TipoProblema.LIMITE,
            500 to TipoProblema.SERVIDOR,
            502 to TipoProblema.SERVIDOR,
            503 to TipoProblema.INDISPONIBLE
        )
        for ((codigo, esperado) in casos) {
            val problema = ProblemasHttp.de(AuthApi.Resultado.Http(codigo, null))
            assertNotNull("falta problema para $codigo", problema)
            assertEquals(esperado, problema!!.tipo)
            assertEquals(codigo, problema.httpStatus)
        }
    }

    @Test
    fun codigo_fuera_de_mapa_es_otro() {
        val problema = ProblemasHttp.de(AuthApi.Resultado.Http(418, null))
        assertEquals(TipoProblema.OTRO, problema!!.tipo)
    }

    @Test
    fun fallo_de_red_es_tipo_red_sin_status() {
        val problema = ProblemasHttp.de(AuthApi.Resultado.Red(AuthApi.TipoRed.TIMEOUT))
        assertEquals(TipoProblema.RED, problema!!.tipo)
        assertNull(problema.httpStatus)
        assertNull(problema.detail)
    }

    @Test
    fun parsea_problem_details_con_code_y_detail() {
        val cuerpo = """
            {"type":"about:blank","title":"Conflict","status":409,
             "code":"order_state_conflict","detail":"Solo pedidos Publicados."}
        """.trimIndent()
        val detalle = ProblemasHttp.parsearCuerpo(cuerpo)
        assertEquals(409, detalle.status)
        assertEquals("order_state_conflict", detalle.code)
        assertEquals("Solo pedidos Publicados.", detalle.detail)
    }

    @Test
    fun el_status_del_body_no_sustituye_al_codigo_http() {
        // El HTTP manda: un body con status malo no reescribe la clase.
        val cuerpo = """{"status":500,"code":"x","detail":"y"}"""
        val problema = ProblemasHttp.de(AuthApi.Resultado.Http(400, cuerpo))
        assertEquals(400, problema!!.httpStatus)
        assertEquals(TipoProblema.VALIDACION, problema.tipo)
    }

    @Test
    fun detail_se_trunca_a_200_caracteres() {
        val largo = "d".repeat(500)
        val problema = ProblemasHttp.de(
            AuthApi.Resultado.Http(400, """{"detail":"$largo"}""")
        )
        assertEquals(200, problema!!.detail!!.length)
    }

    @Test
    fun nunca_expone_traceId_ni_otros_identificadores_internos() {
        val cuerpo = """
            {"code":"temporarily_unavailable","detail":"Servicio caído.",
             "traceId":"1a2b3c4d5e6f","correlationId":"zzz"}
        """.trimIndent()
        val problema = ProblemasHttp.de(AuthApi.Resultado.Http(503, cuerpo))
        assertEquals("Servicio caído.", problema!!.detail)
        assertEquals("temporarily_unavailable", problema.code)
        // El objeto de problema no contiene campos de traza.
        val campos = ProblemaHttp::class.java.declaredFields.map { it.name }
        assertFalse(
            "campos de traza expuestos: $campos",
            campos.any {
                it.contains("trace", ignoreCase = true) ||
                    it.contains("correlation", ignoreCase = true)
            }
        )
    }

    @Test
    fun usa_message_como_respaldo_cuando_no_hay_detail() {
        val problema = ProblemasHttp.de(
            AuthApi.Resultado.Http(400, """{"message":"Datos inválidos"}""")
        )
        assertEquals("Datos inválidos", problema!!.detail)
    }

    @Test
    fun conserva_retry_after_para_429_y_503() {
        val problema429 = ProblemasHttp.de(
            AuthApi.Resultado.Http(429, null),
            retryAfterSegundos = 30
        )
        assertEquals(30, problema429!!.retryAfterSegundos)
        val problema503 = ProblemasHttp.de(
            AuthApi.Resultado.Http(503, null),
            retryAfterSegundos = 12
        )
        assertEquals(12, problema503!!.retryAfterSegundos)
    }

    @Test
    fun ok_con_codigo_no_2xx_defensivo_genera_problema() {
        val problema = ProblemasHttp.de(AuthApi.Resultado.Ok(302, null))
        assertNotNull(problema)
        assertEquals(TipoProblema.OTRO, problema!!.tipo)
        assertEquals(302, problema.httpStatus)
    }

    @Test
    fun conflicto_solo_con_http_y_codigo_permitido_en_la_ficha() {
        val casos = listOf(OperacionHttp.ALTA to ConflictoHttp.TELEFONO,
            OperacionHttp.ALTA to ConflictoHttp.REGLAS, OperacionHttp.ACEPTAR to ConflictoHttp.ESTADO_PEDIDO,
            OperacionHttp.PUBLICAR to ConflictoHttp.IDEMPOTENCIA, OperacionHttp.SUBIR_MEDIA to ConflictoHttp.MEDIA)
        for ((op, conflicto) in casos) {
            val body = """{"status":200,"code":"${conflicto.code}","detail":"texto-privado"}"""
            val p = ProblemasHttp.de(respuesta(409, body), op)!!
            assertEquals(conflicto, p.conflicto)
            assertEquals(
                if (op == OperacionHttp.ACEPTAR && conflicto == ConflictoHttp.ESTADO_PEDIDO)
                    com.uttt.enverdelivery.app.data.remote.MENSAJE_PEDIDO_NO_DISPONIBLE else conflicto.mensaje,
                p.mensaje
            )
            assertNull(ProblemasHttp.de(respuesta(409, body), OperacionHttp.PERFIL)!!.conflicto)
            assertNull(ProblemasHttp.de(respuesta(400, body), op)!!.conflicto)
        }
    }

    @Test
    fun conflicto_neutro_para_codigo_ajeno_duplicado_anidado_o_json_invalido() {
        val cuerpos = listOf("", "<html>...</html>", """{"code":"desconocido"}""",
            """{"code":"rescuer_phone_required","code":"otro"}""",
            """{"code":"rescuer_phone_required","\u0063ode":"otro"}""",
            """{"error":{"code":"rescuer_phone_required"}}""",
            """{"code":"rescuer_phone_required"} fuera del objeto""",
            """{"code":"rescuer_phone_required"""", """{"code":"rescuer_phone_required",}""",
            """{"code":"rescuer_phone_required", "status":01}""")
        val neutro = ProblemasHttp.de(respuesta(409), OperacionHttp.ALTA)!!.mensaje
        for (body in cuerpos) {
            val problema = ProblemasHttp.de(respuesta(409, body), OperacionHttp.ALTA)!!
            assertNull(problema.conflicto)
            assertEquals(neutro, problema.mensaje)
        }
        val valido = respuesta(409, """{"extensions":[true,false,null,{},[1e2]],"code":"rescuer_\u0070hone_required"}""")
        assertEquals(ConflictoHttp.TELEFONO, ProblemasHttp.de(valido, OperacionHttp.ALTA)!!.conflicto)
    }

    @Test
    fun d4_los_formatos_son_explicitos_exactos_y_ascii() {
        val hex = "AaBbCcDdEeFf0123".repeat(2)
        val uuid = "01234567-89AB-4CDE-89AB-0123456789ab"
        val hexadecimal = FormatoCorrelacion.HEX_ASCII_32
        val canonico = FormatoCorrelacion.UUID_CANONICO
        assertNotNull(hexadecimal.validar(hex))
        assertNotNull(canonico.validar(uuid))
        assertNull(FormatoCorrelacion.DESACTIVADO.validar(hex))
        assertNull(FormatoCorrelacion.DESACTIVADO.validar(uuid))
        for (invalido in listOf(null, "", uuid, hex.dropLast(1), hex + "0", "Ａ" + hex.drop(1),
            "g" + hex.drop(1), " $hex", "$hex\n", "$hex,$hex", "a".repeat(4096))) {
            assertNull(hexadecimal.validar(invalido))
        }
        for (invalido in listOf(hex, uuid.drop(1), uuid.replace('-', '_'), "{$uuid}", "1-2-3-4-5")) {
            assertNull(canonico.validar(invalido))
        }
    }

    @Test
    fun d4_fallback_requiere_envelope_completo_y_trace_id_superior_unico() {
        val uuid = "01234567-89ab-4cde-89ab-0123456789ab"
        val formato = FormatoCorrelacion.UUID_CANONICO
        val base = """{"type":"about:blank","title":"Fixture","status":409,"code":"rescuer_phone_required""""
        val envelope = """$base,"traceId":"$uuid"}"""
        val esperado = formato.validar(uuid)
        val tipo = "application/problem+json"
        fun fallback(body: String?, status: Int = 409) =
            ProblemasHttp.correlacionDeEnvelope(body?.toByteArray(Charsets.UTF_8), status, tipo, formato)
        assertNotNull(esperado)
        assertEquals(esperado, fallback(envelope))
        assertEquals(esperado, fallback(
            """$base,"\u0074raceId":"$uuid","extras":[null,{"traceId":"ignorado"}],"detail":null,"instance":"/fixture","errors":{"campo":["inválido"]}}"""))
        val invalidos = listOf(null, "", "<html>fixture</html>", """{"traceId":"$uuid"}""",
            """$base,"error":{"traceId":"$uuid"}}""", """$base,"traceId":null}""",
            """$base,"traceId":123}""", """$base,"traceId":" $uuid"}""",
            """$base,"traceId":"$uuid","\u0074raceId":"$uuid"}""",
            """$base,"status":409,"traceId":"$uuid"}""", envelope.dropLast(1), "$envelope texto",
            envelope.replace("\"type\":\"about:blank\",", ""), envelope.replace("\"Fixture\"", "null"),
            envelope.replace("\"status\":409", "\"status\":\"409\""),
            envelope.replace("\"rescuer_phone_required\"", "false"),
            """$base,"traceId":"$uuid","detail":42}""", """$base,"traceId":"$uuid","instance":[]}""",
            """$base,"traceId":"$uuid","errors":[]}""", """$base,"traceId":"$uuid","errors":{"campo":[42]}}""",
            " ".repeat(16_384) + envelope)
        for (body in invalidos) assertNull(fallback(body))
        assertNull(fallback(envelope, 503))
        assertNull(fallback(envelope.replace("409", "200"), 200))
        assertNull(ProblemasHttp.correlacionDeEnvelope(envelope.toByteArray(), 409, tipo, FormatoCorrelacion.DESACTIVADO))
        val utf8Invalido = envelope.toByteArray().also { it[envelope.indexOf("Fixture")] = 0xff.toByte() }
        assertNull(ProblemasHttp.correlacionDeEnvelope(utf8Invalido, 409, tipo, formato))
        assertEquals(ConflictoHttp.TELEFONO, ProblemasHttp.de(respuesta(409, envelope), OperacionHttp.ALTA)?.conflicto)
    }

    @Test
    fun tamano_y_formato_tienen_copy_distinto_solo_donde_aplican() {
        val tamano = ProblemasHttp.de(respuesta(413), OperacionHttp.SUBIR_MEDIA)!!
        val formato = ProblemasHttp.de(respuesta(415), OperacionHttp.SUBIR_MEDIA)!!
        assertEquals(TipoProblema.VALIDACION, tamano.tipo)
        assertEquals(TipoProblema.VALIDACION, formato.tipo)
        assertFalse(tamano.mensaje == formato.mensaje)
        assertEquals(TipoProblema.OTRO, ProblemasHttp.de(respuesta(415), OperacionHttp.ACEPTAR)!!.tipo)
    }

    @Test
    fun plazo_del_servidor_usa_instante_de_cabecera_y_no_se_acorta() {
        val f = Fixture()
        val ambito = f.ambito()
        val segundos = BigInteger("18446744073709551616")
        val recibido = Long.MAX_VALUE - 500_000_000L
        val plazo = PlazoHttp(segundos, recibido)
        f.ns = Long.MIN_VALUE + 499_999_999L // 1 s después, cruzando el límite de nanoTime.
        val espera = f.espera(ambito, respuesta(503, plazo = plazo))
        assertEquals(segundos - BigInteger.ONE, espera.segundosRestantes(ambito))
        assertFalse(espera.tomarGetDiferido(ambito))
    }

    @Test
    fun d3_cinco_segundos_solo_sin_cabecera_valida_y_no_rearma_get_fallido() {
        val f = Fixture()
        val ambito = f.ambito()
        val fallos = listOf(respuesta(429), respuesta(500), respuesta(503),
            EnverHttp.Respuesta(AuthApi.Resultado.Red(AuthApi.TipoRed.TIMEOUT)))
        for (fallo in fallos) {
            f.ns = 0
            val espera = f.espera(ambito, fallo)
            assertEquals(BigInteger.valueOf(5), espera.segundosRestantes(ambito))
            f.ns = 4_999_999_999L
            assertEquals(BigInteger.ONE, espera.segundosRestantes(ambito))
            assertFalse(espera.tomarGetDiferido(ambito))
            f.ns++
            assertTrue(espera.tomarGetDiferido(ambito))
            assertFalse(espera.tomarGetDiferido(ambito)) // La lectura falla: no se programa otra.
        }
        val cero = f.espera(ambito, respuesta(429, plazo = PlazoHttp(BigInteger.ZERO, f.ns)))
        assertEquals(BigInteger.ZERO, cero.segundosRestantes(ambito))
        assertTrue(cero.tomarGetDiferido(ambito))
        val sinLectura = f.espera(ambito, respuesta(400), getContratado = false)
        assertEquals(BigInteger.ZERO, sinLectura.segundosRestantes(ambito))
        assertFalse(sinLectura.tomarGetDiferido(ambito))
    }

    @Test
    fun la_espera_no_se_transfiere_de_recurso_operacion_o_generacion() {
        val f = Fixture()
        val ambito = f.ambito()
        val espera = f.espera(ambito, respuesta(500))
        f.ns = 5_000_000_000L
        for (otro in listOf(f.ambito(id = "pedido-b"), f.ambito(op = OperacionHttp.TRANSICION_PEDIDO))) {
            assertNull(espera.segundosRestantes(otro))
            assertFalse(espera.tomarGetDiferido(otro))
        }
        f.sesiones.guardarSesion("jwt.fixture", 60) // Nuevo login, mismo token.
        assertFalse(espera.tomarGetDiferido(ambito))
        assertFalse(espera.tomarGetDiferido(f.ambito()))
        val nueva = f.ambito()
        val otraEspera = f.espera(nueva, respuesta(500))
        f.ms = 60_000
        f.ns += 5_000_000_000L
        assertNull(otraEspera.segundosRestantes(nueva))
        assertFalse(otraEspera.tomarGetDiferido(nueva))
    }

    private fun respuesta(status: Int, body: String? = null, plazo: PlazoHttp? = null) =
        EnverHttp.Respuesta(AuthApi.Resultado.Http(status, body), retryAfter = plazo)

    internal class Fixture {
        var ms = 0L
        var ns = 0L
        val sesiones = SessionManager(object : TokenStorage {
            private var valor: Session? = null
            override fun save(session: Session) { valor = session }
            override fun load() = valor
            override fun clearSession() { valor = null }
            override fun clear() = clearSession()
            override fun saveIdentity(fullName: String, email: String, id: String) = Unit
            override fun loadIdentity() = null
            override fun clearIdentity() = Unit
        }, clock = { ms }).also { it.guardarSesion("jwt.fixture", 60) }

        fun ambito(id: String = "pedido-a", op: OperacionHttp = OperacionHttp.ACEPTAR) =
            RecuperacionHttp.Ambito(sesiones.capturarOperacion()!!, op, id)

        fun espera(ambito: RecuperacionHttp.Ambito, r: EnverHttp.Respuesta, getContratado: Boolean = true) =
            RecuperacionHttp(sesiones, ambito, r, getContratado) { ns }
    }
}
