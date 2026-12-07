package com.uttt.enverdelivery.app.ui.screens.perfil

/**
 * Lógica pura del botón «Eliminar cuenta» (FT-09 T-D1 + contrato §ACCOUNT DELETION).
 *
 * Contrato aprobado: DELETE /api/v1/users/me → 204 confirma el borrado.
 * - Solo 204 confirma; 401/503/timeout NO confirman.
 * - 403 `reauthentication_required` → pedir login reciente (≤300 s).
 * - 409 `active_delivery_conflict` → terminar la entrega activa primero.
 * - Tras 204: limpiar token/sesión local (sin llamar logout como paso
 *   obligatorio) y regresar a Login.
 *
 * La máquina de estados garantiza, por construcción, que:
 * - cancelar no tiene efectos;
 * - confirmar solo avanza a la fase de borrado (sin éxito simulado);
 * - el resultado real lo decide el repositorio con la respuesta del servidor.
 */

enum class EstadoEliminarCuenta {
    /** Sin diálogo. */
    OCULTO,

    /** Diálogo de confirmación abierto. */
    CONFIRMACION,

    /**
     * Tras confirmar: mensaje de resultado (borrado confirmado, conflicto
     * o petición de reautenticación). Sin éxito inventado.
     */
    MENSAJE_NO_DISPONIBLE
}

/** Contrato de eliminación. Implementación real con UsersApi cuando hay sesión. */
interface CuentaEliminacionRepository {
    /** Estado del servicio. Ninguna implementación simula éxito. */
    fun estadoServicio(): EstadoServicioEliminacion

    /**
     * Ejecuta DELETE /users/me. Devuelve un resultado honesto.
     * No implementa logout ni limpieza local: eso lo hace el caller
     * solo cuando el servidor confirma con 204.
     */
    suspend fun eliminar(): ResultadoEliminacionCuenta
}

sealed class EstadoServicioEliminacion {
    /** Sin token de sesión: no se puede invocar el endpoint. */
    data object SinContrato : EstadoServicioEliminacion()

    /** Contrato aprobado y token disponible: el endpoint se puede invocar. */
    data object Disponible : EstadoServicioEliminacion()
}

/** Resultado del intento de borrado (solo el servidor lo confirma). */
sealed class ResultadoEliminacionCuenta {
    /** 204: el servidor confirmó el borrado. */
    data object Confirmado : ResultadoEliminacionCuenta()

    /** 403 reauthentication_required: pedir login reciente. */
    data object ReautenticacionRequerida : ResultadoEliminacionCuenta()

    /** 409 active_delivery_conflict: terminar la entrega primero. */
    data object EntregaActiva : ResultadoEliminacionCuenta()

    /** 401: sesión no admitida; sin confirmación de borrado. */
    data object SesionInvalida : ResultadoEliminacionCuenta()

    /** 503 / red / otro: no se confirma; reintento acotado del usuario. */
    data class NoConfirmado(val mensaje: String) : ResultadoEliminacionCuenta()
}

/** Implementación SIN endpoint: solo cuando no hay token de sesión. */
class CuentaEliminacionSinContrato : CuentaEliminacionRepository {
    override fun estadoServicio(): EstadoServicioEliminacion =
        EstadoServicioEliminacion.SinContrato

    override suspend fun eliminar(): ResultadoEliminacionCuenta =
        ResultadoEliminacionCuenta.NoConfirmado(
            EliminarCuentaMaquina.MENSAJE_NO_DISPONIBLE_CONTRATO
        )
}

/**
 * Máquina de estados de la UI de eliminación. Pura (JVM-testable).
 * Transiciones:
 *   OCULTO --abrir--> CONFIRMACION
 *   CONFIRMACION --cancelar--> OCULTO            (sin efectos)
 *   CONFIRMACION --confirmar--> MENSAJE_NO_DISPONIBLE (el caller ejecuta
 *     el borrado real y luego registra el resultado con [resultado])
 *   MENSAJE_NO_DISPONIBLE --cerrar--> OCULTO     (sin efectos)
 */
