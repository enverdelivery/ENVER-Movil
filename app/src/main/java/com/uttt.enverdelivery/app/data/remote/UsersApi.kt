package com.uttt.enverdelivery.app.data.remote

import com.uttt.enverdelivery.app.data.json.JsonLite
import java.net.URI

// Cliente de perfil, roles y estado de rescuerista (guía §10–§14).
// DTOs defensivos con nullables: un campo ausente o null del backend se
// conserva como null (nunca se inventa datos). rescuerEnabled null NO es
// false: representa el estado "desconocido/no disponible" (guía §13).
class UsersApi(private val transporte: TransporteHttp = EnverHttp()) {

    data class PerfilDto(
        val id: String?,
        val fullName: String?,
        val email: String?,
        val phone: String?,
        val activeRole: String?,
        val rescuerEnabled: Boolean?,
        val rescuerLevel: String?,
        val rating: String?
    )

    data class EstadoRescuerDto(
        val rescuerEnabled: Boolean?,
        val rescuerLevel: String?
    )

    sealed class ResultadoPerfil {
        data class Ok(val perfil: PerfilDto) : ResultadoPerfil()
        data class Error(val problema: ProblemaHttp) : ResultadoPerfil()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoPerfil()
    }

    sealed class ResultadoRescuer {
        data class Ok(val estado: EstadoRescuerDto) : ResultadoRescuer()
        data class Error(val problema: ProblemaHttp) : ResultadoRescuer()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoRescuer()
    }

    // Tratamiento del teléfono en PATCH (guía §11): no enviar la
    // propiedad, enviar un valor nuevo o enviar null explícito para
    // eliminarla.
    sealed class PhonePatch {
        data object NoTocar : PhonePatch()
        data class Valor(val e164: String) : PhonePatch()
        data object Limpiar : PhonePatch()
    }

    // GET /api/v1/users/me — fuente principal de identidad tras login.
    fun me(accessToken: String): ResultadoPerfil =
        mapearPerfil(transporte.get("perfil", USERS_ME_PATH, accessToken))

