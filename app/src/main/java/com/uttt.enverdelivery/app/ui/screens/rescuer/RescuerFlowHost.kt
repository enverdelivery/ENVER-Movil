package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.activity.compose.BackHandler
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento
import java.util.UUID

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista.Resultado
import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.ReglasAlta
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil
import com.uttt.enverdelivery.app.ui.components.AlReanudar
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import com.uttt.enverdelivery.app.data.rescuer.RescuerPaso
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun puedeEnviarAlta(statusPrevio: Resultado, consentimientoVigente: Boolean): Boolean =
    statusPrevio == Resultado.NoHabilitado && consentimientoVigente

internal fun pasoTrasAceptarReglas(marcado: Boolean): RescuerPaso =
    if (marcado) RescuerPaso.DATOS_BANCARIOS else RescuerPaso.REGLAS

internal fun prepararFinalizacionAlta(marcado: Boolean, autorizarEnvio: (() -> Boolean)?): Resultado? = when {
    !marcado -> Resultado.ConsentimientoRequerido
    autorizarEnvio == null -> Resultado.InscripcionNoDisponible
    !autorizarEnvio() -> Resultado.ReglasPorRenovar
    else -> null
}

internal fun destinoAltaConfirmada(completando: Boolean, homeConocido: Boolean): RescuerPaso =
    if (completando && !homeConocido) RescuerPaso.BIENVENIDA else RescuerPaso.HOME

internal fun requierePerfilAlta(r: Resultado?): Boolean = r == Resultado.TelefonoInvalido ||
    (r as? Resultado.Rechazado)?.problema?.conflicto == ConflictoHttp.TELEFONO

private fun requiereReglas(r: Resultado?): Boolean = r == Resultado.ReglasPorRenovar ||
    (r as? Resultado.Rechazado)?.problema?.conflicto == ConflictoHttp.REGLAS

/** Estado local tras un `GET` que confirma la elegibilidad. Sin envío propio no se registra aceptación. */
internal fun estadoTrasAltaConfirmada(
    previo: EstadoPerfilRepartidor,
    completando: Boolean,
    bancos: Pair<String, String>?,
    aceptacion: AltaRescatista.AceptacionEnviada?
): EstadoPerfilRepartidor = previo.copy(
    activado = true,
    enGuardia = if (completando) true else previo.enGuardia,
    titular = bancos?.first ?: previo.titular,
    cuenta = bancos?.second ?: previo.cuenta,
    versionReglasAceptada = aceptacion?.version ?: previo.versionReglasAceptada,
    reglasAceptadasEnMillis = aceptacion?.enMillis ?: previo.reglasAceptadasEnMillis
)

/** Tras un fallo recuperable la casilla sigue marcada; cada envío exige otra pulsación. */
internal fun conservaConsentimiento(r: Resultado): Boolean =
    r != Resultado.Habilitado && !requiereReglas(r) &&
        r != Resultado.SesionNoVigente && r != Resultado.SesionRechazada

internal fun mensajeAlta(r: Resultado?): String? = when (r) {
    is Resultado.NoHabilitadoTrasFallo -> r.problema.mensaje
    is Resultado.Desconocido -> r.problema?.mensaje ?: "No pudimos confirmar tu elegibilidad."
    is Resultado.Rechazado -> if (requierePerfilAlta(r)) mensajeAlta(Resultado.TelefonoInvalido)
        else r.problema.mensaje
    Resultado.TelefonoInvalido -> "Tu cuenta necesita un teléfono válido para completar el alta."
    Resultado.PerfilNoVerificado -> "No pudimos verificar el teléfono de tu perfil."
    Resultado.ReglasPorRenovar -> "Revisa y acepta las reglas vigentes antes de inscribirte."
    Resultado.ConsentimientoRequerido -> "Lee y acepta las reglas para continuar."
    Resultado.InscripcionNoDisponible -> "La inscripción aún no está disponible. Tu perfil no se activó."
    Resultado.VerificacionRequerida -> "No pudimos confirmar tu elegibilidad."
    Resultado.NoHabilitado -> "Tu cuenta todavía no está habilitada para aceptar pedidos."
    Resultado.SesionNoVigente, Resultado.SesionRechazada -> "Vuelve a iniciar sesión para continuar."
    else -> null
}

private fun mensajeEspera(causa: TipoProblema?, segundos: String): String {
    val motivo = when (causa) {
        TipoProblema.INDISPONIBLE -> "El servicio no está disponible en este momento. "
        TipoProblema.SERVIDOR -> "No pudimos completar la acción en este momento. "
        TipoProblema.RED -> "No pudimos confirmar la respuesta. Revisa tu conexión. "
        else -> ""
    }
    return "${motivo}Espera $segundos s antes de continuar."
}

