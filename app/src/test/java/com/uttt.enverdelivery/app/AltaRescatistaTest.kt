package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista.Resultado
import com.uttt.enverdelivery.app.data.rescuer.ReglasAlta
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import com.uttt.enverdelivery.app.ui.screens.rescuer.conservaConsentimiento
import com.uttt.enverdelivery.app.data.rescuer.RescuerPaso
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import com.uttt.enverdelivery.app.ui.screens.rescuer.destinoAltaConfirmada
import com.uttt.enverdelivery.app.ui.screens.rescuer.mensajeAlta
import com.uttt.enverdelivery.app.ui.screens.rescuer.pasoTrasAceptarReglas
import com.uttt.enverdelivery.app.ui.screens.rescuer.puedeEnviarAlta
import com.uttt.enverdelivery.app.ui.screens.rescuer.prepararFinalizacionAlta
import com.uttt.enverdelivery.app.ui.screens.rescuer.requierePerfilAlta
import org.junit.Assert.*
import org.junit.Test
import java.math.BigInteger
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentLinkedQueue

class AltaRescatistaTest {
    @Test
    fun el_checkbox_gobierna_el_avance_y_la_version_solo_el_envio() {
        assertEquals(RescuerPaso.REGLAS, pasoTrasAceptarReglas(false))
        assertEquals(RescuerPaso.DATOS_BANCARIOS, pasoTrasAceptarReglas(true))
        assertEquals(Resultado.ConsentimientoRequerido, prepararFinalizacionAlta(false) {
            error("No debe registrar consentimiento con el checkbox desmarcado")
        })
        assertEquals(Resultado.InscripcionNoDisponible, prepararFinalizacionAlta(true, null))
        assertEquals(Resultado.ReglasPorRenovar, prepararFinalizacionAlta(true) { false })
    }

    @Test
    fun boton_sin_consentimiento_autorizado_y_recuperacion_solo_hacen_get() = fixture {
        responder(200, FALSE)
        val previo = alta.verificar()
        assertEquals(Resultado.NoHabilitado, previo)
        assertFalse(puedeEnviarAlta(previo, consentimientoVigente = false))
        responder(200, "{}")
        val desconocido = alta.verificar()
        assertTrue(desconocido is Resultado.Desconocido)
        assertFalse(puedeEnviarAlta(desconocido, consentimientoVigente = true))
        responder(200, TRUE)
        val habilitado = alta.verificar()
        assertEquals(Resultado.Habilitado, habilitado)
        assertFalse(puedeEnviarAlta(habilitado, consentimientoVigente = true))
        assertEquals(RescuerPaso.HOME, destinoAltaConfirmada(completando = false, homeConocido = false))
        assertEquals(List(3) { "GET $STATUS" }, requests.map { it.linea })
    }

    @Test
    fun cliente_normal_no_puede_consentir_el_ejemplo_del_catalogo() = fixture {
        val normal = altaSinReglasAutorizadas()
        responder(200, FALSE)
        assertEquals(Resultado.NoHabilitado, normal.verificar())
        normal.mostrarReglas(TEXTO, "academic-v1")
        assertFalse(normal.decidirConsentimiento(TEXTO, "academic-v1", true))
        assertEquals(Resultado.ConsentimientoRequerido, normal.inscribir())
        assertEquals(listOf("GET $STATUS"), requests.map { it.linea })
    }

