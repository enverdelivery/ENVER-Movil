package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista
import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.ReglaRepartidor
import com.uttt.enverdelivery.app.data.rescuer.ReglasAlta
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import com.uttt.enverdelivery.app.ui.screens.rescuer.estadoTrasAltaConfirmada
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Texto visible y texto consentido salen de la misma fuente. No ejecuta la interfaz. */
class ReglasCoherenciaTest {
    @Test
    fun el_texto_consentido_contiene_todo_lo_que_dibuja_el_paso_1() {
        val texto = ReglasAlta.conVersion("fixture-v1")!!.texto
        val visibles = listOf(RescuerReglas.TITULO, RescuerReglas.INTRO, RescuerReglas.TEXTO_ACEPTACION) +
            ReglaRepartidor.entries.flatMap { listOf(it.titulo, it.descripcion, it.etiqueta) }
        assertTrue(visibles.all { it in texto })
        assertEquals(3, ReglaRepartidor.entries.size)
    }

    @Test
    fun la_pantalla_dibuja_la_fuente_unica_sin_copias_ni_texto_alternativo() {
        val pantalla = fuente("ui/screens/rescuer/RescuerRulesScreen.kt")
        for (referencia in listOf(
            "ReglaRepartidor.entries.forEach", "title = regla.titulo", "subtitle = regla.descripcion",
            "badgeText = regla.etiqueta", "text = RescuerReglas.TITULO", "text = RescuerReglas.INTRO",
            "text = RescuerReglas.TEXTO_ACEPTACION"
        )) assertTrue(referencia, referencia in pantalla)
        assertFalse("textoReglas" in pantalla)
        val literales = ReglaRepartidor.entries.flatMap { listOf(it.titulo, it.descripcion, it.etiqueta) } +
            RescuerReglas.INTRO + RescuerReglas.TEXTO_ACEPTACION
        assertTrue(literales.none { "\"$it\"" in pantalla })
    }

    @Test
    fun los_recursos_solo_declaran_la_version_y_no_copian_las_reglas() {
        val valores = File(SecurityTestSupport.srcMain, "res/values").listFiles()!!.map { it.readText() }
        assertTrue(valores.none { "enver_rescuer_rules_text" in it })
        assertTrue(valores.none { xml -> ReglaRepartidor.entries.any { it.descripcion in xml } })
        val version = Regex("name=\"enver_rescuer_rules_version\"[^>]*>([^<]*)</string>")
            .findAll(valores.joinToString("\n")).single().groupValues[1]
        // Vacía mientras D2 siga abierta; si se configura debe cumplir el contrato.
        assertTrue(version.isEmpty() || UsersApi.versionAltaValida(version))
    }

    @Test
    fun la_version_de_dev_vive_solo_en_depuracion_y_release_queda_vacia() {
        val main = File(SecurityTestSupport.srcMain, "res/values/rescuer_rules.xml").readText()
        val patron = Regex("name=\"enver_rescuer_rules_version\"[^>]*>([^<]*)</string>")
        assertEquals("", patron.find(main)!!.groupValues[1])
        assertFalse(File(SecurityTestSupport.srcMain.parentFile, "release/res/values/rescuer_rules.xml").exists())
        val debug = File(SecurityTestSupport.srcMain.parentFile, "debug/res/values/rescuer_rules.xml")
        if (debug.exists()) {
            val version = patron.findAll(debug.readText()).single().groupValues[1]
            assertTrue(UsersApi.versionAltaValida(version))
            assertNotNull(ReglasAlta.conVersion(version))
        }
    }

    @Test
    fun sin_version_valida_no_hay_par_y_el_numero_local_no_se_usa() {
        for (version in listOf(null, "", " ", "-v1", "v 1", "a".repeat(65))) assertNull(ReglasAlta.conVersion(version))
        assertFalse("RescuerReglas.VERSION" in fuente("data/AuthGraph.kt"))
        assertFalse("VERSION" in fuente("data/rescuer/ReglasAlta.kt"))
    }

    @Test
    fun cambiar_las_reglas_obliga_a_reconfirmar_su_version() {
        val huella = MessageDigest.getInstance("SHA-256")
            .digest(RescuerReglas.textoConsentido.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "Cambió el texto de las reglas: confirma con Producto y Backend la rulesVersion antes de actualizar la huella.",
            "40e3d20dae51b68d13cc673cd4cc0d96a46c934320cbe5f7a9066eff7b86b581",
            huella
        )
    }

    @Test
    fun perfil_no_presenta_el_numero_local_como_oficial_ni_promete_reaceptar() {
        val perfil = fuente("ui/screens/perfil/PerfilScreen.kt")
        assertFalse("RescuerReglas.VERSION" in perfil)
        assertFalse("Versión vigente del catálogo" in perfil)
        assertFalse("volverás a aceptar" in perfil)
        assertTrue("no una constancia del servidor" in perfil)
    }

    @Test
    fun los_flujos_del_solicitante_no_dependen_del_alta_local_ni_cambian_el_rol() {
        val base = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/ui/screens")
        val solicitante = listOf("home", "createorder", "pedido", "pedidos")
            .flatMap { File(base, it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
        assertTrue(solicitante.isNotEmpty())
        assertTrue(solicitante.none { f ->
            val codigo = f.readText()
            listOf("EstadoPerfilRepartidor", "rescuerStore", "estado.activado").any { it in codigo }
        })
        // El alta no llama al selector de modo del backend.
        assertTrue(SecurityTestSupport.kotlinFiles().none { ".activarRol(" in it.readText() })
    }

    @Test
    fun el_aviso_tras_publicar_no_se_activa_solo_con_la_marca_local_de_guardia() {
        val scaffold = fuente("ui/components/navigation/MainScaffold.kt")
        assertTrue("altaRescatista?.guardiaConfirmada(marcaGuardia) == true" in scaffold)
    }

    @Test
    fun el_alta_tiene_un_unico_camino_de_envio() {
        val fuentes = SecurityTestSupport.kotlinFiles().map { it.name to it.readText() }
        val envios = fuentes.flatMap { (nombre, codigo) ->
            Regex("""\.(post|put|patch)\([^)]*RESCUER_ENROLLMENT_PATH""").findAll(codigo).map { nombre }.toList()
        }
        assertEquals(listOf("UsersApi.kt"), envios)
        assertEquals(listOf("AltaRescatista.kt"), fuentes
            .filter { (nombre, codigo) -> nombre != "UsersApi.kt" && "enviarAlta" in codigo }.map { it.first })
        assertTrue(fuentes.none { "fun inscribirRescatista" in it.second })
    }

    @Test
    fun solo_un_envio_confirmado_registra_version_y_fecha_aceptadas() {
        val sinEnvio = estadoTrasAltaConfirmada(EstadoPerfilRepartidor(), false, null, null)
        assertTrue(sinEnvio.activado)
        assertNull(sinEnvio.versionReglasAceptada)
        assertNull(sinEnvio.reglasAceptadasEnMillis)
        val conEnvio = estadoTrasAltaConfirmada(
            EstadoPerfilRepartidor(), true, null, AltaRescatista.AceptacionEnviada("fixture-v1", 1_234L)
        )
        assertEquals("fixture-v1", conEnvio.versionReglasAceptada)
        assertEquals(1_234L, conEnvio.reglasAceptadasEnMillis)
        assertTrue(conEnvio.enGuardia)
        // Una confirmación posterior sin envío no borra lo registrado.
        assertEquals(conEnvio, estadoTrasAltaConfirmada(conEnvio, false, null, null))
    }

    private fun fuente(ruta: String) =
        File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$ruta").readText()
}
