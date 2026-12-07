package com.uttt.enverdelivery.app.data.remote

/**
 * Mensajes de la subida de foto. Distingue lo que el SERVIDOR no aceptó (formato, tamaño,
 * reserva o adjunto no utilizable; es donde aparece cualquier moderación del Backend) de los
 * fallos transitorios de red/servidor, que sí se pueden reintentar con la misma foto.
 * El contrato C2 no documenta un código específico de moderación: no se inventa ninguno.
 */
object MensajesFoto {
    const val RECHAZADA = "El servidor no aceptó la fotografía: no cumple las reglas de ENVER o el formato. Elige otra foto o publica sin foto."
    const val DEMASIADO_GRANDE = "La fotografía excede el tamaño permitido. Elige otra o publica sin foto."
    const val REINTENTAR = "No pudimos subir la foto. Puedes reintentarlo o publicar sin foto; tus datos se conservan."
    const val VENCIDA = "La subida tardó demasiado. Puedes reintentarlo o publicar sin foto."
    const val INESPERADA = "No pudimos subir la foto. Puedes reintentarlo o publicar sin foto."
    const val NO_DISPONIBLE = "La subida de fotos no está disponible ahora. Puedes reintentarlo o publicar sin foto."

    // Preparación LOCAL (antes de cualquier petición): no es culpa de la red ni del servidor.
    const val PREP_NO_ES_IMAGEN = "No pudimos leer esa imagen: está dañada o su formato no es compatible (usa JPEG o PNG). Elige otra foto o publica sin foto."
    const val PREP_ILEGIBLE = "No pudimos acceder a la foto. Vuelve a tomarla o elegirla, o publica sin foto; tus datos se conservan."
    const val PREP_MEMORIA = "La foto es demasiado pesada para este teléfono. Elige otra más pequeña o publica sin foto."
    const val PREP_GENERICA = "No pudimos preparar la foto. Reintenta, elige otra o publica sin foto; tus datos se conservan."

    fun dePreparacion(e: com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa?): String = when (e) {
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.NO_ES_IMAGEN -> PREP_NO_ES_IMAGEN
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.SIN_ARCHIVO,
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.ILEGIBLE,
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.ARCHIVO_VACIO -> PREP_ILEGIBLE
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.MEMORIA,
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.Etapa.DEMASIADO_GRANDE -> PREP_MEMORIA
        else -> PREP_GENERICA
    }

    /** `true` si conviene pedir otra foto (no reintentar la misma). */
    fun requiereOtraFoto(r: MediaApi.Resultado?): Boolean =
        r is MediaApi.Resultado.Fallo && (r.problema.conflicto == ConflictoHttp.MEDIA ||
            r.problema.tipo == TipoProblema.VALIDACION)

    fun de(r: MediaApi.Resultado?): String = when (r) {
        null -> NO_DISPONIBLE
        is MediaApi.Resultado.Fallo -> {
            val p = r.problema
            when {
                p.httpStatus == 413 -> DEMASIADO_GRANDE
                p.conflicto == ConflictoHttp.MEDIA || p.tipo == TipoProblema.VALIDACION -> RECHAZADA
                p.tipo == TipoProblema.SESION_INVALIDA -> "Vuelve a iniciar sesión para continuar."
                else -> REINTENTAR
            }
        }
        MediaApi.Resultado.ReservaVencida -> VENCIDA
        MediaApi.Resultado.RespuestaInvalida -> INESPERADA
        else -> REINTENTAR
    }
}
