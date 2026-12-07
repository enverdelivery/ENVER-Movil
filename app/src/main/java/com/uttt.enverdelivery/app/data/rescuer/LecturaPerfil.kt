package com.uttt.enverdelivery.app.data.rescuer

import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.session.SessionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lectura de Perfil: datos del titular y elegibilidad confirmada por servidor. */
sealed interface LecturaPerfil {
    /** [elegibilidad] null = desconocida; nunca se deduce de datos locales. */
    data class Leida(val perfil: UsersApi.ResultadoPerfil, val elegibilidad: Boolean?) : LecturaPerfil
    data object SesionNoVigente : LecturaPerfil
    data object SesionRechazada : LecturaPerfil
}

suspend fun leerPerfilServidor(
    usuarios: UsersApi,
    sesiones: SessionManager,
    contexto: SessionManager.ContextoOperacion,
    io: CoroutineDispatcher = Dispatchers.IO
): LecturaPerfil = withContext(io) {
    val perfil = sesiones.despacharSiVigente(contexto, usuarios::me)
        ?: return@withContext LecturaPerfil.SesionNoVigente
    val estadoPerfil = (perfil as? UsersApi.ResultadoPerfil.Error)?.problema?.httpStatus
    if (sesiones.invalidarPorHttp(contexto, estadoPerfil)) return@withContext LecturaPerfil.SesionRechazada
    val estado = sesiones.despacharSiVigente(contexto, usuarios::leerElegibilidadAlta)
        ?: return@withContext LecturaPerfil.SesionNoVigente
    if (sesiones.invalidarPorHttp(contexto, estado.httpStatus)) return@withContext LecturaPerfil.SesionRechazada
    if (!sesiones.esVigente(contexto)) return@withContext LecturaPerfil.SesionNoVigente
    LecturaPerfil.Leida(perfil, usuarios.elegibilidadConfirmada(estado))
}