    // PATCH /api/v1/users/me — solo fullName y/o phone; se envían
    // únicamente las propiedades modificadas (sin "phone": null salvo
    // que se pida limpiar; nunca email/activeRole/rescuer*/rating).
    fun actualizarPerfil(
        accessToken: String,
        fullName: String? = null,
        phone: PhonePatch = PhonePatch.NoTocar
    ): ResultadoPerfil {
        val campos = mutableListOf<Pair<String, String?>>()
        fullName?.let { campos.add("fullName" to it) }
        when (phone) {
            is PhonePatch.Valor -> campos.add("phone" to phone.e164)
            PhonePatch.Limpiar -> campos.add("phone" to null)
            PhonePatch.NoTocar -> Unit
        }
        if (campos.isEmpty()) {
            return ResultadoPerfil.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "sin_cambios",
                    detail = "No hay cambios para guardar."
                )
            )
        }
        val cuerpo = JsonLite.bodyPares(*campos.toTypedArray())
        return mapearPerfil(transporte.patch("actualizarPerfil", USERS_ME_PATH, cuerpo, accessToken))
    }

    // PUT /api/v1/users/me/active-role — solo interfaz (Solicitante |
    // Rescatista); la autorización real es rescuerEnabled (guía §12).
    fun activarRol(accessToken: String, rol: String): ResultadoPerfil {
        if (rol != ROL_SOLICITANTE && rol != ROL_RESCATISTA) {
            return ResultadoPerfil.Error(
                ProblemaHttp(
                    tipo = TipoProblema.VALIDACION,
                    httpStatus = null,
                    code = "rol_invalido",
                    detail = "Rol no admitido."
                )
            )
        }
        val cuerpo = JsonLite.body("activeRole" to rol)
        return mapearPerfil(transporte.put("activarRol", ACTIVE_ROLE_PATH, cuerpo, accessToken))
    }

    // GET /api/v1/users/me/rescuer-status — fuente de verdad del estado.
    fun rescuerStatus(accessToken: String): ResultadoRescuer =
        mapearRescuer(transporte.get("rescuerStatus", RESCUER_STATUS_PATH, accessToken))

    // FT-13: separar transporte y confirmación. No usar el mapeo tolerante del host FT-12.
    internal fun leerElegibilidadAlta(credencial: String): EnverHttp.Respuesta =
        transporte.get("rescuerStatus", RESCUER_STATUS_PATH, credencial)

    internal fun leerPerfilAlta(credencial: String): EnverHttp.Respuesta =
        transporte.get("perfil", USERS_ME_PATH, credencial)

    // El contrato de alta solo admite estos dos campos; sin datos bancarios.
    // La autorización del par texto/versión la exige AltaRescatista.
    internal fun enviarAlta(credencial: String, version: String): EnverHttp.Respuesta {
        require(versionAltaValida(version))
        return transporte.post("inscribirRescatista", RESCUER_ENROLLMENT_PATH,
            """{"acceptedRules":true,"rulesVersion":"$version"}""", credencial)
    }

    internal fun enviarTelefonoPerfil(credencial: String, e164: String): EnverHttp.Respuesta =
        transporte.patch("actualizarPerfil", USERS_ME_PATH, JsonLite.bodyPares("phone" to e164), credencial)

    internal fun elegibilidadConfirmada(r: EnverHttp.Respuesta): Boolean? =
        objeto200(r)?.get("rescuerEnabled")?.toBooleanStrictOrNull()

    internal fun titularYTelefono(r: EnverHttp.Respuesta): Pair<String?, String?>? =
        objeto200(r)?.let { campos ->
            JsonLite.stringField("{\"v\":${campos["id"]}}", "v") to
                JsonLite.stringField("{\"v\":${campos["phone"]}}", "v")
        }

    private fun objeto200(r: EnverHttp.Respuesta): Map<String, String>? {
        if (r.httpStatus != 200 || r.lecturaFallida) return null
        val ok = r.resultado as? AuthApi.Resultado.Ok ?: return null
        val body = ok.body ?: return null
        if (ok.code != 200 || body.length > 16_384 || '\uFFFD' in body) return null
        return ObjetoAlta(body).leer()
    }

    // DELETE /api/v1/users/me — 204 confirma borrado. Solo con login reciente
    // (≤300 s). 409 active_delivery_conflict / 403 reauthentication_required.
    sealed class ResultadoEliminacion {
        data object Ok : ResultadoEliminacion()
        data class Error(val problema: ProblemaHttp) : ResultadoEliminacion()
        data class Red(val tipo: AuthApi.TipoRed) : ResultadoEliminacion()
    }

    fun eliminarCuenta(accessToken: String): ResultadoEliminacion {
        val r = transporte.delete("eliminarCuenta", USERS_ME_PATH, accessToken)
        return when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) ResultadoEliminacion.Ok
                else ResultadoEliminacion.Error(
                    ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Http ->
                ResultadoEliminacion.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoEliminacion.Red(res.tipo)
        }
    }


    private fun mapearPerfil(r: EnverHttp.Respuesta): ResultadoPerfil =
        when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoPerfil.Ok(
                        PerfilDto(
                            id = JsonLite.stringField(res.body, "id"),
                            fullName = JsonLite.stringField(res.body, "fullName"),
                            email = JsonLite.stringField(res.body, "email"),
                            phone = JsonLite.stringField(res.body, "phone"),
                            activeRole = JsonLite.stringField(res.body, "activeRole"),
                            rescuerEnabled = JsonLite.boolField(res.body, "rescuerEnabled"),
                            rescuerLevel = JsonLite.rawField(res.body, "rescuerLevel"),
                            rating = JsonLite.rawField(res.body, "rating")
                        )
                    )
                } else {
                    ResultadoPerfil.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoPerfil.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoPerfil.Red(res.tipo)
        }

    private fun mapearRescuer(r: EnverHttp.Respuesta): ResultadoRescuer =
        when (val res = r.resultado) {
            is AuthApi.Resultado.Ok ->
                if (res.code in 200..299) {
                    ResultadoRescuer.Ok(
                        EstadoRescuerDto(
                            rescuerEnabled = JsonLite.boolField(res.body, "rescuerEnabled"),
                            rescuerLevel = JsonLite.rawField(res.body, "rescuerLevel")
                        )
                    )
                } else {
                    ResultadoRescuer.Error(
                        ProblemasHttp.de(r.resultado, r.retryAfterSegundos)
                            ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                    )
                }
            is AuthApi.Resultado.Http ->
                ResultadoRescuer.Error(
                    ProblemasHttp.de(res, r.retryAfterSegundos)
                        ?: ProblemaHttp(TipoProblema.OTRO, res.code, null, null)
                )
            is AuthApi.Resultado.Red ->
                ResultadoRescuer.Red(res.tipo)
        }

    companion object {
        const val USERS_ME_PATH = "/api/v1/users/me"
        const val ACTIVE_ROLE_PATH = "/api/v1/users/me/active-role"
        const val RESCUER_STATUS_PATH = "/api/v1/users/me/rescuer-status"
        const val RESCUER_ENROLLMENT_PATH = "/api/v1/users/me/rescuer-enrollment"
        const val ROL_SOLICITANTE = "Solicitante"
        const val ROL_RESCATISTA = "Rescatista"
        private val VERSION_ALTA = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")

        internal fun versionAltaValida(version: String): Boolean = VERSION_ALTA.matches(version)

        /** Pruebas: cliente limitado a un servidor loopback. */
        internal fun paraAltaFixture(origen: String, nanoTime: () -> Long = System::nanoTime): UsersApi {
            val uri = URI(origen)
            require(uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port in 1..65535 &&
                uri.rawUserInfo == null && uri.rawPath.isEmpty() && uri.rawQuery == null && uri.rawFragment == null)
            return UsersApi(EnverHttp(origen, true, 5_000, nanoTime, {}))
        }
    }
}

