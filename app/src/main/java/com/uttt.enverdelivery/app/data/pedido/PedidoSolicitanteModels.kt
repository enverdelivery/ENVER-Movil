package com.uttt.enverdelivery.app.data.pedido

import com.uttt.enverdelivery.app.data.rescuer.EstadosDeliveryOficiales

/**
 * Etapas del flujo del solicitante (dominio tipado, FT-10 §3.1).
 * Correspondencia documentada con `EstadosDeliveryOficiales.ORDEN` (PDF v3 / FT-08).
 */
enum class EtapaPedido {
    PUBLICADO,
    ACEPTADO,
    CONSIGUIENDO,
    PRODUCTO_CONSEGUIDO,
    EN_CAMINO,
    LLEGUE,
    ESPERANDO_CONFIRMACION,
    ENTREGA_PENDIENTE,
    COMPLETADO,
    CANCELADO
}

/** Rol que ejecuta una transición. */
enum class RolTransicion { SOLICITANTE, REPARTIDOR, SISTEMA }

/** Resultado de validar una transición. */
sealed class TransicionResultante {
    data object Permitida : TransicionResultante()
    data class Bloqueada(val motivo: String) : TransicionResultante()
}

/** Política de transiciones del pedido (máquina pura, JVM-testable). */
object TransicionesPedido {
    private val validas: Map<EtapaPedido, Set<EtapaPedido>> = mapOf(
        EtapaPedido.PUBLICADO to setOf(EtapaPedido.ACEPTADO, EtapaPedido.CANCELADO),
        EtapaPedido.ACEPTADO to setOf(EtapaPedido.CONSIGUIENDO, EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.CANCELADO),
        EtapaPedido.CONSIGUIENDO to setOf(EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.CANCELADO),
        EtapaPedido.PRODUCTO_CONSEGUIDO to setOf(EtapaPedido.EN_CAMINO, EtapaPedido.CANCELADO),
        // EN_CAMINO → LLEGUE (ruta detallada) o directo a ENTREGA_PENDIENTE (ruta corta
        // del flujo DEMO actual); ambas representan "paso 5" en la UI.
        EtapaPedido.EN_CAMINO to setOf(EtapaPedido.LLEGUE, EtapaPedido.ENTREGA_PENDIENTE, EtapaPedido.CANCELADO),
        EtapaPedido.LLEGUE to setOf(EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.CANCELADO),
        EtapaPedido.ESPERANDO_CONFIRMACION to setOf(EtapaPedido.COMPLETADO, EtapaPedido.CANCELADO),
        EtapaPedido.ENTREGA_PENDIENTE to setOf(EtapaPedido.COMPLETADO, EtapaPedido.CANCELADO),
        EtapaPedido.COMPLETADO to emptySet(),
        EtapaPedido.CANCELADO to emptySet()
    )

    /** Transiciones que solo el repartidor puede ejecutar (FT-11 §R1). */
    private val soloRepartidor: Set<Pair<EtapaPedido, EtapaPedido>> = setOf(
        EtapaPedido.PUBLICADO to EtapaPedido.ACEPTADO,
        EtapaPedido.ACEPTADO to EtapaPedido.CONSIGUIENDO,
        EtapaPedido.ACEPTADO to EtapaPedido.PRODUCTO_CONSEGUIDO,
        EtapaPedido.CONSIGUIENDO to EtapaPedido.PRODUCTO_CONSEGUIDO,
        EtapaPedido.PRODUCTO_CONSEGUIDO to EtapaPedido.EN_CAMINO,
        EtapaPedido.EN_CAMINO to EtapaPedido.LLEGUE,
        EtapaPedido.EN_CAMINO to EtapaPedido.ENTREGA_PENDIENTE,
        EtapaPedido.LLEGUE to EtapaPedido.ESPERANDO_CONFIRMACION
    )

