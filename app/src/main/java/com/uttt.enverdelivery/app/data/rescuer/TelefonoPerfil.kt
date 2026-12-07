package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemaOperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemasHttp
import com.uttt.enverdelivery.app.data.remote.RecuperacionHttp
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import java.math.BigInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Guarda el teléfono del perfil (PATCH /users/me, solo `phone`). Solo informa
 * [Resultado.Guardado] cuando el servidor devuelve ese valor para el titular.
 * Cada intento relee antes el perfil, de modo que un PATCH incierto se concilia
 * sin repetirse. No reintenta escrituras ni normaliza prefijos.
 */
class TelefonoPerfil(
    private val usuarios: UsersApi,
    private val sesiones: SessionManager,
    private val contexto: SessionManager.ContextoOperacion,
    private val diagnostico: (String) -> Unit = {},
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val nanoTime: () -> Long = System::nanoTime
) {
    sealed interface Resultado {
        data object Guardado : Resultado
        data object FormatoInvalido : Resultado
        data class Rechazado(val problema: ProblemaOperacionHttp) : Resultado
        data class NoConfirmado(val problema: ProblemaOperacionHttp?) : Resultado
        data class Espera(val segundos: BigInteger) : Resultado
        data object EnCurso : Resultado
        data object SesionNoVigente : Resultado
        data object SesionRechazada : Resultado
    }

    private class Lectura(val telefono: String?, val titular: SessionManager.ContextoOperacion)

    private val ambito = RecuperacionHttp.Ambito(contexto, OperacionHttp.PERFIL)
    private var espera: RecuperacionHttp? = null
    private var enCurso = false

    suspend fun guardar(entrada: String): Resultado {
        val telefono = entrada.trim()
        if (!esTelefonoValido(telefono)) return Resultado.FormatoInvalido
        synchronized(this) {
            if (!sesiones.esVigente(contexto)) return Resultado.SesionNoVigente
            if (enCurso) return Resultado.EnCurso
            enCurso = true
        }
        return try {
            withContext(io) { escribir(telefono) }
        } finally {
            synchronized(this) { enCurso = false }
        }
    }

    private fun escribir(telefono: String): Resultado {
        espera?.segundosRestantes(ambito)?.takeIf { it.signum() > 0 }?.let { return Resultado.Espera(it) }

        val previa = sesiones.despacharSiVigente(contexto, usuarios::leerPerfilAlta)
            ?: return Resultado.SesionNoVigente
        validarSesion(previa)?.let { return it }
        val actual = leer(previa) ?: return fallo(previa, "lectura")
        if (actual.telefono == telefono) return Resultado.Guardado

        val patch = sesiones.despacharSiVigente(actual.titular) { usuarios.enviarTelefonoPerfil(it, telefono) }
            ?: return Resultado.SesionNoVigente
        anotar("guardado", patch)
        validarSesion(patch)?.let { return it }
        if (leer(patch)?.telefono == telefono) return Resultado.Guardado

        val problema = ProblemasHttp.de(patch, OperacionHttp.PERFIL)
        registrarEspera(patch)
        val status = patch.httpStatus
        if (status != null && status in 400..499 && problema != null) return Resultado.Rechazado(problema)
        // Resultado incierto: si no hay plazo que respetar, se concilia solo leyendo.
        if (espera?.segundosRestantes(ambito)?.signum() == 1) return Resultado.NoConfirmado(problema)
        val posterior = sesiones.despacharSiVigente(contexto, usuarios::leerPerfilAlta)
            ?: return Resultado.SesionNoVigente
        validarSesion(posterior)?.let { return it }
        return if (leer(posterior)?.telefono == telefono) Resultado.Guardado
        else Resultado.NoConfirmado(problema)
    }

    /** Solo un 200 completo del titular de la sesión. */
    private fun leer(r: EnverHttp.Respuesta): Lectura? {
        val (id, telefono) = usuarios.titularYTelefono(r) ?: return null
        val titular = sesiones.vincularPerfilAutenticado(contexto, id) ?: return null
        return Lectura(telefono, titular)
    }

    private fun fallo(r: EnverHttp.Respuesta, fase: String): Resultado {
        anotar(fase, r)
        registrarEspera(r)
        val problema = ProblemasHttp.de(r, OperacionHttp.PERFIL)
        return Resultado.NoConfirmado(problema)
    }

    private fun registrarEspera(r: EnverHttp.Respuesta) {
        espera = RecuperacionHttp(sesiones, ambito, r, false, nanoTime)
    }

    private fun validarSesion(r: EnverHttp.Respuesta): Resultado? = when {
        sesiones.invalidarPorHttp(contexto, r.httpStatus) -> Resultado.SesionRechazada
        !sesiones.esVigente(contexto) -> Resultado.SesionNoVigente
        else -> null
    }

    private fun anotar(fase: String, r: EnverHttp.Respuesta) =
        diagnostico("telefono fase=$fase http=${r.httpStatus ?: "sin_respuesta"}")

    companion object {
        private val E164 = Regex("\\+[1-9][0-9]{1,14}")

        fun esTelefonoValido(telefono: String): Boolean = E164.matches(telefono)

        // Textos propuestos en FT-13 §R2, pendientes de Producto.
        fun mensaje(r: Resultado): String? = when (r) {
            Resultado.Guardado, Resultado.EnCurso -> null
            Resultado.FormatoInvalido -> "Ingresa un teléfono con código de país, empezando con +."
            is Resultado.Rechazado -> r.problema.mensaje
            is Resultado.NoConfirmado -> r.problema?.mensaje ?: "No pudimos confirmar que se guardó tu teléfono."
            is Resultado.Espera -> "Espera ${r.segundos} s antes de continuar."
            Resultado.SesionNoVigente, Resultado.SesionRechazada -> "Vuelve a iniciar sesión para continuar."
        }
    }
}
