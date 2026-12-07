package com.uttt.enverdelivery.app.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.uttt.enverdelivery.app.data.AuthGraph
import kotlinx.coroutines.launch
import com.uttt.enverdelivery.app.data.ResultadoAutenticacion
import com.uttt.enverdelivery.app.ui.theme.EnverBackground
import com.uttt.enverdelivery.app.ui.theme.EnverBadgeBg
import com.uttt.enverdelivery.app.ui.theme.EnverDarkGreen
import com.uttt.enverdelivery.app.ui.theme.EnverGreen
import com.uttt.enverdelivery.app.ui.theme.EnverInputBg
import com.uttt.enverdelivery.app.ui.theme.EnverTextMuted

class Country(val label: String, val emoji: String, val dialCode: String)

// Aviso de privacidad oficial del proyecto (Checkpoint 4.7): única URL permitida.
const val AVISO_PRIVACIDAD_URL = "https://enverdelivery.github.io/AvisoDePrivacidad/"

private val COUNTRIES = listOf(
    Country("México", "🇲🇽", "+52"),
    Country("Estados Unidos", "🇺🇸", "+1"),
    Country("Canadá", "🇨🇦", "+1"),
    Country("Brasil", "🇧🇷", "+55"),
    Country("Argentina", "🇦🇷", "+54"),
    Country("Colombia", "🇨🇴", "+57"),
    Country("España", "🇪🇸", "+34"),
    Country("Reino Unido", "🇬🇧", "+44"),
    Country("Alemania", "🇩🇪", "+49"),
    Country("Francia", "🇫🇷", "+33")
)

