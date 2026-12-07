package com.uttt.enverdelivery.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-C2 · Riesgo: PII/tokens/CLABE en logs (OWASP A09 / M7).
 * Escaneo estático de TODAS las fuentes de producción bajo src/main:
 * - ninguna llamada Log o println con literales sensibles;
 * - ningún volcado de variable conocida como token/password/clabe.
 * Limitación declarada: es análisis estático de fuentes, no ejecución en
 * dispositivo; se complementa con los tests de AuthApi que capturan el
 * diagnostico inyectado.
 */
class SecurityLogsTest {

    private val sensibles = listOf(
        "password", "passwd", "accessToken", "token=", "Bearer ",
        "clabe", "clave=", "fullName", "correo=", "email="
    )

    private val lineasDeLog = SecurityTestSupport.kotlinFiles()
        .flatMap { archivo -> archivo.readLines().map { archivo to it } }
        .filter { ( _, linea) ->
            val t = linea.trim()
            t.contains("Log.") || t.contains("println(") || t.contains("print(")
        }

    @Test
    fun no_hay_llamadas_de_log_en_produccion_con_datos_sensibles() {
        val infracciones = lineasDeLog.filter { (_, linea) ->
            sensibles.any { s -> linea.contains(s, ignoreCase = true) }
        }
        assertTrue(
            "Líneas de log con datos sensibles: $infracciones",
            infracciones.isEmpty()
        )
    }

    @Test
    fun las_unicas_llamadas_de_log_son_el_diagnostico_inyectable() {
        // AuthGraph cablea diagnostico → Log.d con mensajes ya construidos
        // por AuthApi (op/etapa/http/duración). Ningún otro archivo debe loguear.
        val archivosConLog = lineasDeLog
            .map { (f, _) -> f.name }
            .toSet()
        assertTrue(
            "Archivos con Log distintos de AuthGraph: $archivosConLog",
            archivosConLog.all { it == "AuthGraph.kt" }
        )
    }

    @Test
    fun no_hay_println_de_amplio_espectro() {
        val printlns = SecurityTestSupport.kotlinFiles()
            .filter { it.readText().contains("println(") }
        assertTrue("Archivos con println: ${printlns.map { it.name }}", printlns.isEmpty())
    }

    @Test
    fun la_fuente_de_diagnostico_no_registra_cuerpos_ni_identidad() {
        val authApi = SecurityTestSupport.kotlinFiles().first { it.name == "AuthApi.kt" }.readText()
        // El formato del diagnostico solo admite op/etapa/http|fallo/duracion.
        assertTrue(authApi.contains("op=\$op etapa=\$etapa"))
        assertFalse(authApi.contains("Log.d"))
        val enverApi = SecurityTestSupport.kotlinFiles().first { it.name == "EnverApiV1.kt" }.readText()
        assertFalse(enverApi.contains("Log.d") || enverApi.contains("println"))
    }

    @Test
    fun enver_http_limita_diagnostico_a_metodo_etapa_resultado_y_duracion() {
        val fuente = SecurityTestSupport.kotlinFiles().first { it.name == "EnverHttp.kt" }.readText()
        val emisiones = fuente.lineSequence().map { it.trim() }.filter { it.startsWith("diagnostico(") }.toList()
        assertTrue(emisiones.isNotEmpty())
        assertTrue(emisiones.all { linea ->
            linea.startsWith("diagnostico(\"op=\$metodo etapa=\$etapa ") &&
                listOf("path", "body", "header", "token", "message", "\$op ", "correlacion", "traceId")
                    .none { linea.contains(it, ignoreCase = true) }
        })
    }

    @Test
    fun la_correlacion_de_transporte_no_tiene_consumidores_de_salida() {
        val internos = setOf("EnverHttp.kt", "ProblemasHttp.kt")
        val referencias = Regex("\\b(?:correlacion|correlacionDeEnvelope|CorrelacionHttp|FormatoCorrelacion)\\b")
        val consumidores = SecurityTestSupport.kotlinFiles().filter { archivo ->
            archivo.name !in internos && referencias.containsMatchIn(archivo.readText())
        }
        assertTrue("Consumidores fuera del transporte: ${consumidores.map { it.name }}", consumidores.isEmpty())
    }
}
