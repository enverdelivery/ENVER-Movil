package com.uttt.enverdelivery.app.data.seguridad

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/**
 * DevSecOps (2026-12-07, decisión del propietario): copiar datos bancarios (CLABE)
 * marcándolos como SENSIBLES en Android 13+ (API 33). El sistema oculta entonces el
 * contenido en la vista previa del portapapeles. La copia funciona igual en todas las
 * versiones; en Android < 13 el comportamiento no cambia (la marca no existe allí).
 */
object PortapapelesSensible {

    fun clip(etiqueta: String, texto: String): ClipData =
        ClipData.newPlainText(etiqueta, texto).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }

    fun copiar(context: Context, etiqueta: String, texto: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(clip(etiqueta, texto))
    }
}
