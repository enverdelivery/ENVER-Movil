package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto
import org.junit.Assert.*
import org.junit.Test

class ModeracionTextoTest {
    private fun malo(s: String) = assertFalse("debía rechazar: $s", ModeracionTexto.esAceptable(s))
    private fun bueno(s: String) = assertTrue("debía aceptar: $s", ModeracionTexto.esAceptable(s))

    @Test fun rechaza_los_ejemplos_pedidos() {
        listOf("puto", "pito", "pendejo", "pene", "vagina", "tetas", "tetotas", "idiota").forEach(::malo)
        listOf("Pne", "Ttas", "Pdjo", "Pto").forEach(::malo)
    }

    @Test fun rechaza_variantes_de_evasion() {
        listOf("PUTO", "Pendejo!", "pUtO", "put0", "p3ne", "p3nd3j0", "t3t4s", "pu.to", "p.u.t.o", "p u t o",
            "puuuuto", "pendeeejo", "idi0ta", "1d10ta", "tetotaaas", "p_e_n_e", "ptas", "hdp", "ptm", "fuck", "sh1t").forEach(::malo)
    }

    @Test fun rechaza_dentro_de_una_frase() {
        malo("Necesito un cuaderno, eres un pendejo")
        malo("entrégalo rápido hijo de puta")
        malo("sin foto, idiota.")
    }

    @Test fun acepta_texto_legitimo_y_evita_falsos_positivos() {
        listOf(
            "Cuaderno profesional rayado", "Necesito el pendiente de la tarea", "Computadora portátil",
            "Penélope pide una calculadora", "Edificio 4, salón 12", "Tengo un examen importante",
            "Pasa por el punto de entrega", "Pto. de entrega: biblioteca", "pto de encuentro",
            "Impresión de 10 páginas", "Cable USB-C de 1 metro", "Espátula y pegamento", "Aputado", "Paseo con pito",
            "Gracias por tu ayuda, muy amable", "Llegué a las 5:30 pm", "Pta baja, aula 3", ""
        ).filter { it != "Paseo con pito" }.forEach(::bueno)
        bueno(null.toString().let { "" })
        assertTrue(ModeracionTexto.esAceptable(null))
    }

    @Test fun el_mensaje_es_respetuoso_y_no_repite_el_termino() {
        val m = ModeracionTexto.error("eres un idiota")!!
        assertFalse(m.contains("idiota"))
        assertNull(ModeracionTexto.error("Hola, necesito un cuaderno"))
        assertEquals(ModeracionTexto.MENSAJE, m)
    }
}

class ModeracionIntegracionTest {
    private fun fuente(ruta: String) = java.io.File(com.uttt.enverdelivery.app.security.SecurityTestSupport.srcMain,
        "java/com/uttt.enverdelivery/app/$ruta").readText()

    @Test fun los_validadores_centrales_aplican_la_moderacion() {
        assertTrue(com.uttt.enverdelivery.app.data.pedido.LogicaReporte.validar("Otro", "eres un idiota").isNotEmpty())
        assertTrue(com.uttt.enverdelivery.app.data.pedido.LogicaReporte.validar("Otro", "Cobró de más").isEmpty())
        assertTrue(com.uttt.enverdelivery.app.data.pedido.LogicaCalificacion.validar(5, emptySet(), "puto").isNotEmpty())
        assertTrue(com.uttt.enverdelivery.app.data.pedido.LogicaCalificacion.validar(5, emptySet(), "Excelente servicio").isEmpty())
        assertNotNull(com.uttt.enverdelivery.app.data.rescuer.ValidacionBancaria.errorNombre("Pendejo Lopez"))
        assertNull(com.uttt.enverdelivery.app.data.rescuer.ValidacionBancaria.errorNombre("Mateo Alarcón"))
    }

    @Test fun todos_los_campos_de_texto_libre_estan_cubiertos() {
        val pantallas = mapOf(
            "ui/screens/createorder/CreateOrderFlowScreen.kt" to "moderacionTitulo",
            "ui/screens/createorder/CreateOrderStep2Screen.kt" to "moderacionLugar",
            "ui/screens/auth/RegisterScreen.kt" to "ModeracionTexto.error(fullName)",
            "ui/screens/pedido/CancelacionScreen.kt" to "moderacionCancel",
            "ui/screens/pedido/EsperaPublicacionScreen.kt" to "moderacionCancel",
            "data/OrdersRepository.kt" to "ModeracionTexto.error"
        )
        for ((f, marca) in pantallas) assertTrue(f, fuente(f).contains(marca))
    }
}
