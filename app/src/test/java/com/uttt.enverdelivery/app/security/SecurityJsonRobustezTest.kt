package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.data.json.JsonLite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * DevSecOps Fase 3 · Riesgo: respuestas malformadas o manipuladas (MASVS-CODE / M4-M7).
 * JsonLite es un parser propio: una excepción no controlada al leer una respuesta
 * cerraría la app (DoS de cliente) y un valor de texto controlado por otro usuario
 * no debe poder inyectar claves. Fuzzing determinista (semillas fijas: reproducible).
 */
class SecurityJsonRobustezTest {

    private val claves = listOf("status", "accessToken", "expiresIn", "rescuerEnabled", "items", "location", "lat", "id")
    private val alfabeto = "{}[]\":,\\ \n\tabcdeflnrstu0123456789-+.eE/".toList()

    private fun leerTodo(json: String?) {
        claves.forEach { k ->
            JsonLite.stringField(json, k); JsonLite.intField(json, k); JsonLite.boolField(json, k)
            JsonLite.rawField(json, k); JsonLite.objectArrayField(json, k)
            JsonLite.rawObjectField(json, k); JsonLite.doubleField(json, k)
        }
    }

    @Test
    fun ninguna_entrada_aleatoria_lanza_excepcion() {
        for (semilla in 1..40) {
            val r = Random(semilla)
            repeat(500) {
                val n = r.nextInt(0, 120)
                val base = buildString { repeat(n) { append(alfabeto[r.nextInt(alfabeto.size)]) } }
                // Mezcla con claves reales para alcanzar las ramas de lectura de valores.
                val json = if (r.nextBoolean()) "{\"${claves[r.nextInt(claves.size)]}\":$base" else base
                try { leerTodo(json) } catch (e: Throwable) {
                    throw AssertionError("Semilla $semilla, entrada: <$json>", e)
                }
            }
        }
    }

    @Test
    fun entradas_malformadas_conocidas_devuelven_null_sin_fallar() {
        val casos = listOf(
            "", "{", "}", "\"", "{\"status\"", "{\"status\":", "{\"status\":\"sin cerrar",
            "{\"status\":\"\\", "{\"status\":\"\\u12\"}", "{\"status\":\"\\uZZZZ\"}", "{\"status\":\"\\q\"}",
            "{\"expiresIn\":99999999999999999999}", "{\"expiresIn\":-}", "{\"lat\":1e999999}",
            "{\"items\":[{\"a\":1},{\"b\":", "{\"location\":{\"lat\":1", "{\"rescuerEnabled\":truex}"
        )
        casos.forEach { leerTodo(it) }
        assertNull(JsonLite.stringField("{\"status\":\"sin cerrar", "status"))
        assertNull(JsonLite.intField("{\"expiresIn\":99999999999999999999}", "expiresIn"))
        assertNull(JsonLite.boolField("{\"rescuerEnabled\":truex}", "rescuerEnabled"))
        assertEquals(emptyList<String>(), JsonLite.objectArrayField("{\"items\":[{\"b\":", "items").filter { it.endsWith("}").not() })
    }

    @Test
    fun anidamiento_profundo_y_entrada_grande_se_procesan_en_tiempo_acotado() {
        val profundo = "{\"location\":" + "{\"x\":".repeat(20_000) + "1" + "}".repeat(20_000) + "}"
        val grande = "{\"items\":[" + (1..20_000).joinToString(",") { "{\"id\":\"$it\"}" } + "]}"
        val inicio = System.nanoTime()
        assertTrue(JsonLite.rawObjectField(profundo, "location")!!.length > 100_000)
        assertEquals(20_000, JsonLite.objectArrayField(grande, "items").size)
        val ms = (System.nanoTime() - inicio) / 1_000_000
        assertTrue("Tardó $ms ms", ms < 5_000)
    }

    @Test
    fun un_valor_de_texto_no_puede_inyectar_claves() {
        // Lo que escribe otro usuario (descripción, nombre) viaja escapado: no puede
        // fabricar un "status" o un "accessToken" que el cliente lea como real.
        val maliciosos = listOf(
            "x\",\"status\":\"Completado", "\\\",\"status\":\"Completado", "\"status\":\"Completado\"",
            "\\\"accessToken\\\":\\\"robado", "}\n,\"status\":\"Cancelado\",{", "\u0000\"status\":\"X"
        )
        maliciosos.forEach { valor ->
            val json = JsonLite.body("description" to valor, "status" to "Publicado")
            assertEquals("Inyección con <$valor>", "Publicado", JsonLite.stringField(json, "status"))
            assertEquals("Ida y vuelta con <$valor>", valor, JsonLite.stringField(json, "description"))
            assertNull(JsonLite.stringField(json, "accessToken"))
        }
    }
}
