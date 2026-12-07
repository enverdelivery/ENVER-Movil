package com.uttt.enverdelivery.app.data.notificaciones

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

/**
 * Notificaciones LOCALES de nuevas solicitudes (FT-11 R9).
 *
 * - Son notificaciones del sistema (no push): sin FCM, sin secretos, sin red.
 * - Sin etiquetas DEMO: el canal y el título presentan avisos reales de feed.
 * - Dedup persistente por id de pedido (SharedPreferences; sobrevive reinicios).
 * - El tap abre el pedido concreto en modo repartidor.
 * - Arquitectura REAL (FCM al aceptar el contrato) queda documentada en la spec.
 */
object SolicitudNotifier {
    const val CANAL_ID = "solicitudes_nuevas"
    const val CANAL_NOMBRE = "Solicitudes nuevas"
    const val EXTRA_IR_REPARTIDOR = "enver_ir_repartidor"
    private const val PREFS = "enver_notif_dedup"
    private const val KEY_BASELINE_SEMBRADO = "baseline_feed_sembrado"

    /** Núcleo puro de decisión (testeable en JVM, sin Android). */
    fun debeAvisar(enGuardia: Boolean, permisoConcedido: Boolean, yaNotificado: Boolean): Boolean =
        enGuardia && permisoConcedido && !yaNotificado

    fun permisoConcedido(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Ids ya notificados en este proceso (dedup en memoria de respaldo). */
    private val notificados = mutableSetOf<String>()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Dedup en memoria del proceso (testeable en JVM sin Context). */
    fun yaNotificado(idPedido: String): Boolean = idPedido in notificados

    /** Dedup persistente: SharedPreferences + memoria del proceso. */
    fun yaNotificado(context: Context, idPedido: String): Boolean =
        idPedido in notificados || prefs(context).getBoolean(idPedido, false)

    /** Cierre de sesión: otra cuenta no hereda avisos ya emitidos ni el baseline de la anterior. */
    fun limpiarAlCerrarSesion(context: Context) {
        notificados.clear()
        prefs(context).edit().clear().apply()
    }

    /** Solo para pruebas JVM/instrumentadas controladas. */
    fun limpiarParaPruebas() {
        notificados.clear()
    }

    /**
     * Marca ids como ya conocidos SIN emitir notificación.
     * Se usa en la primera carga del feed para no avisar pedidos históricos.
     * El flag de baseline es persistente: al reabrir la pantalla no se
     * re-siembran pedidos nuevos que debían avisar.
     */
    fun sembrarIds(context: Context, ids: Collection<String>) {
        val p = prefs(context)
        if (p.getBoolean(KEY_BASELINE_SEMBRADO, false)) return
        if (ids.isEmpty()) return
        val editor = p.edit()
        ids.forEach { editor.putBoolean(it, true) }
        editor.putBoolean(KEY_BASELINE_SEMBRADO, true)
        editor.apply()
        notificados.addAll(ids)
    }

    /** Solo para pruebas JVM/instrumentadas controladas. */
    fun limpiarBaselineParaPruebas() {
        // Preferencias se limpian en tests instrumentados; aquí solo memoria.
        notificados.clear()
    }

    /**
     * Emite la notificación local si corresponde. Devuelve true si se emitió.
     * [enGuardia] viene del perfil persistido del repartidor (disponibilidad ≠ pedido).
     */
    fun avisarNuevaSolicitud(
        context: Context,
        enGuardia: Boolean,
        idPedido: String,
        titulo: String,
        tarifa: String
    ): Boolean {
        if (idPedido.isBlank()) return false
        if (!debeAvisar(enGuardia, permisoConcedido(context), yaNotificado(context, idPedido))) {
            return false
        }

        val servicio = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID,
                CANAL_NOMBRE,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos de nuevas solicitudes publicadas en tu campus."
            }
            servicio.createNotificationChannel(canal)
        }

        val destino = Intent(context, MainActivity::class.java).apply {
            data = android.net.Uri.Builder().scheme("enver").authority("solicitud").appendPath(idPedido).build()
            putExtra(EXTRA_IR_REPARTIDOR, true)
            // Deep-link al pedido concreto (mismo canal que PushNotifier):
            // el tap abre el detalle de ESTE id, no solo el feed.
            putExtra(MainActivity.EXTRA_ORDER_ID, idPedido)
            putExtra(MainActivity.EXTRA_PUSH_ROLE, "rescuer")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contenido = PendingIntent.getActivity(
            context,
            idPedido.hashCode(),
            destino,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Nueva solicitud disponible")
            .setContentText(listOf(titulo, tarifa).filter { it.isNotBlank() }.joinToString(" · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(titulo))
            .setContentIntent(contenido)
            .setAutoCancel(true)
            .build()

        servicio.notify(idPedido.hashCode(), notificacion)
        prefs(context).edit().putBoolean(idPedido, true).apply()
        notificados.add(idPedido)
        return true
    }
}
