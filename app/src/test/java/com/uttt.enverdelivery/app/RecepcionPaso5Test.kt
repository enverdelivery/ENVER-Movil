package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.LogicaRecepcion
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Paso 5: el solicitante solo puede recibir con "Esperando confirmación" del servidor. */
class RecepcionPaso5Test {
    @Test
    fun el_boton_del_solicitante_se_habilita_solo_cuando_el_servidor_espera_su_confirmacion() {
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.EN_CAMINO))
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.LLEGUE))
        assertTrue(LogicaRecepcion.puedeConfirmar(EtapaPedido.ESPERANDO_CONFIRMACION))
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.COMPLETADO))
        assertFalse(LogicaRecepcion.puedeConfirmar(EtapaPedido.CANCELADO))
    }

    @Test
    fun la_pantalla_de_llegada_consulta_el_servidor_periodicamente() {
        val f = File(SecurityTestSupport.srcMain,
            "java/com/uttt.enverdelivery/app/ui/screens/pedido/PedidoFlowHost.kt").readText()
        val bloque = f.substringAfter("LLEGADA REAL").substringBefore("BACK DEL SISTEMA")
        assertTrue(bloque.contains("paso != PedidoPaso.LLEGADA"))
        assertTrue(bloque.contains("refrescar(id)"))
        assertTrue(bloque.contains("EtapaPedido.COMPLETADO"))
        assertFalse("el sondeo no debe escribir en el servidor", bloque.contains("confirmarRecepcion"))
    }
}
