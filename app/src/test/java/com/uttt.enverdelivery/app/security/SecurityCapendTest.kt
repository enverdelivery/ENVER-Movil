package com.uttt.enverdelivery.app.security

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-12 T1.5 · Whitelist de rutas de la guía de integración backend.
 * Escaneo estático de src/main: toda ruta literal /api/v1/... debe caer
 * bajo un prefijo de los endpoints aprobados por la guía (auth, users/me
 * con perfil/roles/rescuer, orders con detalle/mine/transiciones/delivery,
 * media/presign y ratings). Una ruta fuera de la guía (endpoint inventado
 * o CAPEND no aprobado) hace fallar la prueba y exige revisión humana.
 * Reemplaza la lista CAPEND de FT-09: esas rutas ya son parte del
 * contrato aprobado por la misión FT-12.
 */
class SecurityCapendTest {

    private val prefijosAprobados = listOf(
        "/api/v1/auth",
        "/api/v1/users/me",
        "/api/v1/orders",
        "/api/v1/media",
        "/api/v1/media/presign",
        "/api/v1/ratings"
    )

    // Sin punto en la clase: evita capturar la puntuación final de un
    // comentario (p. ej. "... POST /api/v1/orders.").
    private val rutaLiteral = Regex("/api/v1/[A-Za-z0-9_/{}-]*")

    @Test
    fun toda_ruta_en_produccion_pertenece_a_la_guia() {
        val infracciones = mutableListOf<String>()
        for (archivo in SecurityTestSupport.kotlinFiles()) {
            val texto = archivo.readText()
            for (ruta in rutaLiteral.findAll(texto).map { it.value }) {
                val aprobada =
                    prefijosAprobados.any { ruta == it || ruta.startsWith("$it/") }
                if (!aprobada) infracciones.add("${archivo.name}: $ruta")
            }
        }
        assertTrue(
            "Rutas fuera de la guía en src/main: $infracciones",
            infracciones.isEmpty()
        )
    }

    @Test
    fun el_repo_api_del_repartidor_no_tiene_rutas_de_red() {
        val fuente = SecurityTestSupport.kotlinFiles()
            .first { it.name == "RescuerRepository.kt" }
            .readText()
        assertTrue(!fuente.contains("URL("))
        assertTrue(!fuente.contains("HttpURLConnection"))
        assertTrue(fuente.contains("SinContrato"))
    }
}
