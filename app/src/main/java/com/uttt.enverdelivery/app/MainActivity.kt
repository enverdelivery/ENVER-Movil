package com.uttt.enverdelivery.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.navigation.AppNavHost
import com.uttt.enverdelivery.app.navigation.RecepcionAvisoPedido
import com.uttt.enverdelivery.app.ui.theme.EnverTheme

class MainActivity : ComponentActivity() {

    private class EstadoAvisos {
        val recepcion = mutableStateOf(RecepcionAvisoPedido.Vacia)
    }

    private lateinit var avisos: EstadoAvisos
    private val sesiones by lazy { AuthGraph.sesion(this) }
    private fun generacionActual(): Any? = sesiones.capturarOperacion()?.generacion

    @Suppress("DEPRECATION") // Retención solo en memoria, sin serializar ID ni datos de sesión.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val retenido = lastCustomNonConfigurationInstance as? EstadoAvisos
        avisos = retenido ?: EstadoAvisos()
        val generacion = generacionActual()
        avisos.recepcion.value = RecepcionAvisoPedido.alCrear(
            savedInstanceState != null, retenido?.recepcion?.value, generacion
        ) { RecepcionAvisoPedido.Vacia.recibir(intent, generacion) }
        setContent {
            EnverTheme {
                AppNavHost(
                    avisoPedido = avisos.recepcion.value.pendiente(generacionActual()),
                    esAvisoVigente = { id -> avisos.recepcion.value.pendiente(generacionActual())?.id == id },
                    onAvisoConfirmado = { id -> avisos.recepcion.value = avisos.recepcion.value.confirmar(id) },
                    // Con sesión válida la raíz es Home: el tap de notificación
                    // no debe forzar Welcome/Login otra vez.
                    haySesionInicial = generacion != null
                )
            }
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onRetainCustomNonConfigurationInstance(): Any = avisos

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTop + CLEAR_TOP: reutiliza la instancia; no se pierde la sesión
        // ni se recrea el NavHost completo.
        avisos.recepcion.value = avisos.recepcion.value.recibir(intent, generacionActual())
    }

    private fun RecepcionAvisoPedido.recibir(intent: Intent?, generacion: Any?) = recibir(
        intent?.getStringExtra(EXTRA_ORDER_ID), intent?.getStringExtra(EXTRA_PUSH_ROLE), generacion
    )

    companion object {
        /** Deep-link de pedido en push FCM (data.orderId). */
        const val EXTRA_ORDER_ID = "enver_order_id"
        /** Rol del push: "rescuer" | "requester" (PushPedido.ROLE_*). */
        const val EXTRA_PUSH_ROLE = "enver_push_role"
    }
}
