package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import com.uttt.enverdelivery.app.data.remote.UsersApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// FT-12 T1.3 · Contrato de UsersApi (guía §10–§14) verificado con un
// doble de TransporteHttp: método, ruta, cuerpo exacto (PATCH solo con
// campos modificados; enrollment con acceptedRules boolean real), Bearer,
// DTOs defensivos (null nunca inventado; rescuerEnabled null ≠ false) y
// errores clasificados (401/409/429+Retry-After/503) sin éxito falso.
class UsersApiContractTest {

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

    private fun api(respuesta: EnverHttp.Respuesta): Pair<UsersApi, TransporteFalso> {
        val transporte = TransporteFalso(respuesta)
        return UsersApi(transporte) to transporte
    }

    // ================================================================
    // GET /users/me — identidad (guía §10)
    // ================================================================

    @Test
    fun me_envia_get_con_bearer_y_parsea_perfil_completo() {
        val (api, transporte) = api(
            ok(
                200,
                """
                {"id":"5226755b-6038-403a-af48-90b371e64056",
                 "fullName":"Ana Ejemplo","email":"ana@uttt.edu.mx",
                 "phone":null,"activeRole":"Solicitante",
                 "rescuerEnabled":false,"rescuerLevel":null,"rating":null}
                """.trimIndent()
            )
        )
        val resultado = api.me("jwt.perfil.1")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Ok)
        val perfil = (resultado as UsersApi.ResultadoPerfil.Ok).perfil
        assertEquals("5226755b-6038-403a-af48-90b371e64056", perfil.id)
        assertEquals("Ana Ejemplo", perfil.fullName)
        assertEquals("ana@uttt.edu.mx", perfil.email)
        assertNull(perfil.phone)
        assertEquals("Solicitante", perfil.activeRole)
        assertEquals(false, perfil.rescuerEnabled)
        assertNull(perfil.rescuerLevel)
        assertNull(perfil.rating)

