package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen

private val TextDark = Color(0xFF0F172A)

/** CTA principal estilo `EnverBotonPrincipal` de los frames (identidad ENVER). */
@Composable
internal fun BotonPrincipalRescuer(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    cargando: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = habilitado && !cargando,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EnverGreen,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFFCBD5E1),
            disabledContentColor = Color(0xFF64748B)
        )
    ) {
        Text(
            text = if (cargando) "Un momento…" else texto,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Enlace secundario de texto (frames). */
@Composable
internal fun EnlaceRescuer(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    TextButton(onClick = onClick, enabled = habilitado, modifier = modifier.fillMaxWidth()) {
        Text(
            text = texto,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (habilitado) EnverDarkGreen else Color(0xFF94A3B8)
        )
    }
}

/** Píldora de estado/etiqueta (frames). */
@Composable
internal fun PillRescuer(
    texto: String,
    colorFondo: Color,
    colorTexto: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.Surface(
        modifier = modifier,
        color = colorFondo,
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            text = texto,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colorTexto,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

internal val TextoOscuroRescuer = TextDark
