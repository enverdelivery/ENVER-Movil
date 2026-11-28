package com.uttt.enverdelivery.app.data

import android.content.Context
import android.util.Log
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.KeystoreTokenStorage
import com.uttt.enverdelivery.app.data.session.SessionManager

// Punto único de composición de la autenticación (sin framework DI: fábrica
// simple según constitución §A.6). Todas las pantallas comparten la MISMA
// instancia para que login/guardado y cierre/limpieza operen sobre la misma
// sesión (y la misma identidad: no existen fuentes de verdad duplicadas).
object AuthGraph {
    @Volatile
    private var instancia: AuthRepository? = null

    @Volatile
    private var sesion: SessionManager? = null

    @Volatile
    private var pedidos: OrdersRepository? = null

    fun repositorio(context: Context): AuthRepository {
        inicializar(context.applicationContext)
        return instancia!!
    }

    // T1.1: repositorio de creación de pedido (misma sesión; sin UI aún).
    fun pedidos(context: Context): OrdersRepository {
        inicializar(context.applicationContext)
        return pedidos!!
    }

    // Identidad real del registro (fullName/email) para saludo, perfil y la
    // pantalla de éxito. Null cuando aún no hay registro en este dispositivo.
    fun identidad(context: Context): Identidad? {
        inicializar(context.applicationContext)
        return sesion!!.identidad()
    }

    @Synchronized
    private fun inicializar(appContext: Context) {
        if (instancia != null) return
        val almacenamiento = KeystoreTokenStorage(appContext)
        val gestor = SessionManager(almacenamiento)
        // Diagnóstico temporal en Logcat (sólo op/etapa/http-o-fallo/duración;
        // nunca cuerpos, credenciales, tokens ni identidad). Suficiente para
        // leer en el dispositivo por qué falla una petición de autenticación.
        val api = AuthApi(diagnostico = { mensaje -> Log.d("EnverAuth", mensaje) })
        val apiV1 = EnverApiV1(diagnostico = { mensaje -> Log.d("EnverOrders", mensaje) })
        sesion = gestor
        instancia = AuthRepositoryApi(api, gestor)
        pedidos = OrdersRepository(apiV1, gestor)
    }
}
