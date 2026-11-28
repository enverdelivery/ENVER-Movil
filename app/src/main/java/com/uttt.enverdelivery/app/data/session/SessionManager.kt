package com.uttt.enverdelivery.app.data.session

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
    fun guardarSesion(accessToken: String, expiraEnSegundos: Int) {
        val expiraEnMillis = expiraEnSegundos.coerceAtLeast(0).toLong() * 1000L
        storage.save(Session(accessToken, clock() + expiraEnMillis))
    }

    // Login: guarda la sesión y resuelve la identidad local.
    // - Mismo correo que la identidad guardada → se conserva fullName+email.
    // - Otro correo o sin identidad previa → se descarta lo anterior y se
    //   guarda SOLO el correo escrito por el usuario (dato real del login;
    //   el contrato de login NO devuelve fullName ni hay endpoint de perfil).
    //   fullName vacío → la UI muestra placeholder de nombre honesto, nunca
    //   el nombre de otra cuenta ni un nombre inventado.
    fun guardarSesionDeLogin(
        accessToken: String,
        expiraEnSegundos: Int,
        correoIngresado: String
    ) {
        val correo = correoIngresado.trim()
        val identidad = storage.loadIdentity()
        val conservada = identidad != null &&
            identidad.email.equals(correo, ignoreCase = true)
        if (identidad != null && !conservada) {
            storage.clearIdentity()
        }
        if (!conservada && correo.isNotEmpty()) {
            storage.saveIdentity(fullName = "", email = correo)
        }
        guardarSesion(accessToken, expiraEnSegundos)
    }

    // Metadatos del registro (respuesta 201): nombre y correo reales, sin
    // contraseña. Se guardan cifrados y se conservan hasta el cierre de sesión.
    fun guardarIdentidadDeRegistro(fullName: String, email: String) {
        storage.saveIdentity(fullName, email)
    }

    // Identidad disponible para saludo/perfil; null cuando no hay (aún sin
    // registro en este dispositivo o tras cerrar sesión).
    fun identidad(): Identidad? = storage.loadIdentity()

    // Devuelve el token solo si la sesión existe y no expiró; si expiró, limpia
    // sólo el token (la identidad permanece para el próximo login).
    fun tokenActual(): String? = sesionActual()?.accessToken

    fun sesionActual(): Session? {
        val session = storage.load() ?: return null
        return if (session.isExpired(clock())) {
            storage.clearSession()
            null
        } else {
            session
        }
    }

    // Encabezado para peticiones autenticadas; null cuando no hay sesión válida.
    fun authorizationBearer(): String? =
        tokenActual()?.let { "Bearer $it" }

    fun cerrarSesionLocal() {
        storage.clear()
    }

    fun haySesion(): Boolean = sesionActual() != null
}
