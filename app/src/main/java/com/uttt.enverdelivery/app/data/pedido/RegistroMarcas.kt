package com.uttt.enverdelivery.app.data.pedido

import android.content.Context

/**
 * Marcas por cuenta que deben sobrevivir al cierre del proceso (p. ej. «esta valoración ya se
 * envió»). Solo guardan identificadores de pedido, nunca contenido, y se aíslan por clave de cuenta.
 * La fuente de verdad sigue siendo el servidor (409 `rating_already_exists`); esto evita volver a
 * ofrecer el formulario mientras no se pueda consultar.
 */
interface RegistroMarcas {
    fun cargar(cuenta: String, tipo: String): Set<String>
    fun agregar(cuenta: String, tipo: String, idPedido: String)
}

class PrefsRegistroMarcas(context: Context) : RegistroMarcas {
    private val prefs = context.applicationContext.getSharedPreferences("enver_marcas_pedido", Context.MODE_PRIVATE)

    private fun clave(cuenta: String, tipo: String) = "$tipo|$cuenta"

    override fun cargar(cuenta: String, tipo: String): Set<String> =
        prefs.getStringSet(clave(cuenta, tipo), emptySet())?.toSet().orEmpty()

    override fun agregar(cuenta: String, tipo: String, idPedido: String) {
        synchronized(this) {
            val nuevo = cargar(cuenta, tipo) + idPedido
            prefs.edit().putStringSet(clave(cuenta, tipo), nuevo).apply()
        }
    }
}
