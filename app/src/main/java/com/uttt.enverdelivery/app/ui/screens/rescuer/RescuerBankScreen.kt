package com.uttt.enverdelivery.app.ui.screens.rescuer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uttt.enverdelivery.app.data.rescuer.ValidacionBancaria
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverCardBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

private val TextDark = Color(0xFF0F172A)
private val TextGray = EnverTextMuted
private val SoftLilac = Color(0xFFF2F3FF)

/**
 * Frame208 — datos bancarios OPCIONALES (PASO 2 DE 2).
 * «Completar» solo con ambos campos válidos; «Omitir por ahora» avanza igual.
 * Ambas rutas llaman a callbacks distintos (corrige los callbacks muertos del frame).
 */
@Composable
fun RescuerBankScreen(
    onAtras: () -> Unit,
    onCompletar: (titular: String, cuenta: String) -> Unit,
    onOmitir: () -> Unit,
    mensajeError: String? = null,
    modifier: Modifier = Modifier,
    titularInicial: String = "",
    clabeInicial: String = "",
    onBorrador: (titular: String, cuenta: String) -> Unit = { _, _ -> }
) {
    var titular by remember { mutableStateOf(titularInicial) }
    var clabe by remember { mutableStateOf(clabeInicial) }
    var titularTocado by remember { mutableStateOf(false) }
    var clabeTocada by remember { mutableStateOf(false) }

    val errorTitular = ValidacionBancaria.errorNombre(titular)
    val errorClabe = ValidacionBancaria.errorClabe(clabe)
    val tipoCuenta = ValidacionBancaria.tipoDeCuenta(clabe)
    val mostrarErrorClabe = errorClabe != null && (clabe.isNotEmpty() || clabeTocada)
    val pistaCuenta = tipoCuenta ?: ""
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
            Text(text = "Atrás", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
        }

        if (!mensajeError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = mensajeError,
                fontSize = 12.sp,
                color = TextDark,
                modifier = Modifier.fillMaxWidth()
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
                Text(text = "PASO 2 DE 2", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = EnverGreen)
                Text(text = "Registro de repartidor", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = TextGray)
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { 1f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EnverGreen,
                trackColor = Color(0xFFE5E7EB),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Surface(color = Color(0xFF6FFBBE), shape = RoundedCornerShape(12.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = EnverDarkGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "CÓDIGO DE HONOR · CAMPUS UTTT", color = EnverDarkGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "Método de cobro", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Puedes incluir tus datos bancarios para facilitar el proceso de pago. Son opcionales.",
            fontSize = 13.sp,
            color = TextGray
        )

        Spacer(modifier = Modifier.height(16.dp))
        androidx.compose.material3.Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = EnverCardBg)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = "Nombre del titular", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = titular,
                    onValueChange = {
                        titular = ValidacionBancaria.limpiarNombre(it)
                        onBorrador(titular, clabe)
                    },
                    isError = titularTocado && errorTitular != null,
                    supportingText = {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (titularTocado && errorTitular != null) errorTitular else "",
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${titular.length}/${ValidacionBancaria.NOMBRE_MAX}",
                                fontSize = 11.sp,
                                color = TextGray
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    placeholder = {
                        Text(text = "el nombre tal cual sale en la tarjeta", fontSize = 13.sp, color = Color.Gray)
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = TextGray, modifier = Modifier.size(20.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (!it.isFocused && titular.isNotEmpty()) titularTocado = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF8F9FC),
                        unfocusedContainerColor = Color(0xFFF8F9FC),
                        errorContainerColor = Color(0xFFF8F9FC),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Clabe bancaria", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = clabe,
                    onValueChange = {
                        clabe = ValidacionBancaria.limpiarClabe(it)
                        onBorrador(titular, clabe)
                    },
                    isError = mostrarErrorClabe,
                    supportingText = {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = when {
                                    mostrarErrorClabe -> errorClabe ?: ""
                                    errorClabe == null && clabe.isNotEmpty() -> "✓ Válido · $pistaCuenta"
                                    else -> ""
                                },
                                fontSize = 11.sp,
                                color = if (mostrarErrorClabe) Color.Unspecified else EnverGreen,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${clabe.length}/${ValidacionBancaria.CLABE_LONGITUD}",
                                fontSize = 11.sp,
                                color = TextGray
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    placeholder = {
                        Text(text = "El número debe de tener 10, 16 o 18 dígitos", fontSize = 12.sp, color = Color.Gray)
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = TextGray, modifier = Modifier.size(20.dp))
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (!it.isFocused && clabe.isNotEmpty()) clabeTocada = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF8F9FC),
                        unfocusedContainerColor = Color(0xFFF8F9FC),
                        errorContainerColor = Color(0xFFF8F9FC),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        titularTocado = true
                        clabeTocada = true
                        if (errorTitular == null && errorClabe == null) {
                            onCompletar(titular.trim(), clabe)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EnverGreen)
                ) {
                    Text(
                        text = "Completar tu perfil de repartidor",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOmitir,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = "Omitir por ahora", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Nunca solicitaremos NIP, CVV ni contraseña bancaria.",
            fontSize = 11.sp,
            color = TextGray,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}
