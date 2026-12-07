package com.uttt.enverdelivery.app.data.rescuer

/**
 * Almacenamiento del estado de repartidor AISLADO por cuenta.
 * - No se limpia en logout (el estado sobrevive para la misma cuenta).
 * - No existe API de "clear all" expuesta a la UI de sesión.
 * - La implementación de producción cifra con Keystore (KeystoreRescuerStore);
 *   las pruebas usan un doble en memoria.
 */
interface RescuerStateStore {
    fun load(accountKey: String): EstadoPerfilRepartidor?
    fun save(accountKey: String, state: EstadoPerfilRepartidor)
}

/** Doble en memoria para tests JVM (sin Android). */
class InMemoryRescuerStateStore : RescuerStateStore {
    private val map = linkedMapOf<String, EstadoPerfilRepartidor>()

    override fun load(accountKey: String): EstadoPerfilRepartidor? = map[accountKey]

    override fun save(accountKey: String, state: EstadoPerfilRepartidor) {
        map[accountKey] = state
    }

    fun keys(): Set<String> = map.keys.toSet()
}