    /**
     * Transiciones que solo el solicitante puede ejecutar: la confirmación de
     * recepción es SIEMPRE del solicitante; el repartidor no completa el pedido.
     */
    private val soloSolicitante: Set<Pair<EtapaPedido, EtapaPedido>> = setOf(
        EtapaPedido.ESPERANDO_CONFIRMACION to EtapaPedido.COMPLETADO,
        EtapaPedido.ENTREGA_PENDIENTE to EtapaPedido.COMPLETADO
    )

    fun valida(de: EtapaPedido, a: EtapaPedido, rol: RolTransicion): TransicionResultante {
        if (de == a) return TransicionResultante.Bloqueada("Transición redundante.")
        if (a !in (validas[de] ?: emptySet())) {
            return TransicionResultante.Bloqueada("Transición inválida: $de → $a")
        }
        if ((de to a) in soloRepartidor && rol != RolTransicion.REPARTIDOR) {
            return TransicionResultante.Bloqueada("Transición solo para repartidor: $de → $a")
        }
        if ((de to a) in soloSolicitante && rol != RolTransicion.SOLICITANTE) {
            return TransicionResultante.Bloqueada("Transición solo para solicitante: $de → $a")
        }
        return TransicionResultante.Permitida
    }
}

/** Mapeo de etapa → índice de progreso visual (0..5), alineado a los 5 pasos del frame. */
object ProgresoEtapas {
    fun indice(etapa: EtapaPedido): Int = when (etapa) {
    EtapaPedido.PUBLICADO -> 0
    EtapaPedido.ACEPTADO -> 1
    EtapaPedido.CONSIGUIENDO -> 1
    EtapaPedido.PRODUCTO_CONSEGUIDO -> 2
    EtapaPedido.EN_CAMINO -> 3
    EtapaPedido.LLEGUE -> 4
    EtapaPedido.ESPERANDO_CONFIRMACION -> 4
    EtapaPedido.ENTREGA_PENDIENTE -> 4
    EtapaPedido.COMPLETADO -> 5
    EtapaPedido.CANCELADO -> -1
    }

    fun esActiva(etapa: EtapaPedido): Boolean = etapa in setOf(
        EtapaPedido.PUBLICADO, EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO,
        EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.EN_CAMINO, EtapaPedido.ENTREGA_PENDIENTE
    )
}

/** Clasificador de pedidos activos (R6). */
object ClassificadorActivos {
    fun esActivo(etapa: EtapaPedido): Boolean = etapa in setOf(
        EtapaPedido.PUBLICADO, EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO,
        EtapaPedido.PRODUCTO_CONSEGUIDO, EtapaPedido.EN_CAMINO, EtapaPedido.LLEGUE,
        EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.ENTREGA_PENDIENTE
    )
}

/** Pedido del solicitante (modelo de dominio, sin UI). */
data class PedidoSolicitante(
    val id: String,
    val idUsuario: String,
    val categoria: String,
    val titulo: String,
    val detalles: String = "",
    val tarifa: String,
    val ubicacionEntrega: String = "",
    val ubicacionRecogida: String = "",
    val tiempoEntrega: String = "",
    val etapa: EtapaPedido = EtapaPedido.PUBLICADO,
    val nombreRepartidor: String? = null,
    val telefonoRepartidor: String? = null,
    val datosBancariosRepartidor: DatosBancarios? = null,
    val esDemo: Boolean = true,
    // --- FT-11: campos aditivos para sync entre roles (defaults = sin dato) ---
    val idRepartidor: String? = null,
    val nombreSolicitante: String? = null,
    val motivoCancelacion: String? = null,
    val canceladoPor: RolCancelacion? = null,
    val estrellas: Int? = null,
    // --- FT-12 Fase 2: campos de presentación del feed/mine (defaults = sin dato) ---
    val esGananciaTotal: Boolean = false,
    val imageUrl: String? = null,
    val rating: String? = null,
    val faculty: String? = null,
    // --- FT-12 Fase 5: ubicación real del paso 2 (guía §18–§19) ---
    val direccionCampus: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    /** updatedAt del servidor (UTC ISO-8601); sin dato = null. */
    val actualizadoEn: String? = null
)

/** Quién ejecutó la cancelación registrada (FT-11 R7/R10). */
enum class RolCancelacion { SOLICITANTE, REPARTIDOR }