// Objeto JSON completo y acotado; no se buscan campos dentro de cadenas u objetos anidados.
private class ObjetoAlta(private val body: String) {
    private var pos = 0

    fun leer(): Map<String, String>? {
        val campos = mutableMapOf<String, String>()
        if (!objeto(0, campos)) return null
        espacios()
        return campos.takeIf { pos == body.length }
    }

    private fun espacios() {
        while (pos < body.length && body[pos] in " \t\r\n") pos++
    }

    private fun tomar(c: Char): Boolean {
        espacios()
        if (body.getOrNull(pos) != c) return false
        pos++
        return true
    }

    private fun token(patron: Regex): String? = patron.matchAt(body, pos)?.value?.also { pos += it.length }

    private fun objeto(nivel: Int, campos: MutableMap<String, String>? = null): Boolean {
        if (!tomar('{')) return false
        if (tomar('}')) return true
        do {
            espacios()
            val clave = token(CADENA) ?: return false
            if (!tomar(':')) return false
            espacios()
            val inicio = pos
            if (!valor(nivel + 1)) return false
            if (campos != null) {
                val nombre = JsonLite.stringField("{\"v\":$clave}", "v") ?: return false
                if (campos.put(nombre, body.substring(inicio, pos)) != null) return false
            }
        } while (tomar(','))
        return tomar('}')
    }

    private fun valor(nivel: Int): Boolean {
        if (nivel > 16) return false
        espacios()
        return when (body.getOrNull(pos)) {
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

    private companion object {
        val CADENA = Regex(""""(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+"""")
        val ESCALAR = Regex("""true|false|null|-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")
    }
}
