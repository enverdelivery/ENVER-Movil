package com.uttt.enverdelivery.app.ui.screens.usuario

import com.uttt.enverdelivery.app.data.session.Identidad

// Valores de presentación derivados de la IDENTIDAD REAL del usuario (registro)
// o de estados iniciales honestos. Sin datos ficticios: si no hay identidad se
// usan placeholders neutros, nunca nombres/correos inventados. Puro (sin
// Compose ni Android) para poder probarse en el JVM.
object UsuarioUi {

    // Saludo del Home: primer nombre solamente ("Aleks Andrew Garcia Granados"
    // → "¡Hola, Aleks! 👋"); sin nombre → saludo genérico.
    fun saludo(nombreCompleto: String?): String {
        val primero = nombreCompleto
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            ?.takeIf { it.isNotEmpty() }
        return if (primero == null) "¡Hola! 👋" else "¡Hola, $primero! 👋"
    }

    // Iniciales para el avatar: primera letra del primer y último token
    // ("Aleks Andrew Garcia Granados" → "AG"); sin nombre → cadena vacía.
    fun iniciales(nombreCompleto: String?): String {
        val tokens = nombreCompleto
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }
            ?: return ""
        return when {
            tokens.isEmpty() -> ""
            tokens.size >= 2 ->
                "${tokens.first()[0].uppercaseChar()}${tokens.last()[0].uppercaseChar()}"
            else -> tokens.first()[0].uppercaseChar().toString()
        }
    }

    // Nombre completo del perfil; placeholder neutro si no hay identidad.
    fun nombre(identidad: Identidad?): String =
        identidad?.fullName?.trim()?.takeIf { it.isNotEmpty() }
            ?: ValoresPerfil.NOMBRE_POR_DEFECTO

    // Nombre en la bienvenida tras el registro: el fullName recién guardado;
    // sin identidad (o vacía) → rótulo neutro, nunca el de otra cuenta.
    fun nombreBienvenida(identidad: Identidad?): String =
        identidad?.fullName?.trim()?.takeIf { it.isNotEmpty() }
            ?: ValoresPerfil.NOMBRE_BIENVENIDA

    // Correo completo del perfil; estado vacío honesto si no hay identidad.
    fun correo(identidad: Identidad?): String =
        identidad?.email?.trim()?.takeIf { it.isNotEmpty() }
            ?: ValoresPerfil.CORREO_NO_DISPONIBLE

    // Dominio del correo como comunidad ("@uttt.edu.mx"); si no hay correo,
    // el dominio institucional de la plataforma (no es dato de usuario).
    fun comunidad(identidad: Identidad?): String {
        val correo = identidad?.email?.trim().orEmpty()
        return if (correo.contains('@') && correo.substringAfterLast('@').isNotEmpty()) {
            "@${correo.substringAfterLast('@')}"
        } else {
            ValoresPerfil.COMUNIDAD_POR_DEFECTO
        }
    }
}

// Valores iniciales del perfil para una cuenta nueva (sin registros reales):
// estadísticas en cero y datos de la plataforma aprobados en la tarea. El
// objetivo es que NUNCA aparezcan cifras ficticias como si fueran del usuario.
object ValoresPerfil {
    const val NOMBRE_POR_DEFECTO = "Tu Nombre"
    const val NOMBRE_BIENVENIDA = "Nuevo usuario"
    const val CORREO_NO_DISPONIBLE = "Correo no disponible"
    const val COMUNIDAD_POR_DEFECTO = "@uttt.edu.mx"

    // Nivel inicial del rescatista (chip del perfil y badge del Home conservan
    // su puntuación original: "·" y "-").
    const val NIVEL = "Nivel 1 · Rescatista"
    const val NIVEL_HOME = "Nivel 1 - Rescatista"

    const val CAMPUS = "Campus Central Tula-Tepeji"

    const val REPUTACION = "0 / 5.0"
    const val VALORACIONES = "0 valoraciones de alumnos"
    const val ENTREGAS = "0"
    const val ENTREGAS_VACIO = "Aún sin entregas"
    const val FAVORES = "0 favores"
    const val FAVORES_SUBTITULO = "Aún sin favores registrados"
    const val RESCATES = "0"
    const val RESCATES_OBTENIDOS = "0 obtenidas"

    // Contador de pedidos activos del Home (sin registros reales → cero).
    const val PEDIDOS_ACTIVOS = "0 activos"

    // Datos de cuenta que el backend todavía no expone: estado vacío honesto en
    // lugar de valores inventados (teléfono/CLABE) y aviso de función no
    // disponible (opciones de cuenta y rol de repartidor).
    const val TELEFONO_NO_DISPONIBLE = "Sin teléfono registrado"
    const val PAGO_NO_DISPONIBLE = "Sin método de pago registrado"
    const val PROXIMAMENTE = "Próximamente"
}