data class DatosBancarios(
    val titular: String? = null,
    val clabe: String? = null,
    val tarjeta: String? = null,
    val cuenta: String? = null
)

/** Resultados de operaciones. */
sealed class ResultadoPedidoSolicitante {
    data class Publicado(val pedido: PedidoSolicitante) : ResultadoPedidoSolicitante()
    data class Error(val mensaje: String) : ResultadoPedidoSolicitante()
    data object SinContrato : ResultadoPedidoSolicitante()
}

sealed class ResultadoRecompensa {
    data class Ok(val nuevoTotal: String) : ResultadoRecompensa()
    data class Error(val mensaje: String) : ResultadoRecompensa()
    data object SinContrato : ResultadoRecompensa()
}

sealed class ResultadoCalificacion {
    data object Ok : ResultadoCalificacion()
    /** El servidor confirma que este pedido ya fue valorado (409 rating_already_exists). */
    data object YaRegistrada : ResultadoCalificacion()
    data class Error(val mensaje: String) : ResultadoCalificacion()
    data object SinContrato : ResultadoCalificacion()
}

sealed class ResultadoReporte {
    data object Ok : ResultadoReporte()
    data class Error(val mensaje: String) : ResultadoReporte()
    data object SinContrato : ResultadoReporte()
}

sealed class ResultadoCancelacion {
    data object Ok : ResultadoCancelacion()
    data class Error(val mensaje: String) : ResultadoCancelacion()
    data object SinContrato : ResultadoCancelacion()
}

sealed class ResultadoRecepcion {
    data object Ok : ResultadoRecepcion()
    data class Error(val mensaje: String) : ResultadoRecepcion()
    data object SinContrato : ResultadoRecepcion()
}

/** Lógica pura de recompensa (R5). */
object LogicaRecompensa {
    fun calcular(actual: String, incremento: String): ResultadoRecompensa {
        val actualNum = actual.toDoubleOrNull() ?: return ResultadoRecompensa.Error("Importe actual inválido.")
        val incNum = incremento.toDoubleOrNull() ?: return ResultadoRecompensa.Error("Incremento inválido.")
        if (incNum <= 0.0) return ResultadoRecompensa.Error("El incremento debe ser mayor a 0.")
        val nuevo = actualNum + incNum
        if (nuevo > 99999.99) return ResultadoRecompensa.Error("El total no puede superar 99999.99.")
        return ResultadoRecompensa.Ok(String.format(java.util.Locale.US, "%.2f", nuevo))
    }
}

/** Lógica pura de calificación (R13). */
object LogicaCalificacion {
    const val MAX_COMENTARIO = 280

    fun validar(estrellas: Int, etiquetas: Set<String>, comentario: String): List<String> {
        val errores = mutableListOf<String>()
        if (estrellas < 0 || estrellas > 5) errores += "La puntuación debe estar entre 0 y 5."
        if (estrellas == 0 && etiquetas.isEmpty()) errores += "Elige al menos una puntuación o una etiqueta."
        if (comentario.length > MAX_COMENTARIO) errores += "El comentario no puede superar $MAX_COMENTARIO caracteres."
        com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(comentario)?.let { errores += it }
        return errores
    }
}

/** Lógica pura de reporte (R15). */
object LogicaReporte {
    const val MAX_DETALLE = 280

    fun validar(categoria: String?, detalle: String): List<String> {
        val errores = mutableListOf<String>()
        if (categoria.isNullOrBlank()) errores += "Selecciona una categoría."
        if (detalle.isBlank()) errores += "La descripción es obligatoria."
        if (detalle.length > MAX_DETALLE) errores += "La descripción no puede superar $MAX_DETALLE caracteres."
        com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(detalle)?.let { errores += it }
        return errores
    }
}

/** Lógica pura de cancelación (R16). */
object LogicaCancelacion {
    fun puedeCancelar(etapa: EtapaPedido): Boolean = etapa in setOf(
        EtapaPedido.PUBLICADO, EtapaPedido.ACEPTADO
    )

