package com.uttt.enverdelivery.app.ui.components.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.R
import com.uttt.enverdelivery.app.ui.screens.usuario.ValoresPerfil
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

// Encabezado global de ENVER (única instancia, mostrada por la estructura compartida
// de la sección principal: Home, Nuevo pedido, Pedidos, Perfil).
// Distribución: LOGO OFICIAL a la izquierda; nombre + lema centrados; campus debajo
// del lema (texto estático como fallback; vendrá del perfil cuando exista backend).
// Derecha: vacía por diseño (sin botones ni acciones).
@Composable
fun EnverGlobalHeader(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.logo_enver),
            contentDescription = "Logo de ENVER",
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ENVER — SÁLVAME LA CLASE",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = EnverTextMuted,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = ValoresPerfil.CAMPUS,
                    fontSize = 11.sp,
                    color = EnverTextMuted
                )
            }
        }
    }
}
