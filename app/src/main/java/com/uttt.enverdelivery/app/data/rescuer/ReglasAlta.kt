package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.remote.UsersApi

/**
 * Par inseparable: el texto que muestra la app ([RescuerReglas.textoConsentido]) y
 * la versión que Producto y Backend confirmen para él. La app no define ni supone
 * esa versión: si falta o no cumple el formato del contrato, no hay par ni envío.
 */
class ReglasAlta private constructor(val version: String) {
    val texto: String get() = RescuerReglas.textoConsentido

    fun autoriza(textoMostrado: String, versionEnviada: String): Boolean =
        textoMostrado == texto && versionEnviada == version

    companion object {
        fun conVersion(version: String?): ReglasAlta? =
            version?.takeIf(UsersApi::versionAltaValida)?.let(::ReglasAlta)
    }
}