    fun requiereConfirmacion(etapa: EtapaPedido): Boolean = etapa == EtapaPedido.ACEPTADO

    fun motivoNoDisponible(etapa: EtapaPedido): String? = if (puedeCancelar(etapa)) null
    else "No se puede cancelar en este estado del pedido."
}

/** Motivo de cancelación del repartidor (textos literales frame 226). */
data class MotivoCancelacionRepartidor(
    val titulo: String,
    val descripcion: String,
    val registro: String
)

/** Lista de motivos del frame 226 (fuente de diseño FT-11). */
object MotivosCancelacionRepartidor {
    const val MAX_COMENTARIO = 140
    const val MOTIVO_OTRO = "Otro motivo"
    const val REGISTRO_PRODUCTO_NO_DISPONIBLE = "Producto no disponible en tienda"

    val OPCIONES = listOf(
        MotivoCancelacionRepartidor(
            "Producto no disponible",
            "La papelería está cerrada o se agotó el material solicitado.",
            REGISTRO_PRODUCTO_NO_DISPONIBLE
        ),
        MotivoCancelacionRepartidor(
            "No puedo completar el pedido",
            "Tiempo insuficiente antes del inicio de mi siguiente clase.",
            "Tiempo insuficiente antes de clase"
        ),
        MotivoCancelacionRepartidor(
            "Problema con la ubicación",
            "No localizo el aula o edificio indicado por el solicitante.",
            "Problema con la ubicación"
        ),
        MotivoCancelacionRepartidor(
            "Emergencia personal",
            "Imprevisto de salud o urgencia académica inmediata.",
            "Emergencia personal"
        ),
        MotivoCancelacionRepartidor(MOTIVO_OTRO, "Especificar detalles breves a continuación.", MOTIVO_OTRO)
    )

    /** Validación del formulario: registro no vacío; «Otro motivo» exige comentario. */
    fun validar(registro: String, comentario: String): List<String> {
        val errores = mutableListOf<String>()
        if (registro.isBlank()) errores += "Selecciona el motivo principal."
        if (registro == MOTIVO_OTRO && comentario.isBlank()) {
            errores += "Describe brevemente el motivo para «Otro motivo»."
        }
        if (comentario.length > MAX_COMENTARIO) {
            errores += "El comentario no puede superar $MAX_COMENTARIO caracteres."
        }
        com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(comentario)?.let { errores += it }
        return errores
    }

    /** Cancelación justificada (frame 225: sin penalización). */
    fun esJustificada(registro: String?): Boolean = registro == REGISTRO_PRODUCTO_NO_DISPONIBLE
}

/**
 * Cancelación por repartidor (FT-11 R7): requiere pedido asignado a ÉL y
 * etapa en curso aceptada por el repartidor (frames 226/228).
 */
object LogicaCancelacionRepartidor {
    fun puedeCancelar(etapa: EtapaPedido, tieneAsignacion: Boolean): Boolean =
        tieneAsignacion && etapa in setOf(
            EtapaPedido.ACEPTADO, EtapaPedido.CONSIGUIENDO, EtapaPedido.PRODUCTO_CONSEGUIDO
        )

    fun motivoNoDisponible(etapa: EtapaPedido, tieneAsignacion: Boolean): String? =
        if (puedeCancelar(etapa, tieneAsignacion)) null
        else if (!tieneAsignacion) "Este pedido no está asignado a tu cuenta."
        else "Solo puedes cancelar mientras el pedido está en curso antes de la entrega."
}

/** Lógica pura de recepción (R12): habilita "Ya recibí mi pedido" en paso 5 (FT-11: también ESPERANDO). */
object LogicaRecepcion {
    fun puedeConfirmar(etapa: EtapaPedido): Boolean =
        etapa == EtapaPedido.ENTREGA_PENDIENTE || etapa == EtapaPedido.ESPERANDO_CONFIRMACION

    fun motivoNoDisponible(etapa: EtapaPedido): String? = if (puedeConfirmar(etapa)) null
    else "La recepción se habilitará cuando el pedido esté en tus manos."
}

