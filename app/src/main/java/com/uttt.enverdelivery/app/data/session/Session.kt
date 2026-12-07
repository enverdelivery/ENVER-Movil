package com.uttt.enverdelivery.app.data.session

// Sesión local de autenticación: accessToken (JWT) + instante de expiración.
// El contrato del backend NO ofrece refresh token: al expirar se limpia la
// sesión y el usuario vuelve a iniciar sesión.
data class Session(
    val accessToken: String,
    val expiresAtMillis: Long
) {
    fun isExpired(nowMillis: Long): Boolean = nowMillis >= expiresAtMillis
}

// Identidad real devuelta por el registro (id UUID + fullName + email). Se
// conserva como metadato cifrado para saludo/perfil después del login (el
// contrato de login NO devuelve identidad y el JWT sólo trae sub/jti/iss/aud).
// id queda vacío cuando el backend no lo confirma o en login sin registro previo.
// Se descarta al cerrar sesión o al iniciar sesión con otro correo.
data class Identidad(
    val fullName: String,
    val email: String,
    val id: String = ""
)

// Almacenamiento seguro del token. La implementación de producción cifra con
// Android Keystore (KeystoreTokenStorage); las pruebas usan un doble en memoria.
// Prohibido guardar el token en texto plano ni exponerlo en logs.
// Ciclo de vida:
// - clearSession(): sólo token (expiración de la sesión; la identidad sobrevive
//   para que un re-login del mismo usuario conserve su nombre).
// - clear(): TODO, incluida la identidad (cierre de sesión / fail-safe).
interface TokenStorage {
    fun save(session: Session)
    fun load(): Session?
    fun clearSession()
    fun clear()
    fun saveIdentity(fullName: String, email: String, id: String = "")
    fun loadIdentity(): Identidad?
    fun clearIdentity()
}
