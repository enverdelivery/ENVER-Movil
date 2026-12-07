package com.uttt.enverdelivery.app.data

import com.uttt.enverdelivery.app.data.json.JsonLite
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.ui.screens.auth.ValidacionEntrada
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// Resultado de autenticación hacia la UI: éxito o error con mensaje honesto.
sealed class ResultadoAutenticacion {
    data object Exito : ResultadoAutenticacion()
    data class Error(val mensaje: String) : ResultadoAutenticacion()
}

interface AuthRepository {
    suspend fun iniciarSesion(correo: String, contrasena: String): ResultadoAutenticacion

    // Teléfono OBLIGATORIO para Android (el backend lo admite opcional; el
    // alta de repartidor lo exige). Ausente o inválido: error sin abrir red;
    // válido: se envía en E.164 (guía §7.1). El tipo admite null solo para
    // rechazarlo de forma explícita.
    suspend fun registrarCuenta(
        nombreCompleto: String,
        correo: String,
        contrasena: String,
        telefono: String? = null
    ): ResultadoAutenticacion

    // POST /api/v1/auth/logout con Bearer. Siempre protege la sesión local;
    // el mensaje distingue si el servidor confirmó (204) o no.
    suspend fun cerrarSesion(): ResultadoAutenticacion
}

// Implementación contra la API real (HTTPS). Validación de contrato en el
// cliente + mapeo de errores del servidor a mensajes comprensibles sin
// exponer información técnica sensible. Sin logs de tokens ni de cuerpos.
class AuthRepositoryApi(
    private val api: AuthApi,
    private val sesion: SessionManager,
    // AuthGraph provee el cliente del mismo entorno. No iniciar una llamada a
    // DEV implícita cuando el cliente de autenticación lo aporta otro llamador.
    private val leerPerfil: ((String) -> UsersApi.ResultadoPerfil)? = null
) : AuthRepository {

    override suspend fun iniciarSesion(
        correo: String,
        contrasena: String
    ): ResultadoAutenticacion = withContext(Dispatchers.IO) {
        val email = correo.trim()
        when {
            !ValidacionEntrada.esEmailValido(email) ->
                return@withContext ResultadoAutenticacion.Error(
                    "Escribe un correo electrónico válido."
                )
            contrasena.isEmpty() ->
                return@withContext ResultadoAutenticacion.Error("Escribe tu contraseña.")
        }

        when (val respuesta = api.iniciarSesion(email, contrasena)) {
            is AuthApi.Resultado.Ok -> {
                val token = JsonLite.stringField(respuesta.body, "accessToken")
                val expiraEn = JsonLite.intField(respuesta.body, "expiresIn")
                if (respuesta.code == 200 && token != null && expiraEn != null) {
                    // El login NO devuelve identidad: se conserva la del registro
                    // si el correo coincide; si es otra cuenta, se descarta.
                    val contexto = sesion.guardarSesionDeLogin(token, expiraEn, email)
                        ?: return@withContext sesionNoVigente()
                    // Hidratación post-login con GET /users/me (§10): el nombre
                    // real del servidor repara el fullName vacío tras re-login
                    // en otra cuenta o tras perder la identidad local.
                    val perfil = leerPerfil?.let { sesion.despacharSiVigente(contexto, it) }
                    ensureActive()
                    when (perfil) {
                        is UsersApi.ResultadoPerfil.Ok -> sesion.hidratarDesdePerfil(
                            contexto, perfil.perfil.fullName, perfil.perfil.email, perfil.perfil.id
                        )
                        is UsersApi.ResultadoPerfil.Error ->
                            sesion.invalidarPorHttp(contexto, perfil.problema.httpStatus)
                        else -> Unit // En red fallida se conserva la identidad local.
                    }
                    if (sesion.esVigente(contexto)) ResultadoAutenticacion.Exito else sesionNoVigente()
                } else {
                    ResultadoAutenticacion.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
                }
            }
            is AuthApi.Resultado.Http -> when {
                respuesta.code == 401 || respuesta.code == 403 ->
                    ResultadoAutenticacion.Error("Correo o contraseña incorrectos.")
                respuesta.code == 429 ->
                    ResultadoAutenticacion.Error(
                        "Demasiados intentos. Espera un momento y vuelve a intentar."
                    )
                respuesta.code in 400..499 ->
                    ResultadoAutenticacion.Error(
                        mensajeDelServidor(respuesta.body)
                            ?: "Revisa tus datos e intenta de nuevo."
                    )
                respuesta.code in 500..599 ->
                    ResultadoAutenticacion.Error(
                        "El servidor no está disponible ahora mismo. Intenta más tarde."
                    )
                else ->
                    ResultadoAutenticacion.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
            }
            is AuthApi.Resultado.Red ->
                ResultadoAutenticacion.Error(mensajeDeRed(respuesta))
        }
    }

    override suspend fun registrarCuenta(
        nombreCompleto: String,
        correo: String,
        contrasena: String,
        telefono: String?
    ): ResultadoAutenticacion = withContext(Dispatchers.IO) {
        val email = correo.trim()
        val telefonoE164 = normalizarTelefono(telefono)
        when {
            // Teléfono obligatorio en Android: se comprueba antes de abrir red.
            telefono.isNullOrBlank() ->
                return@withContext ResultadoAutenticacion.Error(
                    "El teléfono es obligatorio para crear tu cuenta."
                )
            nombreCompleto.isBlank() ->
                return@withContext ResultadoAutenticacion.Error(
                    "Escribe tu nombre completo."
                )
            !ValidacionEntrada.esEmailValido(email) ->
                return@withContext ResultadoAutenticacion.Error(
                    "Escribe un correo electrónico válido."
                )
            !ValidacionEntrada.esEmailInstitucional(email) ->
                return@withContext ResultadoAutenticacion.Error(
                    "El correo debe ser institucional y terminar en @uttt.edu.mx."
                )
            contrasena.isEmpty() ->
                return@withContext ResultadoAutenticacion.Error(
                    "Escribe una contraseña."
                )
            !ValidacionEntrada.esPasswordSegura(contrasena) ->
                return@withContext ResultadoAutenticacion.Error(
                    "La contraseña debe tener al menos 12 caracteres."
                )
            // Teléfono capturado pero no normalizable a E.164: se rechaza
            // antes de abrir red (nunca se envía un formato inventado).
            telefonoE164 == null ->
                return@withContext ResultadoAutenticacion.Error(
                    "Escribe un teléfono válido de 10 dígitos."
                )
        }

        when (val respuesta = api.registrar(nombreCompleto, email, contrasena, telefonoE164)) {
            is AuthApi.Resultado.Ok ->
                if (respuesta.code == 201) {
                    // El registro devuelve id (UUID), fullName y email: se
                    // conservan (cifrados) como identidad para saludo/perfil
                    // tras el login. Si el cuerpo no los trae, se usa lo que
                    // el usuario escribió (es su propio dato, nunca inventado).
                    // Sin contraseña. id vacío si el backend no lo confirma.
                    val idRespuesta =
                        JsonLite.stringField(respuesta.body, "id")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    val nombreRespuesta =
                        JsonLite.stringField(respuesta.body, "fullName")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    val correoRespuesta =
                        JsonLite.stringField(respuesta.body, "email")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    sesion.guardarIdentidadDeRegistro(
                        fullName = nombreRespuesta ?: nombreCompleto.trim(),
                        email = correoRespuesta ?: email,
                        id = idRespuesta ?: ""
                    )
                    ResultadoAutenticacion.Exito
                } else {
                    ResultadoAutenticacion.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
                }
            is AuthApi.Resultado.Http -> when {
                respuesta.code == 409 ->
                    ResultadoAutenticacion.Error("Ese correo ya está registrado.")
                respuesta.code in 400..499 ->
                    ResultadoAutenticacion.Error(
                        mensajeDelServidor(respuesta.body)
                            ?: "Revisa los datos del registro."
                    )
                // Contrato: ante 5xx el alta pudo persistir; no se afirma que falló.
                respuesta.code in 500..599 ->
                    ResultadoAutenticacion.Error(
                        "No pudimos confirmar tu registro. Es posible que tu cuenta ya exista: " +
                            "intenta iniciar sesión antes de registrarte de nuevo."
                    )
                else ->
                    ResultadoAutenticacion.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
            }
            is AuthApi.Resultado.Red ->
                ResultadoAutenticacion.Error(mensajeDeRed(respuesta))
        }
    }

    override suspend fun cerrarSesion(): ResultadoAutenticacion =
        withContext(Dispatchers.IO) {
            val contexto = sesion.capturarParaCierre()
                ?: return@withContext ResultadoAutenticacion.Error(
                    "No había una sesión activa; se aseguró el cierre local."
                )
            val respuesta = sesion.despacharSiVigente(contexto, api::cerrarSesion)
                ?: return@withContext sesionNoVigente()
            if (!sesion.cerrarSesionLocal(contexto)) return@withContext sesionNoVigente()

            when (respuesta) {
                is AuthApi.Resultado.Ok ->
                    if (respuesta.code == 204) {
                        ResultadoAutenticacion.Exito
                    } else {
                        ResultadoAutenticacion.Error(
                            "El servidor no confirmó el cierre de sesión. " +
                                "Se cerró la sesión en este dispositivo."
                        )
                    }
                is AuthApi.Resultado.Http -> {
                    // Logout explícito: se cierra localmente aun si falla el servidor.
                    if (respuesta.code == 401 || respuesta.code == 403) {
                        ResultadoAutenticacion.Error(
                            "El servidor rechazó la sesión. " +
                                "Se cerró la sesión en este dispositivo."
                        )
                    } else {
                        ResultadoAutenticacion.Error(
                            "No se pudo confirmar el cierre en el servidor. " +
                                "Se cerró la sesión en este dispositivo."
                        )
                    }
                }
                is AuthApi.Resultado.Red -> {
                    ResultadoAutenticacion.Error(
                        "No se pudo confirmar el cierre en el servidor. " +
                            "Se cerró la sesión en este dispositivo."
                    )
                }
            }
        }

    private fun sesionNoVigente() =
        ResultadoAutenticacion.Error("La sesión ya no está activa.")

    // Teléfono a E.164 (guía §7.1): 10 dígitos locales → +52<número>
    // (formato del contrato y de DEV: +525512345678, sin el 1); valores
    // que ya traen "+" se conservan si son dígitos y caben en 3–16
    // caracteres. Devuelve null si no es normalizable (opcional ausente
    // también da null, pero sin tratarse como error: lo decide el caller).
    private fun normalizarTelefono(telefono: String?): String? {
        val limpio = telefono?.trim()?.replace(Regex("[\\s-]"), "").orEmpty()
        if (limpio.isEmpty()) return null
        if (limpio.startsWith("+")) {
            val digitos = limpio.drop(1)
            val valido = digitos.length in 2..15 && digitos.all { it.isDigit() }
            return if (valido) limpio else null
        }
        if (limpio.length == 10 && limpio.all { it.isDigit() }) return "+52$limpio"
        return null
    }

    // Mensaje diferenciado según la causa del fallo de red, sin exponer
    // detalles técnicos al usuario final.
    private fun mensajeDeRed(respuesta: AuthApi.Resultado.Red): String =
        when (respuesta.tipo) {
            AuthApi.TipoRed.TIMEOUT ->
                "El servidor tardó demasiado en responder. Intenta de nuevo."
            AuthApi.TipoRed.TLS ->
                "No se pudo establecer una conexión segura con el servidor."
            AuthApi.TipoRed.CONEXION, AuthApi.TipoRed.OTRO ->
                "No se pudo conectar con el servidor. Revisa tu conexión."
        }

    // Extrae un mensaje amigable del cuerpo de error del servidor (campos
    // "message"/"error"/"detail"). Si no hay mensaje utilizable, null.
    private fun mensajeDelServidor(body: String?): String? {
        val candidatos = listOf("message", "error", "detail")
        for (clave in candidatos) {
            val valor = JsonLite.stringField(body, clave)?.trim()
            if (!valor.isNullOrEmpty() && valor.length <= 200) return valor
        }
        return null
    }
}
