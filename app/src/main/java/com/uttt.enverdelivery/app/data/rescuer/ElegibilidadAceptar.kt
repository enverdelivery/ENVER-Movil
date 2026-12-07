package com.uttt.enverdelivery.app.data.rescuer

import java.util.concurrent.atomic.AtomicReference

/**
 * El estado mostrado decide si se puede iniciar la intención, nunca si se puede escribir.
 */
object ElegibilidadAceptar {

    sealed class Decision {
        data object Aceptar : Decision()
        data object Deshabilitado : Decision()
        data object Reconsultar : Decision()
    }

    fun decidir(rescuerEnabled: Boolean?, esDemo: Boolean): Decision = when {
        esDemo -> Decision.Aceptar
        rescuerEnabled == false -> Decision.Deshabilitado
        else -> Decision.Reconsultar
    }

    /** Botón habilitado: no cuando el servidor confirma false (salvo DEMO). */
    fun botonHabilitado(rescuerEnabled: Boolean?, esDemo: Boolean): Boolean =
        esDemo || rescuerEnabled != false

    /**
     * Mensaje estático de elegibilidad (fuente única). null = sin mensaje
     * de elegibilidad (true o DEMO). El host no debe asignar este mismo
     * texto a mensajeError (evita el doble render).
     */
    fun mensajeElegibilidad(rescuerEnabled: Boolean?, esDemo: Boolean): String? = when {
        esDemo -> null
        rescuerEnabled == false ->
            "Tu cuenta aún no está habilitada para aceptar pedidos. " +
                "Completa tu inscripción en Inicio."
        rescuerEnabled == null ->
            "No se pudo confirmar tu elegibilidad. " +
                "Toca «Tomar este rescate» para revisarla de nuevo."
        else -> null
    }

    /**
     * mensajeError solo se muestra si es distinto del estático de elegibilidad
     * (los errores HTTP de accept no deben duplicar el gate).
     */
    fun mensajeOperacionVisible(mensajeError: String?, rescuerEnabled: Boolean?, esDemo: Boolean): String? {
        val estatico = mensajeElegibilidad(rescuerEnabled, esDemo) ?: return mensajeError
        return mensajeError?.takeIf { it != estatico }
    }

    /** Un ticket por pantalla, adquirido en Main antes de crear la coroutine. */
    internal class Guard {
        class Ticket
        private val actual = AtomicReference<Ticket?>()

        fun adquirir(): Ticket? = Ticket().takeIf { actual.compareAndSet(null, it) }
        fun vigente(ticket: Ticket): Boolean = actual.get() === ticket
        fun liberar(ticket: Ticket) { actual.compareAndSet(ticket, null) }
        fun invalidar() { actual.set(null) }
    }
}