        val llamada = transporte.llamadas.single()
        assertEquals("GET", llamada.metodo)
        assertEquals("/api/v1/users/me", llamada.path)
        assertEquals("jwt.perfil.1", llamada.accessToken)
        assertNull(llamada.jsonBody)
    }

    @Test
    fun me_con_rating_numerico_y_nivel_lo_conserva_como_texto() {
        val (api, _) = api(
            ok(
                200,
                """{"id":"a","fullName":"B","email":"b@uttt.edu.mx",
                    "phone":"+5215512345678","activeRole":"Rescatista",
                    "rescuerEnabled":true,"rescuerLevel":3,"rating":4.5}"""
            )
        )
        val perfil = (api.me("t") as UsersApi.ResultadoPerfil.Ok).perfil
        assertEquals("+5215512345678", perfil.phone)
        assertEquals(true, perfil.rescuerEnabled)
        assertEquals("3", perfil.rescuerLevel)
        assertEquals("4.5", perfil.rating)
    }

    @Test
    fun me_503_es_error_indisponible_sin_exito_falso() {
        val (api, _) = api(
            http(
                503,
                """{"code":"temporarily_unavailable",
                    "detail":"El servicio no está disponible temporalmente."}"""
            )
        )
        val resultado = api.me("t")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Error)
        val error = (resultado as UsersApi.ResultadoPerfil.Error).problema
        assertEquals(TipoProblema.INDISPONIBLE, error.tipo)
        assertEquals(503, error.httpStatus)
        assertEquals("El servicio no está disponible temporalmente.", error.detail)
    }

    @Test
    fun me_401_es_sesion_invalida_y_red_es_tipo_red() {
        val (api401, _) = api(http(401, """{"code":"authentication_failed"}"""))
        val r401 = api401.me("t") as UsersApi.ResultadoPerfil.Error
        assertEquals(TipoProblema.SESION_INVALIDA, r401.problema.tipo)

        val (apiRed, _) = api(red(AuthApi.TipoRed.CONEXION))
        val rRed = apiRed.me("t")
        assertTrue(rRed is UsersApi.ResultadoPerfil.Red)
        assertEquals(
            AuthApi.TipoRed.CONEXION,
            (rRed as UsersApi.ResultadoPerfil.Red).tipo
        )
    }

    // ================================================================
    // PATCH /users/me — solo campos modificados (guía §11)
    // ================================================================

    @Test
    fun actualizar_solo_fullName_envia_patch_sin_propiedad_phone() {
        val (api, transporte) = api(
            ok(200, """{"fullName":"Nuevo Nombre","email":"a@uttt.edu.mx"}""")
        )
        val resultado = api.actualizarPerfil("jwt.p", fullName = "Nuevo Nombre")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Ok)
        val llamada = transporte.llamadas.single()
        assertEquals("PATCH", llamada.metodo)
        assertEquals("/api/v1/users/me", llamada.path)
        assertEquals("""{"fullName":"Nuevo Nombre"}""", llamada.jsonBody)
        assertFalse(llamada.jsonBody!!.contains("phone"))
        assertFalse(llamada.jsonBody!!.contains("email"))
        assertFalse(llamada.jsonBody!!.contains("activeRole"))
    }

    @Test
    fun actualizar_phone_envia_solo_phone() {
        val (api, transporte) = api(
            ok(200, """{"phone":"+5215512345678"}""")
        )
        api.actualizarPerfil(
            "jwt.p",
            phone = UsersApi.PhonePatch.Valor("+5215512345678")
        )
        assertEquals(
            """{"phone":"+5215512345678"}""",
            transporte.llamadas.single().jsonBody
        )
    }

    @Test
    fun limpiar_phone_envia_null_explicito() {
        val (api, transporte) = api(ok(200, """{"phone":null}"""))
        api.actualizarPerfil("jwt.p", phone = UsersApi.PhonePatch.Limpiar)
        assertEquals("""{"phone":null}""", transporte.llamadas.single().jsonBody)
    }

    @Test
    fun phone_no_tocar_no_envia_la_propiedad() {
        val (api, transporte) = api(ok(200, """{"fullName":"X"}"""))
        api.actualizarPerfil("jwt.p", fullName = "X", phone = UsersApi.PhonePatch.NoTocar)
        assertFalse(transporte.llamadas.single().jsonBody!!.contains("phone"))
    }

    @Test
    fun actualizar_sin_campos_no_abre_red() {
        val (api, transporte) = api(ok(200, "{}"))
        val resultado = api.actualizarPerfil("jwt.p")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Error)
        assertEquals(
            TipoProblema.VALIDACION,
            (resultado as UsersApi.ResultadoPerfil.Error).problema.tipo
        )
        assertTrue(transporte.llamadas.isEmpty())
    }

    // ================================================================
    // PUT active-role (guía §12)
    // ================================================================

    @Test
    fun activar_rol_rescatista_envia_put_con_body_exacto() {
        val (api, transporte) = api(
            ok(200, """{"activeRole":"Rescatista"}""")
        )
        val resultado = api.activarRol("jwt.p", "Rescatista")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Ok)
        val llamada = transporte.llamadas.single()
        assertEquals("PUT", llamada.metodo)
        assertEquals("/api/v1/users/me/active-role", llamada.path)
        assertEquals("""{"activeRole":"Rescatista"}""", llamada.jsonBody)
    }

    @Test
    fun activar_rol_invalido_no_abre_red() {
        val (api, transporte) = api(ok(200, "{}"))
        val resultado = api.activarRol("jwt.p", "Admin")
        assertTrue(resultado is UsersApi.ResultadoPerfil.Error)
        assertEquals(
            TipoProblema.VALIDACION,
            (resultado as UsersApi.ResultadoPerfil.Error).problema.tipo
        )
        assertTrue(transporte.llamadas.isEmpty())
    }

    // ================================================================
    // rescuer-status y enrollment (guía §13–§14)
    // ================================================================

    @Test
    fun rescuer_status_parsea_estado_y_503_no_es_false() {
        val (api, transporte) = api(
            ok(200, """{"rescuerEnabled":true,"rescuerLevel":"Nivel 1"}""")
        )
        val resultado = api.rescuerStatus("jwt.r")
        assertTrue(resultado is UsersApi.ResultadoRescuer.Ok)
        val estado = (resultado as UsersApi.ResultadoRescuer.Ok).estado
        assertEquals(true, estado.rescuerEnabled)
        assertEquals("Nivel 1", estado.rescuerLevel)
        assertEquals("GET", transporte.llamadas.single().metodo)
        assertEquals("/api/v1/users/me/rescuer-status", transporte.llamadas.single().path)

        // 503 → Error (estado desconocido), jamás Ok(false).
        val (api503, _) = api(http(503, """{"code":"temporarily_unavailable"}"""))
        val r503 = api503.rescuerStatus("jwt.r")
        assertTrue(r503 is UsersApi.ResultadoRescuer.Error)
        assertEquals(
            TipoProblema.INDISPONIBLE,
            (r503 as UsersApi.ResultadoRescuer.Error).problema.tipo
        )
    }

    @Test
    fun rescuer_status_con_enabled_null_conserva_desconocido() {
        val (api, _) = api(ok(200, """{"rescuerLevel":null}"""))
        val estado = (api.rescuerStatus("t") as UsersApi.ResultadoRescuer.Ok).estado
        assertNull(estado.rescuerEnabled)
        assertNull(estado.rescuerLevel)
    }

    @Test
    fun inscripcion_serializa_version_explicita_sin_default() {
        val (api, transporte) = api(
            ok(200, """{"rescuerEnabled":true,"rescuerLevel":null}""")
        )
        api.enviarAlta("jwt.r", "academic-v1")
        val llamada = transporte.llamadas.single()
        assertEquals("POST", llamada.metodo)
        assertEquals("/api/v1/users/me/rescuer-enrollment", llamada.path)
        assertEquals(
            """{"acceptedRules":true,"rulesVersion":"academic-v1"}""",
            llamada.jsonBody
        )
        assertFalse(llamada.jsonBody!!.contains("\"acceptedRules\":\"true\""))
    }

    @Test
    fun inscripcion_con_version_invalida_no_abre_red() {
        val (api, transporte) = api(ok(201, "{}"))
        assertThrows(IllegalArgumentException::class.java) { api.enviarAlta("jwt.r", "mala\"versión") }
        assertThrows(IllegalArgumentException::class.java) { api.enviarAlta("jwt.r", "") }
        assertTrue(transporte.llamadas.isEmpty())
    }

    @Test
    fun ft13_solo_200_completo_con_booleano_superior_unico_confirma_elegibilidad() {
        val api = UsersApi()
        fun leer(body: String, status: Int = 200) = api.elegibilidadConfirmada(ok(status, body))
        assertEquals(true, leer("""{"rescuerEnabled":true,"rescuerLevel":null}"""))
        assertEquals(false, leer("""{"rescuerEnabled":false,"meta":{"x":[1,"a"]}}"""))
        for (body in listOf(
            """{"rescuerEnabled":null}""", """{"rescuerEnabled":"true"}""",
            """{"x":{"rescuerEnabled":true}}""", """{"rescuerEnabled":true,"rescuer\u0045nabled":false}""",
            """{"rescuerEnabled":true} sobra""", """{"rescuerEnabled":true,""", "<html>"
        )) assertNull(leer(body))
        assertNull(leer("""{"rescuerEnabled":true}""", 201))
        assertNull(api.elegibilidadConfirmada(ok(200, """{"rescuerEnabled":true}""").copy(lecturaFallida = true)))
    }

    @Test
    fun ft13_valida_version_ascii_y_el_alta_solo_envia_los_dos_campos_contractuales() {
        for (version in listOf("a", "9._-", "Z".repeat(64))) assertTrue(UsersApi.versionAltaValida(version))
        for (version in listOf("", "_v", ".v", "-v", "a\n", "ñ", "a".repeat(65))) {
            assertFalse(UsersApi.versionAltaValida(version))
        }
        val (api, transporte) = api(ok(200, "{}"))
        assertTrue(runCatching { api.enviarAlta("fixture", "-invalida") }.isFailure)
        assertTrue(transporte.llamadas.isEmpty())
        api.enviarAlta("fixture", "fixture-v1")
        assertEquals("""{"acceptedRules":true,"rulesVersion":"fixture-v1"}""", transporte.llamadas.single().jsonBody)
    }

    @Test
    fun conflicto_y_rate_limit_se_clasifican_con_retry_after() {
        val (api409, _) = api(http(409, """{"code":"order_state_conflict"}"""))
        val r409 = api409.rescuerStatus("t") as UsersApi.ResultadoRescuer.Error
        assertEquals(TipoProblema.CONFLICTO, r409.problema.tipo)
        assertEquals("order_state_conflict", r409.problema.code)

        val (api429, _) = api(http(429, """{"detail":"slow down"}""", retryAfter = 15))
        val r429 = api429.me("t") as UsersApi.ResultadoPerfil.Error
        assertEquals(TipoProblema.LIMITE, r429.problema.tipo)
        assertEquals(15, r429.problema.retryAfterSegundos)
    }

    // ================================================================
    // DELETE /users/me — cuenta (contrato §ACCOUNT DELETION)
    // ================================================================

    @Test
    fun eliminar_cuenta_envia_delete_sin_body_con_bearer() {
        val (api, transporte) = api(ok(204, ""))
        val r = api.eliminarCuenta("jwt.del.1")
        assertTrue(r is UsersApi.ResultadoEliminacion.Ok)

        val llamada = transporte.llamadas.single()
        assertEquals("DELETE", llamada.metodo)
        assertEquals("/api/v1/users/me", llamada.path)
        assertEquals("jwt.del.1", llamada.accessToken)
        assertNull(llamada.jsonBody)
    }

    @Test
    fun eliminar_cuenta_403_reauthentication_no_confirma_borrado() {
        val (api, _) = api(
            http(
                403,
                """{"status":403,"code":"reauthentication_required","detail":"Login reciente requerido"}"""
            )
        )
        val r = api.eliminarCuenta("jwt.del.2")
        assertTrue(r is UsersApi.ResultadoEliminacion.Error)
        val p = (r as UsersApi.ResultadoEliminacion.Error).problema
        assertEquals("reauthentication_required", p.code)
        assertEquals(TipoProblema.DENEGADO, p.tipo)
    }

    @Test
    fun eliminar_cuenta_409_entrega_activa_no_confirma_borrado() {
        val (api, _) = api(
            http(
                409,
                """{"status":409,"code":"active_delivery_conflict","detail":"Entrega activa"}"""
            )
        )
        val r = api.eliminarCuenta("jwt.del.3")
        assertTrue(r is UsersApi.ResultadoEliminacion.Error)
        val p = (r as UsersApi.ResultadoEliminacion.Error).problema
        assertEquals("active_delivery_conflict", p.code)
        assertEquals(TipoProblema.CONFLICTO, p.tipo)
    }

    @Test
    fun eliminar_cuenta_503_no_confirma_borrado() {
        val (api, _) = api(http(503, """{"code":"temporarily_unavailable"}"""))
        val r = api.eliminarCuenta("jwt.del.4")
        assertTrue(r is UsersApi.ResultadoEliminacion.Error)
        assertEquals(
            TipoProblema.INDISPONIBLE,
            (r as UsersApi.ResultadoEliminacion.Error).problema.tipo
        )
    }
}
