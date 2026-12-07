package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoRemotoMapper
import com.uttt.enverdelivery.app.data.ubicacion.EtiquetaUbicacion
import com.uttt.enverdelivery.app.data.ubicacion.GeocodificadorInverso
import com.uttt.enverdelivery.app.data.ubicacion.PosicionMedida
import com.uttt.enverdelivery.app.data.ubicacion.SeguimientoUbicacion
import com.uttt.enverdelivery.app.data.ubicacion.VigenciaUbicacion
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SeguimientoUbicacionTest {
    private fun fuente(ruta: String) =
        File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$ruta").readText()

    @Test
    fun las_coordenadas_solas_no_cuentan_como_lugar_legible() {
        assertTrue(EtiquetaUbicacion.esSoloCoordenadas("Lat 20.1234 · Lng -99.5678"))
        assertTrue(EtiquetaUbicacion.esSoloCoordenadas("20.1234, -99.5678"))
        assertFalse(EtiquetaUbicacion.esSoloCoordenadas("Calle Corregidora"))
        assertFalse(EtiquetaUbicacion.esSoloCoordenadas("Edificio 4, salón 12"))
        assertFalse(EtiquetaUbicacion.esSoloCoordenadas(null))
        assertEquals("Lat 20.1234 · Lng -99.5678", EtiquetaUbicacion.coordenadas(20.12341, -99.56781))
    }

    @Test
    fun el_texto_principal_prefiere_direccion_resuelta_y_nunca_coordenadas() {
        assertEquals("Calle Corregidora", EtiquetaUbicacion.principal("Lat 20.1 · Lng -99.5", null, "Calle Corregidora"))
        assertEquals("Biblioteca", EtiquetaUbicacion.principal("Biblioteca", "Salón 3", null))
        assertEquals("Salón 3", EtiquetaUbicacion.principal("Lat 20.1 · Lng -99.5", "Salón 3", null))
        assertNull(EtiquetaUbicacion.principal("Lat 20.1 · Lng -99.5", null, null))
        assertEquals("Salón 3", EtiquetaUbicacion.secundaria("Biblioteca", "Salón 3"))
        assertNull(EtiquetaUbicacion.secundaria("Biblioteca", "biblioteca"))
        assertNull(EtiquetaUbicacion.secundaria("Biblioteca", "20.1, -99.5"))
    }

    @Test
    fun coordenadas_validas_descarta_nulos_cero_y_fuera_de_rango() {
        assertTrue(EtiquetaUbicacion.coordenadasValidas(20.5, -99.2))
        assertFalse(EtiquetaUbicacion.coordenadasValidas(null, -99.2))
        assertFalse(EtiquetaUbicacion.coordenadasValidas(0.0, 0.0))
        assertFalse(EtiquetaUbicacion.coordenadasValidas(91.0, 10.0))
        assertFalse(EtiquetaUbicacion.coordenadasValidas(10.0, 181.0))
    }

    @Test
    fun el_formato_de_direccion_inversa_es_corto_y_rechaza_coordenadas() {
        assertEquals("Calle Corregidora 12, Centro",
            GeocodificadorInverso.formatear("Calle Corregidora", "12", "Centro", "Tula", "x"))
        assertEquals("Calle Corregidora, Tula", GeocodificadorInverso.formatear("Calle Corregidora", null, null, "Tula", null))
        assertEquals("Av. Universidad 1, Tula", GeocodificadorInverso.formatear(null, null, null, null, "Av. Universidad 1, Tula"))
        assertNull(GeocodificadorInverso.formatear(null, null, null, null, "20.1234, -99.5678"))
        assertNull(GeocodificadorInverso.formatear(null, null, null, null, null))
    }

    @Test
    fun la_vigencia_distingue_sin_dato_vigente_obsoleta_e_imprecisa() {
        val t = 1_000_000L
        assertEquals(VigenciaUbicacion.SIN_DATO, SeguimientoUbicacion.vigencia(null, t))
        assertEquals(VigenciaUbicacion.VIGENTE, SeguimientoUbicacion.vigencia(PosicionMedida(1.0, 1.0, 20f, t - 5_000), t))
        assertEquals(VigenciaUbicacion.OBSOLETA, SeguimientoUbicacion.vigencia(PosicionMedida(1.0, 1.0, 20f, t - 60_000), t))
        assertEquals(VigenciaUbicacion.IMPRECISA, SeguimientoUbicacion.vigencia(PosicionMedida(1.0, 1.0, 500f, t - 1_000), t))
    }

    @Test
    fun la_distancia_en_linea_recta_es_razonable_y_se_formatea() {
        val d = SeguimientoUbicacion.distanciaMetros(20.0, -99.0, 20.001, -99.0)
        assertEquals(111.0, d, 3.0)
        assertEquals(0.0, SeguimientoUbicacion.distanciaMetros(20.0, -99.0, 20.0, -99.0), 0.001)
        assertEquals("110 m", SeguimientoUbicacion.textoDistancia(111.0))
        assertEquals("1.5 km", SeguimientoUbicacion.textoDistancia(1500.0))
    }

    @Test
    fun el_rastreo_solo_esta_permitido_en_los_pasos_2_a_4_y_para_el_asignado() {
        for (e in listOf(EtapaPedido.ACEPTADO, EtapaPedido.EN_CAMINO, EtapaPedido.LLEGUE))
            assertTrue(SeguimientoUbicacion.rastreoPermitido(e, true))
        for (e in listOf(EtapaPedido.PUBLICADO, EtapaPedido.ESPERANDO_CONFIRMACION, EtapaPedido.COMPLETADO, EtapaPedido.CANCELADO))
            assertFalse(SeguimientoUbicacion.rastreoPermitido(e, true))
        assertFalse(SeguimientoUbicacion.rastreoPermitido(EtapaPedido.EN_CAMINO, false))
    }

    @Test
    fun el_sondeo_descuenta_lo_que_tardo_la_lectura() {
        assertEquals(5_000L, SeguimientoUbicacion.esperaHastaProximoCiclo(5_000L, 0L))
        assertEquals(3_200L, SeguimientoUbicacion.esperaHastaProximoCiclo(5_000L, 1_800L))
        assertEquals(0L, SeguimientoUbicacion.esperaHastaProximoCiclo(5_000L, 9_000L))
        assertTrue(fuente("ui/screens/rescuer/RescuerHomeScreen.kt").contains("esperaHastaProximoCiclo(5_000L, duracionCiclo)"))
    }

    @Test
    fun el_detalle_del_servidor_conserva_coordenadas_y_etiqueta_pero_no_inventa() {
        val p = PedidoRemotoMapper.desdeDetalle("id1", "Aceptado", "Papelería", "Cuaderno", "25.00", "Ahora",
            "Rayado", "Salón 3", "Lat 20.1234 · Lng -99.5678", "Ana", 20.1234, -99.5678)!!
        assertEquals(20.1234, p.latitud!!, 0.0)
        assertEquals(-99.5678, p.longitud!!, 0.0)
        assertEquals("Rayado", p.detalles)
        assertEquals("25.00", p.tarifa)
        assertNull("el nombre del repartidor no viene en OrderDetail: no se inventa", p.nombreRepartidor)
        val sinCoord = PedidoRemotoMapper.desdeDetalle("id1", "Aceptado", "c", "t", "1.00", "Ahora", null, "x", null, null, 0.0, 0.0)!!
        assertNull(sinCoord.latitud); assertNull(sinCoord.longitud)
    }

    @Test
    fun la_pantalla_del_solicitante_muestra_datos_reales_y_un_mapa_sin_movimiento_simulado() {
        val s = fuente("ui/screens/pedido/SeguimientoScreen.kt")
        assertFalse(s.contains("MapaRutaCard"))
        assertTrue(s.contains("DetallePedidoSolicitanteCard(pedido, lugar)"))
        assertTrue(s.contains("repartidor = null"))
        assertFalse(s.contains("Tu compañero"))
        val u = fuente("ui/screens/pedido/SeguimientoMapaUi.kt")
        for (campo in listOf("Producto", "Descripción", "Ganancia del repartidor", "Entrega en")) assertTrue(campo, u.contains(campo))
        assertFalse(u.contains("PolylineOptions"))
    }

    @Test
    fun el_paso_2_resuelve_el_nombre_del_punto_sin_bloquear_y_el_rastreo_se_detiene_al_salir() {
        assertTrue(fuente("ui/screens/createorder/CreateOrderStep2Screen.kt").contains("resolverNombreDelPunto(latLng.latitude"))
        val r = fuente("ui/screens/rescuer/RescuerMapaEntrega.kt")
        assertTrue(r.contains("Lifecycle.Event.ON_STOP -> servicio.detener()"))
        assertTrue(r.contains("rastreoPermitido"))
        val u = fuente("data/ubicacion/UbicacionPropia.kt")
        assertTrue(u.contains("PRIORITY_BALANCED_POWER_ACCURACY"))
        assertFalse("la ubicación no se envía a ningún servidor", u.contains("http", ignoreCase = true))
    }
}
