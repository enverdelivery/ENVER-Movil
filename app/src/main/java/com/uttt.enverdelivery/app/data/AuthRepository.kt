package com.uttt.enverdelivery.app.data

import com.uttt.enverdelivery.app.data.json.JsonLite
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.ui.screens.auth.ValidacionEntrada
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Resultado de autenticación hacia la UI: éxito o error con mensaje honesto.
sealed class ResultadoAutenticacion {
    data object Exito : ResultadoAutenticacion()
    data class Error(val mensaje: String) : ResultadoAutenticacion()
}

interface AuthRepository {
    suspend fun iniciarSesion(correo: String, contrasena: String): ResultadoAutenticacion

    // El teléfono NO se envía: el backend aún no lo admite. Se conserva el
    // parámetro fuera de la interfaz; la UI lo trata como opcional.
    suspend fun registrarCuenta(
        nombreCompleto: String,
        correo: String,
        contrasena: String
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
    private val sesion: SessionManager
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
                    sesion.guardarSesionDeLogin(token, expiraEn, email)
                    ResultadoAutenticacion.Exito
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
        contrasena: String
    ): ResultadoAutenticacion = withContext(Dispatchers.IO) {
        val email = correo.trim()
        when {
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
        }

        when (val respuesta = api.registrar(nombreCompleto, email, contrasena)) {
            is AuthApi.Resultado.Ok ->
                if (respuesta.code == 201) {
                    // El registro devuelve id, fullName y email: se conservan
                    // (cifrados) como identidad para saludo/perfil tras el login.
                    // Si el cuerpo no los trae, se usa lo que el usuario escribió
                    // (es su propio dato, nunca inventado). Sin contraseña.
                    val nombreRespuesta =
                        JsonLite.stringField(respuesta.body, "fullName")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    val correoRespuesta =
                        JsonLite.stringField(respuesta.body, "email")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    sesion.guardarIdentidadDeRegistro(
                        fullName = nombreRespuesta ?: nombreCompleto.trim(),
                        email = correoRespuesta ?: email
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

    override suspend fun cerrarSesion(): ResultadoAutenticacion =
        withContext(Dispatchers.IO) {
            val token = sesion.tokenActual()
            if (token == null) {
                // Sin sesión local no hay nada que enviar: se asegura el estado
                // limpio y se informa sin fingir una llamada al servidor.
                sesion.cerrarSesionLocal()
                return@withContext ResultadoAutenticacion.Error(
                    "No había una sesión activa; se aseguró el cierre local."
                )
            }

            when (val respuesta = api.cerrarSesion(token)) {
                is AuthApi.Resultado.Ok ->
                    if (respuesta.code == 204) {
                        sesion.cerrarSesionLocal()
                        ResultadoAutenticacion.Exito
                    } else {
                        sesion.cerrarSesionLocal()
                        ResultadoAutenticacion.Error(
                            "El servidor no confirmó el cierre de sesión. " +
                                "Se cerró la sesión en este dispositivo."
                        )
                    }
                is AuthApi.Resultado.Http -> {
                    // Cualquier rechazo (incluido 401 = token inválido/expirado)
                    // prioriza proteger la sesión local.
                    sesion.cerrarSesionLocal()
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
                    sesion.cerrarSesionLocal()
                    ResultadoAutenticacion.Error(
                        "No se pudo confirmar el cierre en el servidor. " +
                            "Se cerró la sesión en este dispositivo."
                    )
                }
            }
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
