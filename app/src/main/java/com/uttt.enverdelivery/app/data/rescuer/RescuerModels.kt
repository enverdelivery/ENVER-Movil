package com.uttt.enverdelivery.app.data.rescuer

// Modelos del flujo de repartidor (FT-08). Puros (sin Compose/Android) para
// tests JVM. El estado local es PROVISIONAL por cuenta y no sustituye al
// backend cuando existan contratos aprobados.

/** Pasos del subflujo de activación (memoria de UI; no es estado persistido). */
enum class RescuerPaso {
    PRIMERA_VISITA,
    REGLAS,
    DATOS_BANCARIOS,
    BIENVENIDA,
    HOME
}

/** Tarjetas del paso 1. La pantalla dibuja estas entradas y el consentimiento se liga a ellas. */
enum class ReglaRepartidor(val titulo: String, val descripcion: String, val etiqueta: String) {
    ENTREGA(
        "Entrega responsable",
        "Entrega correctamente lo solicitado en el aula o punto pactado sin alteraciones.",
        "Prioridad 1"
    ),
    SEGUIMIENTO(
        "Mantén actualizado el pedido",
        "Cambia de estado conforme avances por el campus para dar certeza a tu compañero.",
        "En ruta"
    ),
    CANCELACION(
        "Cancela responsablemente",
        "Las cancelaciones quedan registradas y afectan tu reputación en la comunidad estudiantil.",
        "Auditable"
    )
}

/** Fuente única de los textos de reglas que se muestran y se aceptan. */
object RescuerReglas {
    /** Número local heredado (solo la vista de solo lectura, sin uso). No es `rulesVersion` ni se envía. */
    const val VERSION = 1
    const val TITULO = "Reglas de repartidor"
    const val INTRO = "Directrices indispensables para operar en el campus UTTT."
    const val TEXTO_ACEPTACION =
        "Acepto las reglas de entrega, calidad, cancelaciones, amonestaciones y suspensión del perfil de repartidor."

    /** Lo que se lee y se acepta en el paso 1, en el orden de la pantalla. */
    val textoConsentido: String =
        (listOf(TITULO, INTRO) +
            ReglaRepartidor.entries.map { "${it.etiqueta}\n${it.titulo}\n${it.descripcion}" } +
            TEXTO_ACEPTACION).joinToString("\n")
}

/**
 * Estado persistido por cuenta (Keystore). Campos opcionales en `null` =
 * aún sin dato; nunca se inventan valores.
 */
data class EstadoPerfilRepartidor(
    val activado: Boolean = false,
    val reglasAceptadasEnMillis: Long? = null,
    /** `rulesVersion` enviada en un alta que el servidor confirmó después. Registro local. */
    val versionReglasAceptada: String? = null,
    val enGuardia: Boolean = false,
    val titular: String? = null,
    val cuenta: String? = null
) {
    /** Sin una versión autorizada conocida no se puede afirmar que haya reglas nuevas. */
    fun requiereNuevasReglas(versionAutorizada: String?): Boolean =
        activado && versionAutorizada != null && versionReglasAceptada != versionAutorizada

    fun tieneDatosBancarios(): Boolean =
        !titular.isNullOrBlank() && !cuenta.isNullOrBlank()
}

/** Origen visible del feed de pedidos del repartidor. */
enum class FuentePedidos { DEMO, REAL }

/**
 * Pedido del repartidor. Campos tipados del diseño; en REAL se rellenan
 * desde PedidoRepartidorMapper (GET /orders del contrato vivo).
 * [esDemo] marca el origen para que la UI nunca mezcle listas sin separación.
 */
data class PedidoRepartidor(
    val id: String,
    val categoria: String,
    val articulos: String,
    val ganancia: String,
    val bonoTexto: String? = null,
    val bonoDetalle: String? = null,
    val tiempoRestante: String? = null,
    val contextoTiempo: String? = null,
    val nombreSolicitante: String? = null,
    val infoSolicitante: String? = null,
    val esUrgente: Boolean = false,
    val cercaEdificio: Boolean = false,
    val esDemo: Boolean = true
)

/** Estados oficiales de delivery (PDF v3 / FT-07) — no inventar más. */
object EstadosDeliveryOficiales {
    val ORDEN = listOf(
        "Publicado",
        "Aceptado",
        "En camino",
        "Llegué",
        "Esperando confirmación",
        "Completado"
    )
}

sealed class ResultadoFeed {
    data class Disponible(val pedidos: List<PedidoRepartidor>, val esDemo: Boolean) : ResultadoFeed()
    data object Cargando : ResultadoFeed()
    data object Vacio : ResultadoFeed()
    data class Error(val mensaje: String) : ResultadoFeed()
    /** API sin contrato aprobado: sin red, mensaje honesto. */
    data object SinContrato : ResultadoFeed()
}

/**
 * Política de desactivación del perfil (encargo R10–R11):
 * solo se permite desactivar si se CONOCE que no hay entregas activas
 * (`entregasActivas != null && == 0`). El contrato no expone un conteo
 * previo de activas (solo `active_delivery_conflict` al borrar cuenta);
 * mientras el valor siga null la desactivación queda BLOQUEADA.
 */
object RescuerDesactivacion {
    const val MOTIVO_BLOQUEADA =
        "No se puede desactivar aún: falta verificar entregas activas en el servidor."

    fun puedeDesactivar(entregasActivas: Int?): Boolean =
        entregasActivas != null && entregasActivas == 0

    fun motivo(entregasActivas: Int?): String? =
        if (puedeDesactivar(entregasActivas)) null else MOTIVO_BLOQUEADA
}
