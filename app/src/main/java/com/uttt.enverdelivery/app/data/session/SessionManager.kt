package com.uttt.enverdelivery.app.data.session

import java.util.UUID

// Gestión CENTRALIZADA de la sesión: única puerta para guardar, leer y limpiar
// el token y la identidad, y para incorporar "Authorization: Bearer <accessToken>"
// en las futuras peticiones autenticadas. Reglas:
// - Expiración respetada (expiresIn del backend; hoy 900 s). NO existe refresh
//   token: al expirar se limpia el TOKEN y toca volver a iniciar sesión; la
//   identidad (fullName/email del registro) sobrevive para el re-login.
// - Token rechazado/expirado → limpieza inmediata (fail-safe).
// - Cierre de sesión → se limpia TODO: token + identidad (nada del usuario
//   anterior queda en el dispositivo).
// - Cambio de cuenta: si el correo del login no coincide con la identidad
//   guardada, ésta se descarta antes de abrir la sesión.
// - Nunca imprime ni registra el token ni la identidad.
class SessionManager(
    private val storage: TokenStorage,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    // Solo en memoria. Un login nuevo invalida el anterior incluso con el mismo Bearer.
    private var generacion = Any()
    private var perfilVerificado: UUID? = null

    class ContextoOperacion internal constructor(
        internal val generacion: Any,
        internal val credencial: String,
        val perfilId: UUID?
    ) {
        override fun toString(): String = "ContextoOperacion(redactado)"
    }

    @Synchronized
    fun guardarSesion(accessToken: String, expiraEnSegundos: Int) {
        invalidarGeneracion()
        val expiraEnMillis = expiraEnSegundos.coerceAtLeast(0).toLong() * 1000L
        storage.save(Session(accessToken, clock() + expiraEnMillis))
    }

    // Login: guarda la sesión y resuelve la identidad local.
    // - Mismo correo que la identidad guardada → se conserva fullName+email.
    // - Otro correo o sin identidad previa → se descarta lo anterior y se
    //   guarda SOLO el correo escrito por el usuario (dato real del login;
    //   el contrato de login NO devuelve fullName).
    //   fullName vacío → la UI muestra placeholder de nombre honesto, nunca
    //   el nombre de otra cuenta ni un nombre inventado.
    // - Tras el login el caller DEBE hidratar con GET /users/me (fullName
    //   real del servidor) vía hidratarDesdePerfil; sin eso el nombre
    //   permanece vacío hasta abrir Perfil.
    @Synchronized
    fun guardarSesionDeLogin(
        accessToken: String,
        expiraEnSegundos: Int,
        correoIngresado: String
    ): ContextoOperacion? {
        val correo = correoIngresado.trim()
        val identidad = storage.loadIdentity()
        val conservada = identidad != null &&
            identidad.email.equals(correo, ignoreCase = true)
        if (identidad != null && !conservada) {
            storage.clearIdentity()
        }
        if (!conservada && correo.isNotEmpty()) {
            storage.saveIdentity(fullName = "", email = correo, id = "")
        }
        guardarSesion(accessToken, expiraEnSegundos)
        return capturarOperacion()
    }

    // Metadatos del registro (respuesta 201): id UUID, nombre y correo reales,
    // sin contraseña. Se guardan cifrados y se conservan hasta el cierre de sesión.
    @Synchronized
    fun guardarIdentidadDeRegistro(fullName: String, email: String, id: String = "") {
        storage.saveIdentity(fullName, email, id)
    }

    // Solo para datos del perfil autenticado leído con el contexto original.
    @Synchronized
    fun hidratarDesdePerfil(
        contexto: ContextoOperacion, fullName: String?, email: String?, id: String?
    ): Boolean {
        if (!esVigente(contexto)) return false
        val nombre = fullName?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val correo = email?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val actual = storage.loadIdentity()
        // El correo solo protege los metadatos de presentación; no acredita titularidad.
        if (actual != null && !actual.email.equals(correo, ignoreCase = true)) return false
        val vinculado = vincularPerfilAutenticado(contexto, id) ?: return false
        storage.saveIdentity(
            fullName = nombre,
            email = correo,
            id = vinculado.perfilId.toString()
        )
        return true
    }

    @Synchronized
    fun capturarOperacion(requierePerfil: Boolean = false): ContextoOperacion? {
        val token = tokenActual()?.takeIf { it.isNotBlank() } ?: return null
        if (requierePerfil && perfilVerificado == null) return null
        return ContextoOperacion(generacion, token, perfilVerificado)
    }

    // El llamador debe aportar el ID de un GET de perfil autenticado con este contexto,
    // nunca de Identidad persistida, correo o claims locales.
    @Synchronized
    fun vincularPerfilAutenticado(contexto: ContextoOperacion, id: String?): ContextoOperacion? {
        if (!esVigente(contexto) || id == null || !FORMATO_UUID.matches(id)) return null
        val uuid = UUID.fromString(id)
        if (uuid == UUID_NULO || (perfilVerificado != null && perfilVerificado != uuid)) return null
        perfilVerificado = uuid
        return ContextoOperacion(generacion, contexto.credencial, uuid)
    }

    @Synchronized
    fun esVigente(contexto: ContextoOperacion): Boolean =
        contexto.generacion === generacion &&
            tokenActual() == contexto.credencial &&
            (contexto.perfilId == null || contexto.perfilId == perfilVerificado)

    // Llamar desde IO, inmediatamente antes de cada petición. No retener el
    // monitor durante la red: un envío admitido puede quedar en vuelo al salir.
    internal fun <T : Any> despacharSiVigente(contexto: ContextoOperacion, peticion: (String) -> T): T? {
        if (!esVigente(contexto)) return null
        return peticion(contexto.credencial)
    }

    // Callback corto, síncrono, sin I/O ni transiciones de sesión.
    @Synchronized
    fun aplicarSiVigente(contexto: ContextoOperacion, aplicar: () -> Unit): Boolean {
        if (!esVigente(contexto)) return false
        aplicar()
        return true
    }

    // Devuelve true solo si un 401 de una petición protegida cerró la sesión.
    // El caller puede invocar la navegación de recuperación existente en ese caso.
    fun invalidarPorHttp(contexto: ContextoOperacion, httpStatus: Int?): Boolean =
        httpStatus == 401 && cerrarSesionLocal(contexto)

    // Identidad disponible para saludo/perfil; null cuando no hay (aún sin
    // registro en este dispositivo o tras cerrar sesión).
    @Synchronized
    fun identidad(): Identidad? = storage.loadIdentity()

    // Devuelve el token solo si la sesión existe y no expiró; si expiró, limpia
    // sólo el token (la identidad permanece para el próximo login).
    fun tokenActual(): String? = sesionActual()?.accessToken

    @Synchronized
    fun sesionActual(): Session? {
        val session = storage.load() ?: return null
        return if (session.isExpired(clock())) {
            invalidarGeneracion()
            storage.clearSession()
            null
        } else {
            session
        }
    }

    // Encabezado para peticiones autenticadas; null cuando no hay sesión válida.
    fun authorizationBearer(): String? =
        tokenActual()?.let { "Bearer $it" }

    @Synchronized
    fun cerrarSesionLocal() {
        invalidarGeneracion()
        storage.clear()
    }

    @Synchronized
    fun cerrarSesionLocal(contexto: ContextoOperacion): Boolean {
        if (!esVigente(contexto)) return false
        cerrarSesionLocal()
        return true
    }

    @Synchronized
    internal fun capturarParaCierre(): ContextoOperacion? =
        capturarOperacion().also { if (it == null) cerrarSesionLocal() }

    fun haySesion(): Boolean = sesionActual() != null

    private fun invalidarGeneracion() {
        generacion = Any()
        perfilVerificado = null
    }

    private companion object {
        val FORMATO_UUID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val UUID_NULO = UUID(0, 0)
    }
}
