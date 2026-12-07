package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.rescuer.ReglaRepartidor
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted
private val SoftLilac = Color(0xFFF2F3FF)

/**
 * Frame207 — reglas obligatorias (PASO 1 DE 2).
 * Checkbox controla «Comenzar»; sin aceptar no se avanza.
 */
@Composable
fun RescuerRulesScreen(
    onAtras: () -> Unit,
    onAceptar: () -> Unit,
    onNoAceptar: () -> Unit,
    soloLectura: Boolean = false,
    modifier: Modifier = Modifier,
    isChecked: Boolean = false,
    onCheckedChange: (Boolean) -> Unit = {}
) {
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EnverBackground)
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.clickable { onAtras() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Atrás",
                tint = TextDark,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Atrás",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextDark
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(SoftLilac)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PASO 1 DE 2",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EnverDarkGreen
                )
                Text(
                    text = "Registro de repartidor",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextGray
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { 0.5f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EnverDarkGreen,
                trackColor = Color(0xFFE5E7EB),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(color = Color(0xFF6FFBBE), shape = RoundedCornerShape(12.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = EnverDarkGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CÓDIGO DE HONOR · CAMPUS UTTT",
                    color = EnverDarkGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = RescuerReglas.TITULO,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = RescuerReglas.INTRO,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(16.dp))
        ReglaRepartidor.entries.forEach { regla ->
            if (regla.ordinal > 0) Spacer(modifier = Modifier.height(10.dp))
            val (icono, fondo, tinte) = when (regla) {
                ReglaRepartidor.ENTREGA ->
                    Triple(Icons.Default.LocalShipping, Color(0xFF6FFBBE), EnverDarkGreen)
                ReglaRepartidor.SEGUIMIENTO ->
                    Triple(Icons.Default.Update, Color(0xFFE0E7FF), Color(0xFF4B41E1))
                ReglaRepartidor.CANCELACION ->
                    Triple(Icons.Default.HistoryEdu, Color(0xFFFEF3C7), Color(0xFFD97706))
            }
            RuleCard(
                icon = icono,
                iconBg = fondo,
                iconTint = tinte,
                title = regla.titulo,
                subtitle = regla.descripcion,
                badgeText = regla.etiqueta
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SoftLilac)
                .clickable(enabled = !soloLectura) { onCheckedChange(!isChecked) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isChecked,
                onCheckedChange = if (soloLectura) null else onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = EnverGreen)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = RescuerReglas.TEXTO_ACEPTACION,
                fontSize = 11.sp,
                color = TextGray
            )
        }

        if (!soloLectura) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { if (isChecked) onAceptar() },
                enabled = isChecked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EnverGreen,
                    disabledContainerColor = Color(0xFFE2E8F0)
                )
            ) {
                Text(
                    text = "Comenzar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isChecked) Color.White else Color(0xFF94A3B8)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No aceptar",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextGray,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { onNoAceptar() }
                    .padding(8.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Versión de reglas: ${RescuerReglas.VERSION}",
                fontSize = 11.sp,
                color = TextGray,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun RuleCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = EnverCardBg)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, fontSize = 11.sp, color = TextGray)
            }
            Surface(color = iconBg, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = iconTint
                )
            }
        }
    }
}