@Composable
fun RegisterScreen(
    onBackClick: () -> Unit = {},
    onSubmitClick: () -> Unit = {},
    onLoginRedirectClick: () -> Unit = {}
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    // FT-06: indicador dinámico + estado honesto del registro real.
    val nivelSeguridad = ValidacionEntrada.evaluarNivelDeSeguridad(password)
    var mensajeEstado by remember { mutableStateOf("") }
    // Bloqueo del botón mientras la solicitud está en curso.
    var cargando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val contexto = LocalContext.current
    val authRepository = remember { AuthGraph.repositorio(contexto) }

    var selectedCountry by remember { mutableStateOf(COUNTRIES.first()) }
    var countryMenuExpanded by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EnverBackground)
            .imePadding()
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Spacer(modifier = Modifier.height(16.dp))


                // --- HEADER: BOTÓN ATRÁS, PASO Y AYUDA ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color.White, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowBack,
                            contentDescription = "Regresar",
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Indicador de Paso
                    Surface(
                        color = Color(0xFFE2E8F0),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(EnverGreen, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Paso 1 de 2 · Datos Básicos",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155)
                            )
                        }
                    }

                    IconButton(
                        onClick = { /* Acción de Ayuda */ },
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color.White, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HelpOutline,
                            contentDescription = "Ayuda",
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // --- TÍTULO Y SUBTÍTULO ---
                Text(
                    text = "Registro de Estudiante",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tu cuenta te permite solicitar pedidos\ninmediatamente dentro del campus.",
                    fontSize = 12.sp,
                    color = EnverTextMuted,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // --- CAMPO 1: NOMBRE COMPLETO ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = EnverGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Nombre completo",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = fullName,
                    // Límite de interfaz: máximo 50 caracteres (requisito UI del registro;
                    // pendiente de confirmación contractual del backend).
                    onValueChange = { if (it.length <= 50) fullName = it },
                    placeholder = { Text("ej. Mateo Alarcón", color = Color(0xFF94A3B8), fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Badge,
                            contentDescription = null,
                            tint = EnverTextMuted
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF0F172A),
                        unfocusedTextColor = Color(0xFF0F172A),
                        cursorColor = EnverGreen,
                        focusedContainerColor = EnverInputBg,
                        unfocusedContainerColor = EnverInputBg,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // --- CAMPO 2: CORREO INSTITUCIONAL ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = EnverGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Correo institucional",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    // Límite de interfaz: el PREFIJO (parte antes de @) máximo 20
                    // caracteres; lo que va después de @ no se restringe. Ej.
                    // "usuario123@uttt.edu.mx" (10 antes de @) es válido.
                    onValueChange = {
                        val arroba = it.indexOf('@')
                        if (arroba == -1 || arroba <= 20) email = it
                    },
                    placeholder = { Text("ej. mateo.alarcon@uttt.edu.mx", color = Color(0xFF94A3B8), fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = null,
                            tint = EnverTextMuted
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF0F172A),
                        unfocusedTextColor = Color(0xFF0F172A),
                        cursorColor = EnverGreen,
                        focusedContainerColor = EnverInputBg,
                        unfocusedContainerColor = EnverInputBg,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // --- CAMPO 3: WHATSAPP / TELÉFONO MÓVIL ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            tint = EnverGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "WhatsApp / Teléfono móvil (obligatorio)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B)
                        )
                    }
                    Text(
                        text = "Avisos de entrega",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFD97706) // Tono ámbar/dorado de la imagen
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Selector de país con menú desplegable
                    Box {
                        Surface(
                            color = EnverInputBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .width(85.dp)
                                .height(56.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable { countryMenuExpanded = true }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(text = selectedCountry.emoji, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = selectedCountry.dialCode, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                                Text(text = " ▾", fontSize = 10.sp, color = EnverTextMuted)
                            }
                        }
                        DropdownMenu(
                            expanded = countryMenuExpanded,
                            onDismissRequest = { countryMenuExpanded = false }
                        ) {
                            COUNTRIES.forEach { country ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = country.emoji, fontSize = 16.sp)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${country.dialCode} ${country.label}",
                                                fontSize = 13.sp,
                                                color = Color(0xFF1E293B)
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedCountry = country
                                        countryMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = phone,
                        // Límite de interfaz: exactamente 10 dígitos numéricos;
                        // se descartan letras/símbolos y se corta al llegar a 10.
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10) },
                        placeholder = { Text("55 1234 5678", color = Color(0xFF94A3B8), fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = EnverTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            cursorColor = EnverGreen,
                            focusedContainerColor = EnverInputBg,
                            unfocusedContainerColor = EnverInputBg,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // --- CAMPO 4: CONTRASEÑA SEGURA ---
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = EnverGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Contraseña segura",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF1E293B)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("🔑 Mínimo 12 caracteres", color = Color(0xFF94A3B8), fontSize = 13.sp) },
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = EnverTextMuted
                            )
                        }
                    },
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF0F172A),
                        unfocusedTextColor = Color(0xFF0F172A),
                        cursorColor = EnverGreen,
                        focusedContainerColor = EnverInputBg,
                        unfocusedContainerColor = EnverInputBg,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Medidor de seguridad de contraseña (4 barritas, dinámico FT-06)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Nivel de seguridad", fontSize = 10.sp, color = EnverTextMuted, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = ValidacionEntrada.etiquetaDeNivel(nivelSeguridad),
                        fontSize = 10.sp,
                        color = if (nivelSeguridad >= 3) EnverDarkGreen else Color(0xFFD97706),
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(4) { barra ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .background(
                                    if (barra < nivelSeguridad) EnverGreen else Color(0xFFE2E8F0),
                                    RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // --- CHECKBOX DE TÉRMINOS Y CONDICIONES ---
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = termsAccepted,
                        onCheckedChange = { termsAccepted = it },
                        colors = CheckboxDefaults.colors(checkedColor = EnverGreen),
                        modifier = Modifier.size(20.dp).padding(end = 4.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Acepto los Términos y Condiciones y el Código de Honor de convivencia y auxilio estudiantil en el campus.",
                            fontSize = 11.sp,
                            color = Color(0xFF334155),
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        // FT-06: sólo ABRE el aviso en el navegador (consultar);
                        // la aceptación es la casilla, no la lectura de la página.
                        Text(
                            text = "🌐 Consultar Aviso de Privacidad Estudiantil",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EnverDarkGreen,
                            modifier = Modifier.clickable {
                                val intento = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    AVISO_PRIVACIDAD_URL.toUri()
                                )
                                contexto.startActivity(
                                    android.content.Intent.createChooser(
                                        intento,
                                        "Abrir Aviso de Privacidad"
                                    )
                                )
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- BOTÓN PRINCIPAL Y FOOTER INFERIOR ---
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (cargando) return@Button
                        mensajeEstado = when {
                            !ValidacionEntrada.noVacio(fullName) ->
                                "Escribe tu nombre completo."
                            com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(fullName) != null ->
                                com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.MENSAJE
                            !ValidacionEntrada.esEmailValido(email) ->
                                "Escribe un correo electrónico válido."
                            !ValidacionEntrada.esEmailInstitucional(email) ->
                                "El correo debe terminar en @uttt.edu.mx."
                            // Teléfono OBLIGATORIO (decisión de producto de Android; el
                            // backend lo admite como opcional, pero el alta de repartidor lo exige).
                            phone.isBlank() ->
                                "El teléfono es obligatorio para crear tu cuenta."
                            !ValidacionEntrada.esTelefonoValido(phone) ->
                                "Escribe un teléfono de 10 dígitos."
                            !ValidacionEntrada.esPasswordSegura(password) ->
                                "La contraseña debe tener al menos 12 caracteres."
                            !termsAccepted ->
                                "Debes aceptar el Aviso de Privacidad y los Términos para crear tu cuenta."
                            else -> ""
                        }
                        if (mensajeEstado.isEmpty()) {
                            // Registro real contra POST /api/v1/auth/register.
                            // El teléfono ya se validó arriba y se envía en E.164.
                            cargando = true
                            scope.launch {
                                val resultado = authRepository.registrarCuenta(
                                    fullName.trim(),
                                    email.trim(),
                                    password,
                                    telefono = phone.trim()
                                )
                                cargando = false
                                if (resultado is ResultadoAutenticacion.Error) {
                                    mensajeEstado = resultado.mensaje
                                } else {
                                    mensajeEstado = ""
                                    onSubmitClick()
                                }
                            }
                        }
                    },
                    enabled = !cargando,
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EnverGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (cargando) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (cargando) "Creando tu cuenta…" else "Crear mi Cuenta Universitaria",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Mensaje de estado honesto (validación local / error del servidor)
                if (mensajeEstado.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = mensajeEstado,
                        fontSize = 11.sp,
                        color = Color(0xFFDC2626),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "¿Ya tienes tu cuenta ENVER activa? ",
                        fontSize = 12.sp,
                        color = EnverTextMuted
                    )
                    TextButton(
                        onClick = onLoginRedirectClick,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = "Inicia Sesión",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = EnverDarkGreen
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun RegisterScreenPreview() {
    RegisterScreen()
}
