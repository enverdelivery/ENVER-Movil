package com.uttt.enverdelivery.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * DevSecOps Fase 2 · Riesgo: componentes Android exportados (MASVS-PLATFORM / M1).
 * Control compensatorio de la exclusión de la regla Semgrep `exported_activity` en CI:
 * la ÚNICA actividad exportada debe ser el LAUNCHER (MainActivity); servicios,
 * proveedores y receptores no se exportan. Analiza el XML del Manifest (no busca texto).
 */
class SecurityExportadosTest {

    private val android = "http://schemas.android.com/apk/res/android"

    private val manifest: Element by lazy {
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // Endurecimiento del parser (XXE): sin DTD ni entidades externas.
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        f.newDocumentBuilder()
            .parse(File(SecurityTestSupport.srcMain, "AndroidManifest.xml"))
            .documentElement
    }

    private fun componentes(tag: String): List<Element> {
        val nodos = manifest.getElementsByTagName(tag)
        return (0 until nodos.length).map { nodos.item(it) as Element }
    }

    private fun Element.attr(nombre: String): String = getAttributeNS(android, nombre)

    private fun Element.tieneLauncher(): Boolean {
        val categorias = getElementsByTagName("category")
        return (0 until categorias.length).any {
            (categorias.item(it) as Element).attr("name") == "android.intent.category.LAUNCHER"
        }
    }

    @Test
    fun solo_la_actividad_launcher_esta_exportada() {
        val exportadas = componentes("activity").filter { it.attr("exported") == "true" }
        assertEquals(listOf(".MainActivity"), exportadas.map { it.attr("name") })
        assertTrue("La actividad exportada debe ser el LAUNCHER", exportadas.single().tieneLauncher())
    }

    @Test
    fun toda_actividad_declara_exported_explicitamente() {
        // Android 12+ exige el atributo si hay intent-filter; se exige siempre
        // para que nadie herede un valor implícito.
        componentes("activity").forEach {
            assertTrue("Sin android:exported: ${it.attr("name")}", it.hasAttributeNS(android, "exported"))
        }
    }

    @Test
    fun servicios_proveedores_y_receptores_no_estan_exportados() {
        val expuestos = (componentes("service") + componentes("provider") + componentes("receiver"))
            .filter { it.attr("exported") != "false" }
            .map { it.attr("name") }
        assertTrue("Componentes exportados o sin declarar: $expuestos", expuestos.isEmpty())
    }

    @Test
    fun file_provider_solo_comparte_la_cache_de_fotos_del_pedido() {
        val rutas = SecurityTestSupport.xmlFile("file_paths.xml").readText()
        assertTrue(rutas.contains("<cache-path") && rutas.contains("path=\"order_photos/\""))
        listOf("<root-path", "<external-path", "<files-path", "path=\".\"", "path=\"/\"").forEach {
            assertTrue("FileProvider comparte una ruta amplia: $it", !rutas.contains(it))
        }
    }

    @Test
    fun la_app_no_es_depurable_por_manifest_y_no_permite_trafico_en_claro() {
        val app = componentes("application").single()
        assertTrue("android:debuggable no debe fijarse en el Manifest", !app.hasAttributeNS(android, "debuggable"))
        assertTrue(app.attr("usesCleartextTraffic") != "true")
        assertEquals("@xml/network_security_config", app.attr("networkSecurityConfig"))
    }
}
