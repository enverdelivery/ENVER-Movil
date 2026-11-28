package com.uttt.enverdelivery.app.data

import com.uttt.enverdelivery.app.data.json.JsonLite
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import com.uttt.enverdelivery.app.data.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Resultado de creación de pedido hacia la UI (T1.1: sin UI todavía).
sealed class ResultadoPedido {
    data object Exito : ResultadoPedido()
    data class Error(val mensaje: String) : ResultadoPedido()
}

// Repositorio delgado de Orders (sin DI framework): toma el token de
// SessionManager y delega en EnverApiV1. Mapea errores al estilo de
// AuthRepositoryApi (mensajes honestos, sin cuerpos ni tokens en logs).
class OrdersRepository(
    private val api: EnverApiV1,
    private val sesion: SessionManager
) {
    suspend fun crearPedido(
        selectedCategory: String,
        orderTitle: String,
        specialInstructions: String,
        tarifa: String,
        deliveryTime: String,
        mediaId: String? = null
    ): ResultadoPedido = withContext(Dispatchers.IO) {
        val token = sesion.tokenActual()
        if (token == null) {
            return@withContext ResultadoPedido.Error(
                "Inicia sesión para publicar tu pedido."
            )
        }

        when (
            val respuesta = api.crearPedido(
                accessToken = token,
                selectedCategory = selectedCategory,
                orderTitle = orderTitle,
                specialInstructions = specialInstructions,
                tarifa = tarifa,
                deliveryTime = deliveryTime,
                mediaId = mediaId
            )
        ) {
            is AuthApi.Resultado.Ok ->
                if (respuesta.code in 200..299) {
                    ResultadoPedido.Exito
                } else {
                    ResultadoPedido.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
                }
            is AuthApi.Resultado.Http -> when {
                respuesta.code == 401 || respuesta.code == 403 ->
                    ResultadoPedido.Error(
                        "Tu sesión no es válida. Inicia sesión de nuevo."
                    )
                respuesta.code == 429 ->
                    ResultadoPedido.Error(
                        "Demasiados intentos. Espera un momento y vuelve a intentar."
                    )
                respuesta.code in 400..499 ->
                    ResultadoPedido.Error(
                        mensajeDelServidor(respuesta.body)
                            ?: "Revisa los datos del pedido e intenta de nuevo."
                    )
                respuesta.code in 500..599 ->
                    ResultadoPedido.Error(
                        "El servidor no está disponible ahora mismo. Intenta más tarde."
                    )
                else ->
                    ResultadoPedido.Error(
                        "Respuesta inesperada del servidor. Intenta más tarde."
                    )
            }
            is AuthApi.Resultado.Red -> ResultadoPedido.Error(mensajeDeRed(respuesta))
        }
    }

    private fun mensajeDeRed(respuesta: AuthApi.Resultado.Red): String =
        when (respuesta.tipo) {
            AuthApi.TipoRed.TIMEOUT ->
                "El servidor tardó demasiado en responder. Intenta de nuevo."
            AuthApi.TipoRed.TLS ->
                "No se pudo establecer una conexión segura con el servidor."
            AuthApi.TipoRed.CONEXION, AuthApi.TipoRed.OTRO ->
                "No se pudo conectar con el servidor. Revisa tu conexión."
        }

    private fun mensajeDelServidor(body: String?): String? {
        val candidatos = listOf("message", "error", "detail")
        for (clave in candidatos) {
            val valor = JsonLite.stringField(body, clave)?.trim()
            if (!valor.isNullOrEmpty() && valor.length <= 200) return valor
        }
        return null
    }
}
