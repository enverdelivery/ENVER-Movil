package com.uttt.enverdelivery.app.data

import com.uttt.enverdelivery.app.BuildConfig

// SOLO variante debug (src/debug): compara contra credenciales de prueba
// definidas en local.properties (no versionado) y expuestas vía BuildConfig.
// Es una llave LOCAL para explorar la app; NO es autenticación del backend y
// no debe tratarse como sesión real. En release existe un stub sin bypass.
object AccesoPruebaDebug {
    fun validar(correo: String, contrasena: String): Boolean {
        if (!BuildConfig.DEBUG) return false
        val correoPrueba = BuildConfig.DEV_TEST_EMAIL
        val contrasenaPrueba = BuildConfig.DEV_TEST_PASSWORD
        if (correoPrueba.isEmpty() || contrasenaPrueba.isEmpty()) return false
        return correo == correoPrueba && contrasena == contrasenaPrueba
    }
}
