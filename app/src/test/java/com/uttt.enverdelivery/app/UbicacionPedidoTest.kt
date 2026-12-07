package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.UbicacionPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

// FT-12 T5.2 · Coordenadas del paso 2 → payload (guía §18–§19):
// ambas o ninguna; jamás 0,0; rangos; al menos un texto de ubicación.
class UbicacionPedidoTest {

    @Test
    fun ambas_ausentes_es_valido_y_no_se_envian() {
        assertNull(UbicacionPedido.validarCoordenadas(null, null))
        assertNull(UbicacionPedido.aPayload(null, null))
    }

    @Test
    fun par_completo_valido_se_construye() {
        assertNull(UbicacionPedido.validarCoordenadas(20.0, -99.0))
        val c = UbicacionPedido.aPayload(20.0, -99.0)
        assertNotNull(c)
        assertEquals(20.0, c!!.lat, 0.0)
        assertEquals(-99.0, c.lng, 0.0)
    }

    @Test
    fun solo_lat_o_solo_lng_es_invalido() {
        assertNotNull(UbicacionPedido.validarCoordenadas(20.0, null))
        assertNotNull(UbicacionPedido.validarCoordenadas(null, -99.0))
        assertNull(UbicacionPedido.aPayload(20.0, null))
        assertNull(UbicacionPedido.aPayload(null, -99.0))
    }

    @Test
    fun cero_cero_nunca_se_envia() {
        assertNotNull(UbicacionPedido.validarCoordenadas(0.0, 0.0))
        assertNull(UbicacionPedido.aPayload(0.0, 0.0))
    }

    @Test
    fun rangos_fuera_de_limites_se_rechazan() {
        assertNotNull(UbicacionPedido.validarCoordenadas(91.0, 0.0))
        assertNotNull(UbicacionPedido.validarCoordenadas(-91.0, 10.0))
        assertNotNull(UbicacionPedido.validarCoordenadas(10.0, 181.0))
        assertNotNull(UbicacionPedido.validarCoordenadas(10.0, -181.0))
        assertNull(UbicacionPedido.validarCoordenadas(90.0, 180.0))
        assertNull(UbicacionPedido.validarCoordenadas(-90.0, -180.0))
    }

    @Test
    fun texto_ubicacion_requiere_detail_o_label() {
        assertNotNull(UbicacionPedido.validarTextoUbicacion(null, null))
        assertNotNull(UbicacionPedido.validarTextoUbicacion("", "   "))
        assertNull(UbicacionPedido.validarTextoUbicacion("Edificio B", null))
        assertNull(UbicacionPedido.validarTextoUbicacion(null, "Campus UTTT"))
        assertNull(UbicacionPedido.validarTextoUbicacion("Detalle", "Label"))
    }
}
