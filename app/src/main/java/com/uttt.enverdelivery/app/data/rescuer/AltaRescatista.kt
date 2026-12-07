package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemaOperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemasHttp
import com.uttt.enverdelivery.app.data.remote.RecuperacionHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import java.math.BigInteger

/** Una instancia por flujo y generación de sesión. Las operaciones de red son bloqueantes (IO).
 * No persiste consentimiento ni elegibilidad. El consumidor vuelve a validar [contexto] al aplicar
 * un resultado; solo [Resultado.SesionRechazada] señala un 401 que cerró la sesión vigente.
 */
class AltaRescatista(
    private val usuarios: UsersApi,
    private val sesiones: SessionManager,
    val contexto: SessionManager.ContextoOperacion,
    /** Autoriza el par texto/versión. Sin fuente autorizada el flujo es de solo lectura. */
    private val autoriza: (texto: String, version: String) -> Boolean = { _, _ -> false },
    private val diagnostico: (String) -> Unit = {},
    private val reloj: () -> Long = System::currentTimeMillis,
    private val nanoTime: () -> Long = System::nanoTime
) {
    sealed interface Resultado {
        data object Habilitado : Resultado
        data object NoHabilitado : Resultado
        data class NoHabilitadoTrasFallo(val problema: ProblemaOperacionHttp) : Resultado
        data class Desconocido(val problema: ProblemaOperacionHttp?) : Resultado
        data class Espera(
            val segundos: BigInteger,
            val conciliacionPendiente: Boolean,
            val causa: TipoProblema? = null
        ) : Resultado
        data class Rechazado(val problema: ProblemaOperacionHttp) : Resultado
        data object PerfilNoVerificado : Resultado
        data object TelefonoInvalido : Resultado
        data object ConsentimientoRequerido : Resultado
        data object InscripcionNoDisponible : Resultado
        data object ReglasPorRenovar : Resultado
        data object VerificacionRequerida : Resultado
        data object EnCurso : Resultado
        data object SinConciliacion : Resultado
        data object SesionNoVigente : Resultado
        data object SesionRechazada : Resultado
    }

    /** Versión que salió en un `POST` y el momento del envío. */
    data class AceptacionEnviada(val version: String, val enMillis: Long)

    private class Par(val texto: String, val version: String)
    private var enviada: AceptacionEnviada? = null

    private var mostrado: Par? = null
    private var consentido: Par? = null
    private val versionesRechazadas = mutableSetOf<String>()
    private var enCurso = false
    private var elegibilidad: Boolean? = null
    private var espera: RecuperacionHttp? = null
    private var causaEspera: TipoProblema? = null
    private var pendiente = false
    private var falloEnvioPendiente: ProblemaOperacionHttp? = null
    private val ambito = RecuperacionHttp.Ambito(contexto, OperacionHttp.ALTA)

    /** La marca local de guardia solo cuenta con elegibilidad confirmada en esta sesión. No abre red. */
    @Synchronized
    fun guardiaConfirmada(marcaLocal: Boolean?): Boolean =
        marcaLocal == true && elegibilidad == true && sesiones.esVigente(contexto)

    /** Solo registra un par autorizado, para que lo aceptado sea lo que se envía. */
    @Synchronized
    fun mostrarReglas(texto: String?, version: String?) {
        if (mostrado?.let { it.texto == texto && it.version == version } == true) return
        consentido = null
        mostrado = if (sesiones.esVigente(contexto) && !texto.isNullOrBlank() && version != null &&
            UsersApi.versionAltaValida(version) && autoriza(texto, version)
        ) Par(texto, version) else null
    }

    @Synchronized
    fun decidirConsentimiento(texto: String, version: String, aceptado: Boolean): Boolean {
        val par = mostrado
        consentido = par?.takeIf {
            aceptado && !enCurso && it.texto == texto && it.version == version &&
                version !in versionesRechazadas && sesiones.esVigente(contexto)
        }
        return consentido != null
    }

    /** Solo existe si hubo un envío no rechazado y un `GET` posterior confirmó la elegibilidad. */
    @Synchronized
    fun aceptacionConfirmada(): AceptacionEnviada? =
        enviada.takeIf { elegibilidad == true && sesiones.esVigente(contexto) }

    /** Lectura al abrir o por acción explícita. Nunca despacha un POST. */
    fun verificar(): Resultado = operar { leer(false) }

    /** Única toma automática admisible al vencer un plazo. Si el GET falla, usar [verificar]. */
    fun conciliarPendiente(): Resultado = operar { leer(true) }

    @Synchronized
    fun segundosRestantes(): BigInteger? = if (sesiones.esVigente(contexto)) {
        espera?.segundosRestantes(ambito) ?: BigInteger.ZERO
    } else null

    /** Acción expresa. Hace falta un GET de elegibilidad previo con false y un consentimiento nuevo. */
    fun inscribir(): Resultado = operar {
        val par = synchronized(this) {
            esperaPositiva()?.let { return@operar it }
            if (elegibilidad == true) return@operar Resultado.Habilitado
            if (pendiente || elegibilidad != false) return@operar Resultado.VerificacionRequerida
            if (mostrado?.version in versionesRechazadas) return@operar Resultado.ReglasPorRenovar
            consentido ?: return@operar Resultado.ConsentimientoRequerido
        }

        val perfil = sesiones.despacharSiVigente(contexto, usuarios::leerPerfilAlta)
            ?: return@operar Resultado.SesionNoVigente
        anotar("perfil", perfil, OperacionHttp.PERFIL)
        validarSesion(perfil)?.let { return@operar it }
        ProblemasHttp.de(perfil, OperacionHttp.PERFIL)?.let {
            registrarEspera(perfil, false)
            return@operar Resultado.Rechazado(it)
        }
        val (id, telefono) = usuarios.titularYTelefono(perfil) ?: return@operar Resultado.PerfilNoVerificado
        val titular = sesiones.vincularPerfilAutenticado(contexto, id)
            ?: return@operar Resultado.PerfilNoVerificado
        if (telefono == null || !E164.matches(telefono)) return@operar Resultado.TelefonoInvalido

        synchronized(this) {
            if (consentido !== par || mostrado !== par) return@operar Resultado.ConsentimientoRequerido
            consentido = null
            // Desde aquí, aunque se cancele la acción, no se permite escribir sin un nuevo GET.
            elegibilidad = null
        }
        val momento = reloj()
        val post = sesiones.despacharSiVigente(titular) { usuarios.enviarAlta(it, par.version) }
            ?: return@operar Resultado.SesionNoVigente
        anotar("envio", post, OperacionHttp.ALTA)
        validarSesion(post)?.let { return@operar it }

        val status = post.httpStatus
        // Un 201 no es éxito contractual: se concilia como respuesta incierta, igual que un 5xx.
        val conciliar = status == null || status in 200..299 || status in 500..599 || post.lecturaFallida
        val problema = ProblemasHttp.de(post, OperacionHttp.ALTA)
        synchronized(this) {
            if (problema?.conflicto == ConflictoHttp.REGLAS) versionesRechazadas.add(par.version)
            if (!conciliar) elegibilidad = false // último GET, no una inferencia del POST
            enviada = if (conciliar) AceptacionEnviada(par.version, momento) else null
        }
        registrarEspera(post, conciliar)
        if (conciliar) synchronized(this) { falloEnvioPendiente = problema }
        if (conciliar) leer(true) else Resultado.Rechazado(checkNotNull(problema))
    }

    private fun leer(soloPendiente: Boolean): Resultado {
        val falloEnvio = synchronized(this) {
            if (soloPendiente && !pendiente) return Resultado.SinConciliacion
            esperaPositiva()?.let { return it }
            if (pendiente && espera?.tomarGetDiferido(ambito) != true) return Resultado.SesionNoVigente
            pendiente = false
            espera = null
            causaEspera = null
            elegibilidad = null
            falloEnvioPendiente.also { falloEnvioPendiente = null }
        }
        val get = sesiones.despacharSiVigente(contexto, usuarios::leerElegibilidadAlta)
            ?: return Resultado.SesionNoVigente
        anotar("estado", get, OperacionHttp.ELEGIBILIDAD)
        validarSesion(get)?.let { return it }
        val habilitado = usuarios.elegibilidadConfirmada(get)
        if (habilitado == null) {
            registrarEspera(get, false)
            return Resultado.Desconocido(ProblemasHttp.de(get, OperacionHttp.ELEGIBILIDAD))
        }
        synchronized(this) {
            elegibilidad = habilitado
            if (!habilitado) enviada = null
        }
        return when {
            habilitado -> Resultado.Habilitado
            falloEnvio != null -> Resultado.NoHabilitadoTrasFallo(falloEnvio)
            else -> Resultado.NoHabilitado
        }
    }

    /** El flujo terminó sin poder enviar porque no hay reglas autorizadas configuradas. */
    fun anotarBloqueoConfiguracion() = diagnostico("alta fase=local bloqueo=reglas_no_configuradas envio=no")

    // Solo fase, código HTTP y categorías propias: nunca cuerpos, credenciales ni identidad.
    private fun anotar(fase: String, r: EnverHttp.Respuesta, operacion: OperacionHttp) {
        val problema = ProblemasHttp.de(r, operacion)
        diagnostico("alta fase=$fase http=${r.httpStatus ?: "sin_respuesta"} " +
            "categoria=${problema?.tipo?.name ?: "OK"} conflicto=${problema?.conflicto?.name ?: "-"}")
    }

    private fun validarSesion(r: EnverHttp.Respuesta): Resultado? = when {
        sesiones.invalidarPorHttp(contexto, r.httpStatus) -> Resultado.SesionRechazada
        !sesiones.esVigente(contexto) -> Resultado.SesionNoVigente
        else -> null
    }

    @Synchronized
    private fun registrarEspera(r: EnverHttp.Respuesta, conciliar: Boolean) {
        // El plazo pertenece al flujo de alta, incluso si nació de una de sus lecturas.
        espera = RecuperacionHttp(sesiones, ambito, r, conciliar, nanoTime)
        causaEspera = ProblemasHttp.de(r, OperacionHttp.ALTA)?.tipo
        pendiente = conciliar
    }

    private fun esperaPositiva(): Resultado.Espera? = espera?.segundosRestantes(ambito)
        ?.takeIf { it.signum() > 0 }?.let { Resultado.Espera(it, pendiente, causaEspera) }

    private inline fun operar(accion: () -> Resultado): Resultado {
        synchronized(this) {
            if (!sesiones.esVigente(contexto)) return Resultado.SesionNoVigente
            if (enCurso) return Resultado.EnCurso
            enCurso = true
        }
        try {
            val resultado = accion()
            return if (resultado == Resultado.SesionRechazada || sesiones.esVigente(contexto)) resultado
            else Resultado.SesionNoVigente
        } finally {
            synchronized(this) { enCurso = false }
        }
    }

    private companion object {
        val E164 = Regex("\\+[1-9][0-9]{1,14}")
    }
}
