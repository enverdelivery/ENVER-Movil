package com.uttt.enverdelivery.app.ui.screens.perfil

import com.uttt.enverdelivery.app.data.remote.ProblemaHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.UsersApi

/**
 * Repositorio REAL de eliminación de cuenta (contrato §ACCOUNT DELETION).
 * DELETE /api/v1/users/me → solo 204 confirma. No limpia sesión local:
 * eso lo hace el caller tras [ResultadoEliminacionCuenta.Confirmado].
 */
class CuentaEliminacionApi(
    private val usersApi: UsersApi,
    private val tokenProvider: () -> String?
) : CuentaEliminacionRepository {

    override fun estadoServicio(): EstadoServicioEliminacion =
        if (tokenProvider()?.isNotBlank() == true) {
            EstadoServicioEliminacion.Disponible
        } else {
            EstadoServicioEliminacion.SinContrato
        }

    override suspend fun eliminar(): ResultadoEliminacionCuenta {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
            ?: return ResultadoEliminacionCuenta.NoConfirmado(
                EliminarCuentaMaquina.MENSAJE_NO_DISPONIBLE_CONTRATO
            )
        return when (val r = usersApi.eliminarCuenta(token)) {
            is UsersApi.ResultadoEliminacion.Ok ->
                ResultadoEliminacionCuenta.Confirmado
            is UsersApi.ResultadoEliminacion.Red ->
                ResultadoEliminacionCuenta.NoConfirmado(
                    "No pudimos contactar al servidor. " +
                        "Tu cuenta sigue activa; vuelve a intentarlo."
                )
            is UsersApi.ResultadoEliminacion.Error ->
                mapearError(r.problema)
        }
    }

    private fun mapearError(p: ProblemaHttp): ResultadoEliminacionCuenta {
        // Códigos del contrato (no inventados): reauthentication_required,
        // active_delivery_conflict, authentication_failed.
        return when (p.code) {
            "reauthentication_required" ->
                ResultadoEliminacionCuenta.ReautenticacionRequerida
            "active_delivery_conflict" ->
                ResultadoEliminacionCuenta.EntregaActiva
            else -> when {
                p.tipo == TipoProblema.SESION_INVALIDA ->
                    ResultadoEliminacionCuenta.SesionInvalida
                else ->
                    ResultadoEliminacionCuenta.NoConfirmado(
                        EliminarCuentaMaquina.MENSAJE_NO_CONFIRMADO
                    )
            }
        }
    }
}
