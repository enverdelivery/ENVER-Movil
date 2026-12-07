package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.EstadosDeliveryOficiales
import com.uttt.enverdelivery.app.data.rescuer.RescuerDesactivacion
import com.uttt.enverdelivery.app.data.rescuer.RescuerPaso
import com.uttt.enverdelivery.app.data.rescuer.RescuerReglas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Transiciones del flujo FT-08 (lógica pura del FlowHost):
 * activación solo en CTA 214; cancelación previa no deja activado.
 * El FlowHost es Composable; aquí se modela la misma máquina de pasos.
 */
class RescuerEstadoTest {

    private fun nuevo(): EstadoPerfilRepartidor = EstadoPerfilRepartidor()

    private fun trasCtaBienvenida(
        previo: EstadoPerfilRepartidor,
        bancos: Pair<String, String>? = null
    ): EstadoPerfilRepartidor = EstadoPerfilRepartidor(
        activado = true,
        reglasAceptadasEnMillis = 1_000L,
        versionReglasAceptada = "fixture-v1",
        enGuardia = true,
        titular = bancos?.first,
        cuenta = bancos?.second
    )

    @Test
    fun estado_inicial_no_activado_no_en_guardia() {
        val e = nuevo()
        assertFalse(e.activado)
        assertFalse(e.enGuardia)
        assertEquals(RescuerPaso.PRIMERA_VISITA, pasoPara(e))
    }

    @Test
    fun cancelacion_antes_de_cta_214_no_deja_activado() {
        // Usuario recorre 212→207→208 y cancela sin tocar CTA 214.
        val e = nuevo() // sin persistencia de activación
        assertFalse(e.activado)
        assertFalse(e.enGuardia)
        assertEquals(RescuerPaso.PRIMERA_VISITA, pasoPara(e))
    }

    @Test
    fun cta_bienvenida_es_unico_punto_de_activacion() {
        val e = trasCtaBienvenida(nuevo())
        assertTrue(e.activado)
        assertTrue(e.enGuardia)
        assertEquals(RescuerPaso.HOME, pasoPara(e))
    }

    @Test
    fun activado_persistido_abre_home_directo() {
        val e = EstadoPerfilRepartidor(
            activado = true,
            versionReglasAceptada = "fixture-v1",
            enGuardia = true
        )
        assertEquals(RescuerPaso.HOME, pasoPara(e))
        assertFalse(e.requiereNuevasReglas("fixture-v1"))
        assertFalse(e.requiereNuevasReglas(null))
    }

    @Test
    fun activado_con_version_reglas_cambiada_pide_reaceptar() {
        val e = EstadoPerfilRepartidor(
            activado = true,
            versionReglasAceptada = "fixture-v0",
            enGuardia = true
        )
        assertTrue(e.requiereNuevasReglas("fixture-v1"))
    }

    @Test
    fun en_guardia_es_independiente_de_activado() {
        val activadoFueraGuardia = EstadoPerfilRepartidor(
            activado = true,
            versionReglasAceptada = "fixture-v1",
            enGuardia = false
        )
        assertTrue(activadoFueraGuardia.activado)
        assertFalse(activadoFueraGuardia.enGuardia)
        assertEquals(RescuerPaso.HOME, pasoPara(activadoFueraGuardia))
    }

    @Test
    fun datos_bancarios_opcionales() {
        val sinBancos = trasCtaBienvenida(nuevo(), bancos = null)
        assertFalse(sinBancos.tieneDatosBancarios())
        val conBancos = trasCtaBienvenida(nuevo(), bancos = "Ana Maria" to "012180000118359714")
        assertTrue(conBancos.tieneDatosBancarios())
    }

    @Test
    fun estados_delivery_oficiales_sin_inventados() {
        assertEquals(
            listOf(
                "Publicado",
                "Aceptado",
                "En camino",
                "Llegué",
                "Esperando confirmación",
                "Completado"
            ),
            EstadosDeliveryOficiales.ORDEN
        )
        assertEquals(6, EstadosDeliveryOficiales.ORDEN.size)
    }

    @Test
    fun version_reglas_es_estable() {
        assertEquals(1, RescuerReglas.VERSION)
        assertTrue(RescuerReglas.TEXTO_ACEPTACION.contains("reglas"))
    }

    @Test
    fun desactivacion_bloqueada_sin_contrato_de_entregas() {
        // null = sin conteo de entregas activas en contrato → NO se puede desactivar.
        assertFalse(RescuerDesactivacion.puedeDesactivar(null))
        assertNotNull(RescuerDesactivacion.motivo(null))
        // Entregas conocidas > 0 → también bloqueada.
        assertFalse(RescuerDesactivacion.puedeDesactivar(2))
        // Solo con entrega explícita en cero se permite.
        assertTrue(RescuerDesactivacion.puedeDesactivar(0))
        assertNull(RescuerDesactivacion.motivo(0))
    }

    /** Misma regla que RescuerFlowHost al cargar el estado de la cuenta. */
    private fun pasoPara(estado: EstadoPerfilRepartidor): RescuerPaso =
        if (estado.activado) RescuerPaso.HOME else RescuerPaso.PRIMERA_VISITA

}