class EliminarCuentaMaquina(
    private val repositorio: CuentaEliminacionRepository = CuentaEliminacionSinContrato()
) {
    var estado: EstadoEliminarCuenta = EstadoEliminarCuenta.OCULTO
        private set

    /** Efectos observables para pruebas. Solo marcan fases, nunca "borrado OK" falso. */
    val efectos: MutableList<String> = mutableListOf()

    /** Mensaje a mostrar tras [confirmar] + [resultado]. */
    var mensajeResultado: String? = null
        private set

    fun abrir() {
        if (estado == EstadoEliminarCuenta.OCULTO) {
            estado = EstadoEliminarCuenta.CONFIRMACION
        }
    }

    fun cancelar() {
        // Cancelar cierra el diálogo sin modificar nada.
        if (estado == EstadoEliminarCuenta.CONFIRMACION) {
            estado = EstadoEliminarCuenta.OCULTO
        }
    }

    /**
     * Tras confirmar: prepara la fase de borrado. NO simula éxito.
     * El caller debe invocar el repositorio y luego [resultado].
     */
    fun confirmar(): String {
        if (estado != EstadoEliminarCuenta.CONFIRMACION) return ""
        val estadoServicio = repositorio.estadoServicio()
        estado = EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE
        efectos.add("confirmacion_aceptada")
        return when (estadoServicio) {
            EstadoServicioEliminacion.SinContrato -> {
                mensajeResultado = MENSAJE_NO_DISPONIBLE_CONTRATO
                MENSAJE_NO_DISPONIBLE_CONTRATO
            }
            EstadoServicioEliminacion.Disponible -> {
                mensajeResultado = MENSAJE_EN_CURSO
                MENSAJE_EN_CURSO
            }
        }
    }

    /** Registra el resultado real del intento de borrado. */
    fun resultado(r: ResultadoEliminacionCuenta) {
        mensajeResultado = when (r) {
            ResultadoEliminacionCuenta.Confirmado -> {
                efectos.add("borrado_confirmado")
                MENSAJE_BORRADO_CONFIRMADO
            }
            ResultadoEliminacionCuenta.ReautenticacionRequerida ->
                MENSAJE_REAUTENTICACION
            ResultadoEliminacionCuenta.EntregaActiva ->
                MENSAJE_ENTREGA_ACTIVA
            ResultadoEliminacionCuenta.SesionInvalida ->
                MENSAJE_SESION_INVALIDA
            is ResultadoEliminacionCuenta.NoConfirmado ->
                r.mensaje.ifBlank { MENSAJE_NO_CONFIRMADO }
        }
        estado = EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE
    }

    fun cerrarMensaje() {
        if (estado == EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE) {
            estado = EstadoEliminarCuenta.OCULTO
            mensajeResultado = null
        }
    }

    companion object {
        const val MENSAJE_NO_DISPONIBLE_CONTRATO =
            "No hay sesión activa para eliminar la cuenta. " +
                "Inicia sesión e inténtalo de nuevo."
        const val MENSAJE_EN_CURSO =
            "Enviando solicitud de eliminación al servidor…"
        const val MENSAJE_BORRADO_CONFIRMADO =
            "Tu cuenta fue eliminada. Cerramos la sesión en este dispositivo."
        const val MENSAJE_REAUTENTICACION =
            "Para eliminar la cuenta necesitas iniciar sesión de nuevo " +
                "y volver a intentarlo enseguida."
        const val MENSAJE_ENTREGA_ACTIVA =
            "Tienes un pedido o entrega activa. " +
                "Termínalo antes de eliminar la cuenta."
        const val MENSAJE_SESION_INVALIDA =
            "Tu sesión ya no es válida. Inicia sesión de nuevo e inténtalo."
        const val MENSAJE_NO_CONFIRMADO =
            "No pudimos confirmar la eliminación. " +
                "Tu cuenta sigue activa; vuelve a intentarlo en unos momentos."
        const val TEXTO_BOTON = "Eliminar cuenta"
        const val TITULO_CONFIRMACION = "Eliminar cuenta"
        const val MENSAJE_CONFIRMACION =
            "Se eliminará tu cuenta de ENVER y los datos asociados según las reglas del servidor. " +
                "Mientras la cuenta permanezca eliminada no podrás iniciar sesión con este correo, " +
                "y si vuelves a registrarte con él cuando el sistema lo permita, empezarás desde cero. " +
                "Esta acción es permanente y no se puede deshacer. ¿Quieres continuar?"
        const val CONFIRMAR = "Eliminar"
        const val CANCELAR = "Cancelar"
    }
}
