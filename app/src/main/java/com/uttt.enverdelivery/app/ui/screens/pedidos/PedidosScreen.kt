
package com.uttt.enverdelivery.app.ui.screens.pedidos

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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.ui.components.media.EnverImage
import com.uttt.enverdelivery.app.ui.components.media.ImageSource
import com.uttt.enverdelivery.app.ui.screens.home.OrderItem
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private const val HISTORIAL = "HISTORIAL"
private const val CANCELADOS = "CANCELADOS"

private val EnverTextPrimary = Color(0xFF0F172A)

@Composable
fun PedidosScreen(modifier: Modifier = Modifier) {
    var selectedSection by rememberSaveable {
        mutableStateOf(HISTORIAL)
    }

    var searchQuery by rememberSaveable {
        mutableStateOf("")
    }

    val pedidosBase = when (selectedSection) {
        HISTORIAL -> PedidosLocalState.pedidos
        else -> emptyList()
    }

    val query = searchQuery.trim()

    val pedidosFiltrados = pedidosBase.filter { pedido ->
        pedido.title.contains(query, ignoreCase = true) ||
                pedido.cost.contains(query, ignoreCase = true) ||
                pedido.faculty?.contains(query, ignoreCase = true) == true ||
                pedido.requesterName?.contains(query, ignoreCase = true) == true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = "Mis pedidos",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = EnverTextPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 18.dp)
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = {
                Text(
                    text = "Buscar producto, aula o repartidor",
                    fontSize = 12.sp,
                    color = EnverTextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Buscar pedidos",
                    tint = EnverTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = EnverTextPrimary,
                unfocusedTextColor = EnverTextPrimary,
                focusedBorderColor = EnverGreen,
                unfocusedBorderColor = Color(0xFFE2E8F0),
                cursorColor = EnverGreen,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = EnverInputBg,
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SeccionPedidoTab(
                text = "Historial",
                selected = selectedSection == HISTORIAL,
                modifier = Modifier.weight(1f),
                onClick = { selectedSection = HISTORIAL }
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            SeccionPedidoTab(
                text = "Cancelados",
                selected = selectedSection == CANCELADOS,
                modifier = Modifier.weight(1f),
                onClick = { selectedSection = CANCELADOS }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            selectedSection == CANCELADOS -> {
                PedidosEstadoVacio(
                    titulo = "No tienes pedidos cancelados",
                    descripcion = "Los pedidos que canceles aparecerán aquí.",
                    modifier = Modifier.weight(1f)
                )
            }

            pedidosFiltrados.isEmpty() -> {
                PedidosEstadoVacio(
                    titulo = if (query.isBlank()) {
                        "Todavía no tienes pedidos"
                    } else {
                        "No encontramos pedidos"
                    },
                    descripcion = if (query.isBlank()) {
                        "Cuando solicites un artículo aparecerá aquí."
                    } else {
                        "Prueba con otro nombre de producto."
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pedidosFiltrados.forEach { pedido ->
                        PedidoRow(pedido = pedido)
                    }

                    Text(
                        text = "Pedidos de demostración local; todavía sin conexión al servidor.",
                        fontSize = 11.sp,
                        color = EnverTextMuted,
                        modifier = Modifier.padding(
                            top = 4.dp,
                            bottom = 24.dp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SeccionPedidoTab(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(24.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) EnverGreen else Color.Transparent,
            contentColor = if (selected) Color.White else EnverDarkGreen
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 8.dp,
            vertical = 0.dp
        )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides
                    if (selected) Color.White else EnverDarkGreen
        ) {
            icon()
        }

        Spacer(modifier = Modifier.size(6.dp))

        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else EnverDarkGreen
        )
    }
}

@Composable
private fun PedidoRow(pedido: OrderItem) {
    Surface(
        color = EnverCardBg,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = Color(0xFFCBD5E1),
                        shape = RoundedCornerShape(10.dp)
                    )
            ) {
                pedido.imageResId?.let { resId ->
                    EnverImage(
                        source = ImageSource.Local(resId),
                        contentDescription = pedido.title,
                        //modifier = Modifier.matchParentSize()
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.size(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = pedido.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EnverTextPrimary
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Solicitado",
                    fontSize = 10.sp,
                    color = EnverTextMuted
                )
            }

            Spacer(modifier = Modifier.size(8.dp))

            Text(
                text = pedido.cost,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = EnverDarkGreen
            )
        }
    }
}

@Composable
private fun PedidosEstadoVacio(
    titulo: String,
    descripcion: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EnverCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        vertical = 32.dp,
                        horizontal = 16.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = EnverBadgeBg,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Receipt,
                        contentDescription = null,
                        tint = EnverDarkGreen,
                        modifier = Modifier
                            .padding(14.dp)
                            .size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = titulo,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EnverTextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = descripcion,
                    fontSize = 12.sp,
                    color = EnverTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