    @Test
    fun confirmacion_de_una_alta_en_curso_muestra_bienvenida_solo_si_no_habia_home() = fixture {
        alta.mostrarReglas(TEXTO, VERSION)
        assertNull(prepararFinalizacionAlta(true) { alta.decidirConsentimiento(TEXTO, VERSION, true) })
        assertTrue(requests.isEmpty())
        responder(200, FALSE)
        assertTrue(puedeEnviarAlta(alta.verificar(), consentimientoVigente = true))
        responder(200, PERFIL_OK)
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.inscribir())
        assertEquals(RescuerPaso.BIENVENIDA, destinoAltaConfirmada(completando = true, homeConocido = false))
        assertEquals(RescuerPaso.HOME, destinoAltaConfirmada(completando = true, homeConocido = true))
        assertEquals(1, posts())
        assertEquals("GET $STATUS", requests.last().linea)
    }

    @Test
    fun solo_conflicto_de_telefono_ofrece_perfil_y_el_mensaje_no_promete_edicion() {
        for ((code, telefono) in listOf("rescuer_phone_required" to true, "rescuer_rules_version_conflict" to false,
            "otro_conflicto" to false)) fixture {
            preparar()
            responder(409, """{"code":"$code","detail":"detalle sintético"}""")
            val resultado = alta.inscribir()
            assertEquals(telefono, requierePerfilAlta(resultado))
            val mensaje = checkNotNull(mensajeAlta(resultado))
            assertFalse(mensaje.contains("detalle sintético"))
            if (telefono) assertEquals(mensajeAlta(Resultado.TelefonoInvalido), mensaje)
        }
        assertFalse(requierePerfilAlta(Resultado.PerfilNoVerificado))
    }

    @Test
    fun wire_200_concilia_solo_por_get_y_no_duplica_al_reabrir() = fixture {
        preparar()
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.inscribir())
        val requests = requests.toList()
        assertEquals(listOf("GET $STATUS", "GET $PERFIL", "POST $ALTA", "GET $STATUS"), requests.map { it.linea })
        assertTrue(requests.all { it.bearer == "Bearer $TOKEN" })
        assertTrue(requests.filter { it.linea.startsWith("GET") }.all { it.body.isEmpty() })
        val post = requests[2]
        assertEquals("application/json; charset=utf-8", post.mime)
        assertEquals("""{"acceptedRules":true,"rulesVersion":"fixture-v1"}""", post.body)

        val reabierta = nuevaAlta()
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, reabierta.verificar())
        assertEquals(Resultado.Habilitado, reabierta.inscribir())
        assertEquals(1, posts())
        assertEquals(5, this.requests.size)
    }

    @Test
    fun post_201_no_confirma_y_false_requiere_nueva_accion_y_consentimiento() = fixture {
        preparar()
        responder(201, TRUE)
        responder(200, FALSE)
        assertEquals(Resultado.NoHabilitado, alta.inscribir())
        assertEquals(Resultado.SinConciliacion, alta.conciliarPendiente())
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        assertEquals(1, posts())
        assertEquals("GET $STATUS", requests.last().linea)
    }

    @Test
    fun post_200_con_get_false_no_habilita() = fixture {
        preparar()
        responder(200, TRUE)
        responder(200, FALSE)
        assertEquals(Resultado.NoHabilitado, alta.inscribir())
        assertEquals(1, posts())
        assertEquals("GET $STATUS", requests.last().linea)
    }

    @Test
    fun post_503_con_get_false_conserva_diagnostico_sin_otro_post() = fixture {
        preparar()
        responder(503, """{"code":"temporarily_unavailable","detail":"detalle sintético"}""", "0")
        responder(200, FALSE)
        val resultado = alta.inscribir() as Resultado.NoHabilitadoTrasFallo
        assertEquals(503, resultado.problema.httpStatus)
        assertEquals(TipoProblema.INDISPONIBLE, resultado.problema.tipo)
        assertNotNull(mensajeAlta(resultado))
        assertFalse(mensajeAlta(resultado).orEmpty().contains("detalle sintético"))
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        assertEquals(1, posts())
        assertEquals("GET $STATUS", requests.last().linea)
    }

    @Test
    fun get_no_contratado_nulo_o_ilegible_solo_permite_verificar() {
        for ((status, body) in listOf(201 to TRUE, 200 to """{"rescuerEnabled":null}""", 200 to "<html>")) fixture {
            preparar()
            responder(200, TRUE)
            responder(status, body)
            assertTrue(alta.inscribir() is Resultado.Desconocido)
            aceptar()
            assertEquals(Resultado.VerificacionRequerida, alta.inscribir())
            responder(200, TRUE)
            assertEquals(Resultado.Habilitado, alta.verificar())
            assertEquals(1, posts())
            assertEquals(5, requests.size)
        }
    }

    @Test
    fun concilia_500_503_y_perdida_de_respuesta_respetando_plazo() {
        for ((status, cabecera, segundos) in listOf(Triple(500, "invalido", 5), Triple(503, "12", 12), Triple(null, null, 5))) fixture {
            val causa = when (status) {
                500 -> TipoProblema.SERVIDOR
                503 -> TipoProblema.INDISPONIBLE
                else -> TipoProblema.RED
            }
            preparar()
            responder(status, "<html>", cabecera)
            assertEquals(Resultado.Espera(BigInteger.valueOf(segundos.toLong()), true, causa), alta.inscribir())
            ns += (segundos - 1) * 1_000_000_000L
            assertEquals(Resultado.Espera(BigInteger.ONE, true, causa), alta.conciliarPendiente())
            assertEquals(3, requests.size)
            ns += 1_000_000_000L
            assertEquals(Resultado.VerificacionRequerida, alta.inscribir())
            responder(200, TRUE)
            assertEquals(Resultado.Habilitado, alta.conciliarPendiente())
            assertEquals(Resultado.SinConciliacion, alta.conciliarPendiente())
            assertEquals(1, posts())
            assertEquals(4, requests.size)
        }
    }

    @Test
    fun respeta_retry_after_de_200_y_get_fallido_no_rearma() = fixture {
        preparar()
        responder(200, TRUE, "2")
        assertEquals(Resultado.Espera(BigInteger.TWO, true), alta.inscribir())
        ns += 2_000_000_000
        responder(503, "", "3")
        assertTrue(alta.conciliarPendiente() is Resultado.Desconocido)
        assertEquals(Resultado.SinConciliacion, alta.conciliarPendiente())
        assertEquals(Resultado.Espera(BigInteger.valueOf(3), false, TipoProblema.INDISPONIBLE), alta.verificar())
        ns += 3_000_000_000
        assertEquals(Resultado.SinConciliacion, alta.conciliarPendiente())
        assertEquals(Resultado.VerificacionRequerida, alta.inscribir())
        assertEquals(4, requests.size)
        responder(200, FALSE)
        assertEquals(Resultado.NoHabilitado, alta.verificar())
        assertEquals(1, posts())
    }

    @Test
    fun limite_429_no_tiene_get_diferido_ni_escritura_al_vencer() = fixture {
        preparar()
        responder(429, "", "2")
        assertEquals(TipoProblema.LIMITE, (alta.inscribir() as Resultado.Rechazado).problema.tipo)
        assertEquals(BigInteger.TWO, alta.segundosRestantes())
        assertEquals(Resultado.Espera(BigInteger.TWO, false, TipoProblema.LIMITE), alta.inscribir())
        ns += 2_000_000_000
        assertEquals(Resultado.SinConciliacion, alta.conciliarPendiente())
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        assertEquals(3, requests.size)
    }

    @Test
    fun consentimiento_invalido_rechazado_o_cambiado_no_abre_post() = fixture {
        responder(200, FALSE)
        assertEquals(Resultado.VerificacionRequerida, alta.inscribir())
        assertEquals(Resultado.NoHabilitado, alta.verificar())
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        alta.mostrarReglas(TEXTO, "-invalida")
        assertFalse(alta.decidirConsentimiento(TEXTO, "-invalida", true))
        aceptar()
        alta.mostrarReglas("Texto cambiado", VERSION)
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        aceptar()
        alta.mostrarReglas(TEXTO, "fixture-v2")
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        aceptar()
        assertFalse(alta.decidirConsentimiento(TEXTO, VERSION, false))
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        assertEquals(1, requests.size)
    }

    @Test
    fun conflicto_bloquea_version_aunque_cambie_texto_y_exige_consentimiento_nuevo() = fixture {
        preparar()
        responder(409, """{"code":"rescuer_rules_version_conflict","status":200}""")
        val rechazo = alta.inscribir() as Resultado.Rechazado
        assertEquals(409, rechazo.problema.httpStatus)
        assertEquals(ConflictoHttp.REGLAS, rechazo.problema.conflicto)
        alta.mostrarReglas("Otro texto", VERSION)
        assertFalse(alta.decidirConsentimiento("Otro texto", VERSION, true))
        assertEquals(Resultado.ReglasPorRenovar, alta.inscribir())
        alta.mostrarReglas(TEXTO, "fixture-v2")
        assertEquals(Resultado.ConsentimientoRequerido, alta.inscribir())
        assertEquals(1, posts())
        aceptar("fixture-v2")
        responder(200, PERFIL_OK)
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.inscribir())
        assertEquals(2, posts())
    }

    @Test
    fun exige_perfil_200_del_titular_y_telefono_ascii_sin_normalizar() {
        val casos = listOf("+01", " +12", "+1", "+1٢", "+1234567890123456", null)
        for (telefono in casos) fixture {
            preparar(perfil = false)
            val valor = telefono?.let { "\"$it\"" } ?: "null"
            responder(200, """{"id":"$ID","phone":$valor}""")
            assertEquals(Resultado.TelefonoInvalido, alta.inscribir())
            assertEquals(0, posts())
        }
        for ((status, id) in listOf(201 to ID, 200 to "00000000-0000-0000-0000-000000000001")) fixture {
            assertNotNull(sesiones.vincularPerfilAutenticado(alta.contexto, ID))
            preparar(perfil = false)
            responder(status, """{"id":"$id","phone":"+123456789012345"}""")
            assertEquals(Resultado.PerfilNoVerificado, alta.inscribir())
            assertEquals(0, posts())
        }
    }

    @Test
    fun doble_toque_y_relogin_en_post_no_envian_get_ni_limpian_la_nueva_sesion() = fixture {
        preparar()
        val segundo = ConcurrentLinkedQueue<Resultado>()
        responder(401, "") {
            segundo += alta.inscribir()
            sesiones.guardarSesion(TOKEN, 60) // mismo Bearer, nueva generación
        }
        assertEquals(Resultado.SesionNoVigente, alta.inscribir())
        assertEquals(Resultado.EnCurso, segundo.single())
        assertEquals(TOKEN, sesiones.tokenActual())
        assertEquals(1, posts())
        assertEquals(3, requests.size)
    }

    @Test
    fun cambiar_cuenta_durante_perfil_evita_post_y_durante_get_descarta_true() {
        fixture {
            preparar(perfil = false)
            responder(200, PERFIL_OK) { sesiones.guardarSesion("fixture-b", 60) }
            assertEquals(Resultado.SesionNoVigente, alta.inscribir())
            assertEquals(0, posts())
        }
        fixture {
            preparar()
            responder(200, TRUE)
            responder(200, TRUE) { sesiones.guardarSesion("fixture-b", 60) }
            assertEquals(Resultado.SesionNoVigente, alta.inscribir())
            assertEquals(1, posts())
            assertTrue(requests.all { it.bearer == "Bearer $TOKEN" })
        }
    }

    @Test
    fun solo_401_vigente_cierra_y_403_conserva() {
        for (status in listOf(401, 403)) fixture {
            preparar()
            responder(status, "")
            val resultado = alta.inscribir()
            if (status == 401) assertEquals(Resultado.SesionRechazada, resultado)
            else assertEquals(403, (resultado as Resultado.Rechazado).problema.httpStatus)
            assertEquals(status == 403, sesiones.haySesion())
            assertEquals(3, requests.size)
        }
    }

    @Test
    fun cliente_de_produccion_envia_el_par_autorizado_y_confirma_por_get() = fixture {
        val reglas = checkNotNull(ReglasAlta.conVersion(VERSION))
        val real = altaProduccion(reglas)
        responder(200, FALSE)
        assertEquals(Resultado.NoHabilitado, real.verificar())
        real.mostrarReglas(reglas.texto, reglas.version)
        assertNull(prepararFinalizacionAlta(true) { real.decidirConsentimiento(reglas.texto, reglas.version, true) })
        responder(200, PERFIL_OK)
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, real.inscribir())
        assertEquals(listOf("GET $STATUS", "GET $PERFIL", "POST $ALTA", "GET $STATUS"), requests.map { it.linea })
        assertEquals("""{"acceptedRules":true,"rulesVersion":"$VERSION"}""", requests.elementAt(2).body)
        assertTrue(diagnosticos.any { it.startsWith("alta fase=envio http=200") })
        assertTrue(diagnosticos.none { TOKEN in it || ID in it || "+12" in it || "Entrega responsable" in it })
        assertEquals(AltaRescatista.AceptacionEnviada(VERSION, MOMENTO), real.aceptacionConfirmada())
    }

    @Test
    fun sin_par_autorizado_o_con_otro_texto_o_version_no_hay_post() = fixture {
        assertNull(ReglasAlta.conVersion(""))
        assertNull(ReglasAlta.conVersion("-invalida"))
        val reglas = checkNotNull(ReglasAlta.conVersion(VERSION))
        val visible = RescuerReglas.textoConsentido
        for ((configurada, pares) in listOf(
            null to listOf(visible to VERSION, visible to "1", visible to "academic-v1"),
            reglas to listOf("Otro texto" to VERSION, visible to "academic-v1", visible to "1")
        )) {
            val real = altaProduccion(configurada)
            responder(200, FALSE)
            assertEquals(Resultado.NoHabilitado, real.verificar())
            for ((texto, version) in pares) {
                real.mostrarReglas(texto, version)
                assertFalse(real.decidirConsentimiento(texto, version, true))
                assertEquals(Resultado.ConsentimientoRequerido, real.inscribir())
            }
            assertNull(real.aceptacionConfirmada())
        }
        assertEquals(0, posts())
    }

    @Test
    fun un_rechazo_o_un_false_posterior_no_dejan_aceptacion_registrable() = fixture {
        preparar()
        assertNull(alta.aceptacionConfirmada())
        responder(409, """{"code":"rescuer_rules_version_conflict"}""")
        alta.inscribir()
        assertNull(alta.aceptacionConfirmada())
    }

    @Test
    fun un_envio_incierto_solo_se_registra_si_un_get_posterior_confirma() {
        for ((status, esperado) in listOf(TRUE to true, FALSE to false)) fixture {
            preparar()
            responder(503, "", "0")
            responder(500, "", "0")
            assertTrue(alta.inscribir() is Resultado.Desconocido)
            assertNull(alta.aceptacionConfirmada())
            ns += 10_000_000_000
            responder(200, status)
            alta.verificar()
            assertEquals(esperado, alta.aceptacionConfirmada() != null)
        }
    }

    @Test
    fun el_alta_confirmada_conserva_la_sesion_y_no_cambia_el_modo_ni_el_perfil() = fixture {
        val antes = sesiones.capturarOperacion()!!
        preparar()
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.inscribir())
        // Misma sesión: las operaciones de la cuenta normal siguen vigentes sin volver a entrar.
        assertTrue(sesiones.esVigente(antes))
        assertTrue(sesiones.haySesion())
        assertEquals(listOf("GET $STATUS", "GET $PERFIL", "POST $ALTA", "GET $STATUS"), requests.map { it.linea })
        assertNotNull(alta.aceptacionConfirmada())
        // Al cambiar de cuenta, la instancia anterior no entrega su registro y la nueva nace sin él.
        sesiones.cerrarSesionLocal()
        sesiones.guardarSesion("fixture-otra-cuenta", 60)
        assertNull(alta.aceptacionConfirmada())
        assertNull(nuevaAlta().aceptacionConfirmada())
    }

    @Test
    fun la_marca_local_de_guardia_sola_no_cuenta_sin_confirmacion_de_la_sesion() = fixture {
        // Marca heredada: nada se ha consultado todavía.
        assertFalse(alta.guardiaConfirmada(true))
        responder(200, FALSE)
        alta.verificar()
        assertFalse(alta.guardiaConfirmada(true))
        responder(200, TRUE)
        alta.verificar()
        assertTrue(alta.guardiaConfirmada(true))
        assertFalse(alta.guardiaConfirmada(false))
        assertFalse(alta.guardiaConfirmada(null))
        responder(503, "")
        alta.verificar()
        assertFalse(alta.guardiaConfirmada(true))
        sesiones.cerrarSesionLocal()
        sesiones.guardarSesion("fixture-otra-cuenta", 60)
        assertFalse(alta.guardiaConfirmada(true))
        assertFalse(nuevaAlta().guardiaConfirmada(true))
    }

    @Test
    fun habilitacion_previa_sin_envio_no_registra_aceptacion() = fixture {
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.verificar())
        assertNull(alta.aceptacionConfirmada())
    }

    @Test
    fun tras_503_el_mismo_consentimiento_marcado_permite_otra_pulsacion_sin_post_automatico() = fixture {
        preparar()
        responder(503, "", "0")
        responder(200, FALSE)
        val fallo = alta.inscribir()
        assertTrue(conservaConsentimiento(fallo))
        assertEquals(1, posts())
        // La casilla sigue marcada: la nueva pulsación vuelve a registrar el consentimiento.
        assertTrue(alta.decidirConsentimiento(TEXTO, VERSION, true))
        responder(200, PERFIL_OK)
        responder(200, TRUE)
        responder(200, TRUE)
        assertEquals(Resultado.Habilitado, alta.inscribir())
        assertEquals(2, posts())
    }

    @Test
    fun el_consentimiento_se_descarta_en_exito_conflicto_de_reglas_y_perdida_de_sesion() = fixture {
        assertFalse(conservaConsentimiento(Resultado.Habilitado))
        assertFalse(conservaConsentimiento(Resultado.ReglasPorRenovar))
        assertFalse(conservaConsentimiento(Resultado.SesionRechazada))
        assertFalse(conservaConsentimiento(Resultado.SesionNoVigente))
        assertTrue(conservaConsentimiento(Resultado.TelefonoInvalido))
        assertTrue(conservaConsentimiento(Resultado.PerfilNoVerificado))
        preparar()
        responder(409, """{"code":"rescuer_rules_version_conflict"}""")
        assertFalse(conservaConsentimiento(alta.inscribir()))
    }

    @Test
    fun error_de_validacion_400_no_habilita_ni_repite() = fixture {
        preparar()
        responder(400, """{"code":"validation_failed"}""")
        val resultado = alta.inscribir() as Resultado.Rechazado
        assertEquals(TipoProblema.VALIDACION, resultado.problema.tipo)
        assertNotEquals(mensajeAlta(Resultado.InscripcionNoDisponible), mensajeAlta(resultado))
        assertEquals(1, posts())
        assertEquals(3, requests.size)
    }

    private fun fixture(test: Fixture.() -> Unit) = Fixture().use {
        it.test()
        assertTrue("Respuestas esperadas sin consumir", it.respuestas.isEmpty())
    }

    private class Fixture : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        private val origen = "http://127.0.0.1:${server.address.port}"
        val requests = ConcurrentLinkedQueue<Request>()
        val respuestas = ConcurrentLinkedQueue<Respuesta>()
        @Volatile var ns = 0L
        val sesiones = SessionManager(MemoriaSesion(), clock = { 0L }).apply { guardarSesion(TOKEN, 60) }
        private val api = UsersApi.paraAltaFixture(origen) { ns }
        val alta = nuevaAlta()

        init {
            server.createContext("/") { exchange ->
                exchange.use {
                    requests += Request("${it.requestMethod} ${it.requestURI}",
                        it.requestHeaders.getFirst("Authorization"), it.requestHeaders.getFirst("Content-Type"),
                        it.requestBody.use { body -> body.readBytes().decodeToString() })
                    val r = respuestas.poll() ?: return@use
                    r.antes()
                    val status = r.status ?: return@use
                    r.retry?.let { plazo -> it.responseHeaders.set("Retry-After", plazo) }
                    val bytes = r.body.encodeToByteArray()
                    it.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                    if (bytes.isNotEmpty()) it.responseBody.use { out -> out.write(bytes) }
                }
            }
            server.start()
        }

        val diagnosticos = ConcurrentLinkedQueue<String>()
        private val apiProduccion =
            UsersApi(com.uttt.enverdelivery.app.data.remote.EnverHttp(origen, allowInsecureHttpForTests = true))
        fun nuevaAlta() = AltaRescatista(api, sesiones, sesiones.capturarOperacion()!!,
            autoriza = { _, _ -> true }, diagnostico = { diagnosticos += it }) { ns }
        fun altaSinReglasAutorizadas() = AltaRescatista(apiProduccion, sesiones, sesiones.capturarOperacion()!!) { ns }
        /** Cliente de producción (constructor público), autorizado solo para el par dado. */
        fun altaProduccion(reglas: ReglasAlta?) = AltaRescatista(apiProduccion, sesiones,
            sesiones.capturarOperacion()!!,
            autoriza = { t, v -> reglas?.autoriza(t, v) == true },
            diagnostico = { diagnosticos += it }, reloj = { MOMENTO }) { ns }
        fun responder(status: Int?, body: String, retry: String? = null, antes: () -> Unit = {}) {
            respuestas += Respuesta(status, body, retry, antes)
        }
        fun posts() = requests.count { it.linea.startsWith("POST") }
        fun aceptar(version: String = VERSION) {
            alta.mostrarReglas(TEXTO, version)
            assertTrue(alta.decidirConsentimiento(TEXTO, version, true))
        }
        fun preparar(perfil: Boolean = true) {
            responder(200, FALSE)
            assertEquals(Resultado.NoHabilitado, alta.verificar())
            aceptar()
            if (perfil) responder(200, PERFIL_OK)
        }
        override fun close() = server.stop(0)
    }

    private class Request(val linea: String, val bearer: String?, val mime: String?, val body: String)
    private class Respuesta(val status: Int?, val body: String, val retry: String?, val antes: () -> Unit)

    private class MemoriaSesion : TokenStorage {
        private var sesion: Session? = null
        override fun save(session: Session) { sesion = session }
        override fun load() = sesion
        override fun clearSession() { sesion = null }
        override fun clear() = clearSession()
        override fun saveIdentity(fullName: String, email: String, id: String) = error("No debe escribir identidad")
        override fun loadIdentity(): Identidad? = null
        override fun clearIdentity() = Unit
    }

    private companion object {
        const val TOKEN = "fixture-bearer"
        const val TEXTO = "Reglas sintéticas de la prueba"
        const val VERSION = "fixture-v1"
        const val MOMENTO = 1_700_000_000_000L
        const val ID = "00000000-0000-0000-0000-000000000002"
        const val PERFIL = "/api/v1/users/me"
        const val STATUS = "$PERFIL/rescuer-status"
        const val ALTA = "$PERFIL/rescuer-enrollment"
        const val TRUE = """{"rescuerEnabled":true,"rescuerLevel":null}"""
        const val FALSE = """{"rescuerEnabled":false,"rescuerLevel":null}"""
        const val PERFIL_OK = """{"id":"$ID","phone":"+12"}"""
    }
}