/** Subflujo dentro de Inicio: no añade rutas ni duplica header o barra inferior. */
@Composable
internal fun RescuerFlowHost(
    onNecesitoAlgo: () -> Unit,
    onAbrirPerfil: () -> Unit,
    onSesionRechazada: () -> Unit,
    altaDeSesion: AltaRescatista? = null,
    avisoPedido: AvisoPedidoEvento? = null,
    esAvisoVigente: (UUID) -> Boolean = { false },
    onAvisoConfirmado: (UUID) -> Unit = {},
    modifier: Modifier = Modifier,
    reglas: ReglasAlta? = null,
    telefonoPerfil: TelefonoPerfil? = null
) {
    val context = LocalContext.current
    val sesiones = remember(context) { AuthGraph.sesion(context) }
    val alta = altaDeSesion
    val store = remember { AuthGraph.rescuerStore(context) }
    val feedRepo = remember { AuthGraph.rescuerFeed(context) }
    val identidad = remember(alta) { sesiones.identidad() }
    val accountKey = remember(alta) { RescuerAccountKey.from(alta?.contexto?.credencial, identidad) }
    val scope = rememberCoroutineScope()
    var estado by remember(alta) { mutableStateOf(EstadoPerfilRepartidor()) }
    var paso by remember(alta) { mutableStateOf<RescuerPaso?>(null) }
    var elegibilidad by remember(alta) { mutableStateOf<Boolean?>(null) }
    var resultado by remember(alta) { mutableStateOf<Resultado?>(null) }
    var espera by remember(alta) { mutableStateOf<String?>(null) }
    var ocupado by remember(alta) { mutableStateOf(false) }
    var reglasMarcadas by remember(alta, reglas?.texto, reglas?.version) { mutableStateOf(false) }
    var completando by remember(alta) { mutableStateOf(false) }
    var bancosAlta by remember(alta) { mutableStateOf<Pair<String, String>?>(null) }
    // Borrador del paso 2: solo en memoria, mientras dura este flujo.
    var titularBorrador by remember(alta) { mutableStateOf("") }
    var clabeBorrador by remember(alta) { mutableStateOf("") }
    var editandoTelefono by remember(alta) { mutableStateOf(false) }

    fun descartarConsentimiento() {
        alta?.mostrarReglas(null, null)
        reglasMarcadas = false
    }

    fun descartarBorrador() {
        titularBorrador = ""
        clabeBorrador = ""
        bancosAlta = null
    }

    fun ejecutar(enviar: Boolean = false, bancos: Pair<String, String>? = null) {
        if (ocupado) return
        if (alta == null || !sesiones.esVigente(alta.contexto)) {
            elegibilidad = null
            resultado = Resultado.SesionNoVigente
            if (paso == null) paso = RescuerPaso.PRIMERA_VISITA
            // Expiración local: usa la misma recuperación de sesión que un 401.
            if (!sesiones.haySesion()) onSesionRechazada()
            return
        }
        ocupado = true // Antes de launch: también cubre dos callbacks en el mismo frame.
        resultado = null
        scope.launch {
            try {
                var r = withContext(Dispatchers.IO) { alta.verificar() }
                val intentoAlta = puedeEnviarAlta(r, enviar)
                if (intentoAlta) {
                    completando = true
                    bancosAlta = bancos
                    r = withContext(Dispatchers.IO) { alta.inscribir() }
                }
                suspend fun esperarSiCorresponde(respuesta: Resultado) {
                    val plazo = alta.segundosRestantes()?.takeIf { it.signum() > 0 } ?: return
                    val causa = (respuesta as? Resultado.Espera)?.causa
                        ?: (respuesta as? Resultado.Rechazado)?.problema?.tipo
                        ?: (respuesta as? Resultado.Desconocido)?.problema?.tipo
                    if (paso == null) paso = if (estado.activado) RescuerPaso.HOME else RescuerPaso.PRIMERA_VISITA
                    espera = mensajeEspera(causa, plazo.toString())
                    while (alta.segundosRestantes()?.signum() == 1) delay(250)
                    espera = null
                }
                val pendiente = (r as? Resultado.Espera)?.conciliacionPendiente == true
                if (pendiente || r is Resultado.Desconocido || r is Resultado.Espera && !intentoAlta) {
                    elegibilidad = null
                }
                esperarSiCorresponde(r)
                if (pendiente) {
                    r = withContext(Dispatchers.IO) { alta.conciliarPendiente() }
                    // El GET diferido puede traer su propio plazo; jamás rearma otro GET.
                    esperarSiCorresponde(r)
                }
                if (r == Resultado.SesionRechazada) {
                    // Alta ya invalidó únicamente el contexto original. No volver a limpiar sesión.
                    elegibilidad = null
                    resultado = r
                    if (paso == null) paso = RescuerPaso.PRIMERA_VISITA
                    onSesionRechazada()
                    return@launch
                }
                var guardar: EstadoPerfilRepartidor? = null
                val vigente = sesiones.aplicarSiVigente(alta.contexto) {
                    when (r) {
                        Resultado.Habilitado -> {
                            elegibilidad = true
                            val destino = destinoAltaConfirmada(completando, estado.activado)
                            val aceptacion = alta.aceptacionConfirmada()
                            if (!estado.activado || completando || bancosAlta != null || aceptacion != null) {
                                estado = estadoTrasAltaConfirmada(estado, completando, bancosAlta, aceptacion)
                                guardar = estado
                            }
                            paso = destino
                        }
                        Resultado.NoHabilitado, is Resultado.NoHabilitadoTrasFallo -> {
                            elegibilidad = false
                            // Sin elegibilidad no quedan avisos de guardia activos.
                            if (estado.enGuardia) {
                                estado = estado.copy(enGuardia = false)
                                guardar = estado
                            }
                        }
                        is Resultado.Desconocido, Resultado.VerificacionRequerida -> elegibilidad = null
                        else -> Unit
                    }
                    resultado = when {
                        r == Resultado.Habilitado || (r == Resultado.NoHabilitado && !completando) -> null
                        else -> r
                    }
                    if (r !is Resultado.Desconocido) completando = false
                    if (r == Resultado.Habilitado) descartarBorrador()
                    if (paso == null) paso = if (estado.activado) RescuerPaso.HOME else RescuerPaso.PRIMERA_VISITA
                }
                if (!vigente) {
                    elegibilidad = null
                    resultado = Resultado.SesionNoVigente
                    if (paso == null) paso = RescuerPaso.PRIMERA_VISITA
                } else if (accountKey != null && sesiones.esVigente(alta.contexto)) {
                    guardar?.let { store.save(accountKey, it) }
                }
                if (r == Resultado.Habilitado || (enviar && !conservaConsentimiento(r))) {
                    descartarConsentimiento()
                }
                if (!vigente && !sesiones.haySesion()) onSesionRechazada()
            } finally {
                espera = null
                ocupado = false
            }
        }
    }

    fun abrirReglas() {
        if (ocupado || elegibilidad != false || alta == null || !sesiones.esVigente(alta.contexto)) return
        descartarConsentimiento()
        alta.mostrarReglas(reglas?.texto, reglas?.version)
        resultado = null
        completando = false
        descartarBorrador()
        paso = RescuerPaso.REGLAS
    }

    // Tras un conflicto de versión se revisan las reglas sin perder el borrador.
    fun revisarReglas() {
        if (ocupado || alta == null || !sesiones.esVigente(alta.contexto)) return
        descartarConsentimiento()
        alta.mostrarReglas(reglas?.texto, reglas?.version)
        resultado = null
        paso = RescuerPaso.REGLAS
    }

    fun salirDeReglas() {
        descartarConsentimiento()
        descartarBorrador()
        paso = if (estado.activado) RescuerPaso.HOME else RescuerPaso.PRIMERA_VISITA
    }

    fun volverAReglas() {
        if (ocupado) return
        resultado = null
        paso = RescuerPaso.REGLAS
    }

    BackHandler(enabled = paso == RescuerPaso.REGLAS || paso == RescuerPaso.DATOS_BANCARIOS) {
        if (!ocupado) {
            if (paso == RescuerPaso.DATOS_BANCARIOS) volverAReglas() else salirDeReglas()
        }
    }

    LaunchedEffect(alta, accountKey) {
        estado = accountKey?.let { store.load(it) } ?: EstadoPerfilRepartidor()
        ejecutar()
    }

    // Al volver a primer plano se sincroniza con el servidor (solo lecturas).
    AlReanudar { if (paso != null && paso != RescuerPaso.BIENVENIDA) ejecutar() }

    val mensaje = espera ?: if (ocupado) "Verificando el estado de tu alta…" else mensajeAlta(resultado)
    val telefono = requierePerfilAlta(resultado)
    val renovar = requiereReglas(resultado)
    val verificar = elegibilidad == null && resultado != Resultado.SesionNoVigente && resultado != Resultado.SesionRechazada

    when (paso) {
        null -> AvisoAlta(mensaje ?: "Verificando elegibilidad…", modifier = modifier)
        RescuerPaso.PRIMERA_VISITA -> if (elegibilidad == false) {
            RescuerFirstVisitScreen(identidad?.fullName, ::abrirReglas, onNecesitoAlgo, modifier)
        } else {
            AvisoAlta(mensaje, "Verificar elegibilidad".takeIf { verificar && !ocupado }, { ejecutar() }, modifier)
        }
        RescuerPaso.REGLAS -> Column(modifier) {
            RescuerRulesScreen(
                onAtras = ::salirDeReglas,
                onAceptar = {
                    resultado = null
                    paso = pasoTrasAceptarReglas(reglasMarcadas)
                },
                onNoAceptar = ::salirDeReglas,
                modifier = Modifier.weight(1f),

                isChecked = reglasMarcadas,
                onCheckedChange = { reglasMarcadas = it }
            )
            AvisoAlta(mensaje)
        }
        RescuerPaso.DATOS_BANCARIOS -> Column(modifier) {
            fun completar(bancos: Pair<String, String>?) {
                if (ocupado || renovar || verificar) return
                if (telefono && telefonoPerfil != null) {
                    editandoTelefono = true
                    return
                }
                val autorizar = reglas?.let { par ->
                    { alta?.decidirConsentimiento(par.texto, par.version, true) == true }
                }
                val bloqueo = prepararFinalizacionAlta(reglasMarcadas, autorizar)
                if (bloqueo == Resultado.InscripcionNoDisponible) alta?.anotarBloqueoConfiguracion()
                if (bloqueo != null) resultado = bloqueo else ejecutar(true, bancos)
            }
            RescuerBankScreen(
                onAtras = ::volverAReglas,
                onCompletar = { titular, cuenta -> completar(titular to cuenta) },
                onOmitir = { completar(null) },
                modifier = Modifier.weight(1f),
                titularInicial = titularBorrador,
                clabeInicial = clabeBorrador,
                onBorrador = { titular, cuenta ->
                    titularBorrador = titular
                    clabeBorrador = cuenta
                }
            )
            AvisoAlta(mensaje, when {
                ocupado -> null
                telefono -> if (telefonoPerfil != null) "Editar teléfono" else "Ir a Perfil"
                renovar || (!reglasMarcadas && !verificar) -> "Revisar reglas"
                verificar -> "Verificar elegibilidad"
                else -> null
            }, {
                when {
                    telefono -> if (telefonoPerfil != null) editandoTelefono = true else onAbrirPerfil()
                    verificar -> ejecutar()
                    else -> revisarReglas()
                }
            })
            if (editandoTelefono && telefonoPerfil != null) {
                DialogoTelefono(
                    telefonoPerfil = telefonoPerfil,
                    inicial = "",
                    textoCerrar = "Volver al alta",
                    // Guardar el teléfono no envía el alta: requiere otra pulsación.
                    onGuardado = {
                        editandoTelefono = false
                        resultado = null
                    },
                    onSesionPerdida = { if (!sesiones.haySesion()) onSesionRechazada() },
                    onCerrar = { editandoTelefono = false }
                )
            }
        }
        RescuerPaso.BIENVENIDA -> RescuerWelcomeScreen(
            nombreCompleto = identidad?.fullName,
            onIrAlHome = { paso = RescuerPaso.HOME },
            modifier = modifier
        )
        RescuerPaso.HOME -> RescuerHomeScreen(
            estado = estado,
            accountKey = accountKey,
            store = store,
            feedRepo = feedRepo,
            nombreCompleto = identidad?.fullName,
            rescuerEnabledServidor = elegibilidad,
            mensajeInscripcion = mensaje,
            inscribiendo = ocupado,
            onReintentarInscripcion = { if (elegibilidad == false) abrirReglas() else ejecutar() },
            onElegibilidadActualizada = { elegibilidad = it },
            avisoPedido = avisoPedido,
            esAvisoVigente = esAvisoVigente,
            onAvisoConfirmado = onAvisoConfirmado,
            onSesionAvisoRechazada = onSesionRechazada,
            onNecesitoAlgo = onNecesitoAlgo,
            onEstadoCambiado = { estado = it },
            modifier = modifier
        )
    }
}

@Composable
private fun AvisoAlta(
    mensaje: String?,
    accion: String? = null,
    onAccion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (mensaje == null && accion == null) return
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        if (mensaje != null) Text(mensaje, color = EnverTextMuted, fontSize = 12.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (accion != null) TextButton(onClick = onAccion) { Text(accion) }
    }
}
