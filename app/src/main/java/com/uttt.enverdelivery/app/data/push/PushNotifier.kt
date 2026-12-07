package com.uttt.enverdelivery.app.data.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.uttt.enverdelivery.app.MainActivity
import com.uttt.enverdelivery.app.data.notificaciones.SolicitudNotifier

/**
 * Muestra notificaciones de push FCM reales (canal propio, sin etiqueta DEMO).
 *
 * - Requiere POST_NOTIFICATIONS en API 33+; sin permiso no se emite (la app
 *   sigue funcionando por polling).
 * - El tap abre MainActivity con deep-link de pedido: [MainActivity.EXTRA_ORDER_ID]
 *   + rol para elegir sección (repardor / solicitante).
 * - Dedup persistente por orderId+type (SharedPreferences + memoria) para no
 *   repetir si el backend reintenta o la app se reinicia.
 */
object PushNotifier {
    const val CANAL_ID = "solicitudes_fcm"
    const val CANAL_NOMBRE = "Notificaciones ENVER"
    private const val PREFS = "enver_push_dedup"

    private val emitidos = mutableSetOf<String>()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun permisoConcedido(context: Context): Boolean =
        SolicitudNotifier.permisoConcedido(context)

    /** Dedup en memoria del proceso (testeable en JVM sin Context). */
    fun yaEmitido(orderId: String, type: String): Boolean =
        "$type:$orderId" in emitidos

    fun yaEmitido(context: Context, orderId: String, type: String): Boolean {
        val clave = "$type:$orderId"
        return clave in emitidos || prefs(context).getBoolean(clave, false)
    }

    fun limpiarParaPruebas() {
        emitidos.clear()
    }

    fun avisar(
        context: Context,
        push: PushPedido,
        tituloFallback: String,
        cuerpoFallback: String
    ): Boolean {
        if (push.orderId.isBlank()) return false
        if (!permisoConcedido(context)) return false
        if (yaEmitido(context, push.orderId, push.type)) return false

        val servicio = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID,
                CANAL_NOMBRE,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos push reales de pedidos ENVER (FCM)."
            }
            servicio.createNotificationChannel(canal)
        }

        val destino = Intent(context, MainActivity::class.java).apply {
            putExtra(SolicitudNotifier.EXTRA_IR_REPARTIDOR, push.role == PushPedido.ROLE_RESCUER)
            putExtra(MainActivity.EXTRA_ORDER_ID, push.orderId)
            putExtra(MainActivity.EXTRA_PUSH_ROLE, push.role)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contenido = PendingIntent.getActivity(
            context,
            push.orderId.hashCode(),
            destino,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titulo = push.title?.takeIf { it.isNotBlank() } ?: tituloFallback
        val cuerpo = push.body?.takeIf { it.isNotBlank() } ?: cuerpoFallback

        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo))
            .setContentIntent(contenido)
            .setAutoCancel(true)
            .build()

        val clave = "${push.type}:${push.orderId}"
        servicio.notify(push.orderId.hashCode(), notificacion)
        prefs(context).edit().putBoolean(clave, true).apply()
        emitidos.add(clave)
        return true
    }
}