/** Lógica pura de datos de transferencia (frame 57). */
object LogicaPago {
    /** Habilita los datos de transferencia solo si hay CLABE disponible en el modelo. */
    fun puedeUsarTransferencia(datos: DatosBancarios?): Boolean = !datos?.clabe.isNullOrBlank()
}

/** Méritos de calificación (textos del frame 55 RateExperienceScreen). */
object EtiquetasCalificacion {
    val OPCIONES = listOf(
        "Entrega súper rápida (<10 min)",
        "Producto correcto y cuidado",
        "Muy amable y discreto en clase",
        "Buena comunicación por chat",
        "Salvó mi examen 🔥"
    )
}

/** Pasos del subflujo del solicitante (memoria de UI). */
enum class PedidoPaso {
    PUBLICANDO,
    EXITO_PUBLICACION,
    ESPERA,
    SEGUIMIENTO,
    PAGO,
    REPORTE,
    CANCELACION,
    LLEGADA,
    RECEPCION,
    CALIFICACION,
    EXITO_CALIFICACION,
    LISTA
}

/** Categorías de reporte (textos del frame 56 ReportOrderIssueScreen). */
object CategoriasReporte {
    val OPCIONES = listOf(
        "Llegó demasiado tarde (perdí mi clase/examen)",
        "Producto incorrecto o en mal estado",
        "Producto incompleto",
        "No recibí mi pedido / Repartidor no apareció",
        "Problema o conducta inapropiada del repartidor",
        "Otro motivo"
    )

    /** Motivo de alta prioridad marcado en el frame. */
    const val MOTIVO_ALTA_PRIORIDAD = "No recibí mi pedido / Repartidor no apareció"

    /**
     * Literales exactos de ReportCategory (contrato móvil).
     * La UI muestra textos largos del frame; el backend exige el literal
     * exacto del enum. Mapa completo y verificable; sin inventar categorías.
     */
    private val A_CONTRATO = mapOf(
        "Llegó demasiado tarde (perdí mi clase/examen)" to "Llegó demasiado tarde",
        "Producto incorrecto o en mal estado" to "Producto incorrecto o en mal estado",
        "Producto incompleto" to "Producto incompleto",
        "No recibí mi pedido / Repartidor no apareció" to "No recibí mi pedido",
        "Problema o conducta inapropiada del repartidor" to "Problema o conducta inapropiada",
        "Otro motivo" to "Otro motivo"
    )

    /** Literales exactos admitidos por el contrato ReportCategory. */
    val LITERALES_CONTRATO: List<String> = A_CONTRATO.values.toList()

    /**
     * Traduce la opción de UI al literal del contrato. Si ya es un literal
     * exacto se devuelve tal cual; si no se conoce, null (el caller decide
     * mensaje honesto — no se envía un valor inventado).
     */
    fun aLiteralContrato(opcionUi: String): String? {
        A_CONTRATO[opcionUi]?.let { return it }
        return if (opcionUi in LITERALES_CONTRATO) opcionUi else null
    }
}

/** Correlación con EstadosDeliveryOficiales (para documentación y tests). */
fun EtapaPedido.correspondenciaOficial(): String = when (this) {
    EtapaPedido.PUBLICADO -> "Publicado"
    EtapaPedido.ACEPTADO -> "Aceptado"
    EtapaPedido.CONSIGUIENDO -> "(consiguiendo producto, sin equivalente 1:1 en la lista oficial)"
    EtapaPedido.PRODUCTO_CONSEGUIDO -> "(recogida del producto, sin equivalente 1:1 en la lista oficial)"
    EtapaPedido.EN_CAMINO -> "En camino"
    EtapaPedido.LLEGUE -> "Llegué"
    EtapaPedido.ESPERANDO_CONFIRMACION -> "Esperando confirmación"
    EtapaPedido.ENTREGA_PENDIENTE -> "Llegué / Esperando confirmación (legacy)"
    EtapaPedido.COMPLETADO -> "Completado"
    EtapaPedido.CANCELADO -> "CANCELADO (terminal, no figura en la lista oficial)"
}