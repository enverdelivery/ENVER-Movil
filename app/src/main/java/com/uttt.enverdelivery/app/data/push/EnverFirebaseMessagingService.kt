package com.uttt.enverdelivery.app.data.push

import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.uttt.enverdelivery.app.EnverApp

/**
 * Servicio FCM: recibe push reales del backend (cuando exista el emisor)
 * y renueva el token.
 *
 * IMPORTANTE — estado de infraestructura (2026-12-03):
 * - Requiere `app/google-services.json` (proyecto Firebase del propietario).
 *   Sin él el plugin google-services no se aplica y Firebase no se inicializa;
 *   este servicio no se invoca en runtime.
 * - Requiere un endpoint de registro de token + emisor de mensajes en el
 *   backend (la guía vigente NO los documenta; ver docs/CONTRATO_FCM.md).
 *   Hasta entonces no hay push entrante; el token se guarda localmente.
 * - Sin llamadas Log/println (SecurityLogsTest): solo efectos de negocio.
 */
class EnverFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // Token nuevo/renovado: persistir. El envío al backend queda pendiente
        // del contrato de registro (no se inventa endpoint).
        FcmTokenStore(this).guardar(token)
        // TODO(contrato): registrar token en el backend cuando la guía
        // documente la ruta (docs/CONTRATO_FCM.md §2). No se llama a
        // rutas inexistentes.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val push = PushPedido.desdeData(message.data) ?: return
        val titulo = message.notification?.title
            ?: push.title
            ?: "Actualización de pedido ENVER"
        val cuerpo = message.notification?.body
            ?: push.body
            ?: "Toca para ver el detalle"
        PushNotifier.avisar(
            context = this,
            push = push,
            tituloFallback = titulo,
            cuerpoFallback = cuerpo
        )
    }

    companion object {
        /**
         * Solicita el token actual (o el cacheado). Devuelve null si Firebase
         * no está inicializado (sin google-services.json) o falla la red de
         * Google Play services.
         */
        fun obtenerToken(onResultado: (String?) -> Unit) {
            try {
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token -> onResultado(token) }
                    .addOnFailureListener { onResultado(null) }
            } catch (_: IllegalStateException) {
                // FirebaseApp no inicializado (sin google-services.json).
                onResultado(null)
            }
        }

        /** Diagnóstico: true si Firebase tiene al menos una app configurada. */
        fun firebaseDisponible(): Boolean {
            val ctx = EnverApp.appContext ?: return false
            return try {
                com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty()
            } catch (_: Exception) {
                false
            }
        }
    }
}
