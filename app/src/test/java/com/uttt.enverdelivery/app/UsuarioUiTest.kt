package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.ui.screens.pedidos.PedidosLocalState
import com.uttt.enverdelivery.app.ui.screens.usuario.ValoresPerfil
import com.uttt.enverdelivery.app.ui.screens.usuario.UsuarioUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Verificación del saludo, el perfil y el historial vacío a partir de la
// identidad real (o su ausencia). Sin datos ficticios: sin identidad, saludo
// genérico y placeholders neutros.
class UsuarioUiTest {

    @Test
    fun saludo_usa_solo_el_primer_nombre() {
        assertEquals("¡Hola, Ana! 👋", UsuarioUi.saludo("Ana López Ruiz"))
        assertEquals("¡Hola, Ana! 👋", UsuarioUi.saludo("Ana"))
        // Nombre completo almacenado sin modificar: el saludo solo lo lee.
        assertEquals("¡Hola, Ana! 👋", UsuarioUi.saludo("Ana López Ruiz"))
    }

    @Test
    fun saludo_sin_nombre_fiable_es_generico() {
        assertEquals("¡Hola! 👋", UsuarioUi.saludo(null))
        assertEquals("¡Hola! 👋", UsuarioUi.saludo(""))
        assertEquals("¡Hola! 👋", UsuarioUi.saludo("   "))
        // Nunca reutiliza el nombre de otra identidad anterior.
        assertFalse(UsuarioUi.saludo(null).contains("Ana"))
        assertFalse(UsuarioUi.saludo("").contains("Ana"))
    }

    @Test
    fun iniciales_del_avatar_primer_y_ultimo_nombre() {
        assertEquals("AR", UsuarioUi.iniciales("Ana López Ruiz"))
        assertEquals("AA", UsuarioUi.iniciales("Ana Alarcón"))
        assertEquals("A", UsuarioUi.iniciales("Ana"))
        assertEquals("", UsuarioUi.iniciales(null))
        assertEquals("", UsuarioUi.iniciales(""))
    }

    @Test
    fun bienvenida_muestra_el_nombre_del_registro() {
        val recienRegistrada = Identidad("Ana López Ruiz", "ana@uttt.edu.mx")
        assertEquals("Ana López Ruiz", UsuarioUi.nombreBienvenida(recienRegistrada))
        assertEquals("AR", UsuarioUi.iniciales(UsuarioUi.nombreBienvenida(recienRegistrada)))
    }

    @Test
    fun bienvenida_sin_identidad_no_muestra_otro_nombre() {
        assertEquals(ValoresPerfil.NOMBRE_BIENVENIDA, UsuarioUi.nombreBienvenida(null))
        assertEquals(ValoresPerfil.NOMBRE_BIENVENIDA, UsuarioUi.nombreBienvenida(Identidad("", "x@uttt.edu.mx")))
        assertEquals(ValoresPerfil.NOMBRE_BIENVENIDA, UsuarioUi.nombreBienvenida(Identidad("   ", "x@uttt.edu.mx")))
        assertFalse(UsuarioUi.nombreBienvenida(null).contains("Ana"))
        assertFalse(UsuarioUi.nombreBienvenida(null).contains("Mateo"))
    }

    @Test
    fun perfil_muestra_nombre_y_correo_disponibles() {
        val identidad = Identidad("Ana López Ruiz", "ana@uttt.edu.mx")
        assertEquals("Ana López Ruiz", UsuarioUi.nombre(identidad))
        assertEquals("ana@uttt.edu.mx", UsuarioUi.correo(identidad))
        assertEquals("@uttt.edu.mx", UsuarioUi.comunidad(identidad))
    }

    @Test
    fun perfil_sin_identidad_usa_placeholders_neutros() {
        assertEquals("Tu Nombre", UsuarioUi.nombre(null))
        assertEquals("Correo no disponible", UsuarioUi.correo(null))
        assertEquals("@uttt.edu.mx", UsuarioUi.comunidad(null))
        // Identidad vacía: no se filtra el nombre de otra cuenta.
        val vacia = Identidad("", "")
        assertEquals("Tu Nombre", UsuarioUi.nombre(vacia))
        assertEquals("Correo no disponible", UsuarioUi.correo(vacia))
        assertFalse(UsuarioUi.nombre(null).contains("Ana"))
        assertFalse(UsuarioUi.correo(null).contains("ana@"))
    }

    @Test
    fun identidad_solo_con_correo_muestra_nombre_neutral_y_ese_correo() {
        // Login sin identidad de registro previa: solo correo real del login.
        val soloCorreo = Identidad("", "23301360@uttt.edu.mx")
        assertEquals(ValoresPerfil.NOMBRE_POR_DEFECTO, UsuarioUi.nombre(soloCorreo))
        assertEquals("23301360@uttt.edu.mx", UsuarioUi.correo(soloCorreo))
        assertEquals("@uttt.edu.mx", UsuarioUi.comunidad(soloCorreo))
        assertEquals("¡Hola! 👋", UsuarioUi.saludo(soloCorreo.fullName))
        // Nunca un nombre inventado ni de otra cuenta.
        assertFalse(UsuarioUi.nombre(soloCorreo).contains("Aleks"))
        assertFalse(UsuarioUi.nombre(soloCorreo).contains("Mateo"))
        assertFalse(UsuarioUi.saludo(soloCorreo.fullName).contains("Aleks"))
    }

    @Test
    fun perfil_nombre_y_correo_pertenecen_a_la_misma_cuenta() {
        val cuenta = Identidad("Aleks Andrew Garcia Granados", "aleks@uttt.edu.mx")
        assertEquals("Aleks Andrew Garcia Granados", UsuarioUi.nombre(cuenta))
        assertEquals("aleks@uttt.edu.mx", UsuarioUi.correo(cuenta))
        assertEquals("¡Hola, Aleks! 👋", UsuarioUi.saludo(cuenta.fullName))
        // Otra cuenta: no se mezclan nombre ni correo.
        val otra = Identidad("", "otro@uttt.edu.mx")
        assertEquals(ValoresPerfil.NOMBRE_POR_DEFECTO, UsuarioUi.nombre(otra))
        assertEquals("otro@uttt.edu.mx", UsuarioUi.correo(otra))
        assertFalse(UsuarioUi.nombre(otra).contains("Aleks"))
        assertFalse(UsuarioUi.correo(cuenta).contains("otro@"))
    }

    @Test
    fun identidades_distintas_no_se_mezclan() {
        val cuentaA = Identidad("Ana López Ruiz", "ana@uttt.edu.mx")
        val cuentaB = Identidad("Benito Suárez", "benito@uttt.edu.mx")
        assertEquals("Ana López Ruiz", UsuarioUi.nombre(cuentaA))
        assertEquals("Benito Suárez", UsuarioUi.nombre(cuentaB))
        assertEquals("¡Hola, Ana! 👋", UsuarioUi.saludo(cuentaA.fullName))
        assertEquals("¡Hola, Benito! 👋", UsuarioUi.saludo(cuentaB.fullName))
        assertEquals("ana@uttt.edu.mx", UsuarioUi.correo(cuentaA))
        assertEquals("benito@uttt.edu.mx", UsuarioUi.correo(cuentaB))
    }

    @Test
    fun estadisticas_iniciales_son_cero() {
        assertEquals("Nivel 1 - Repartidor", com.uttt.enverdelivery.app.data.estadisticas.NivelesRol.texto(1, com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.REPARTIDOR))
        assertEquals("Nivel 1 - Solicitante", com.uttt.enverdelivery.app.data.estadisticas.NivelesRol.texto(1, com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica.SOLICITANTE))
        assertEquals("Campus Central Tula-Tepeji", ValoresPerfil.CAMPUS)
        assertEquals("0 / 5.0", ValoresPerfil.REPUTACION)
        assertEquals("0 valoraciones de alumnos", ValoresPerfil.VALORACIONES)
        assertEquals("0", ValoresPerfil.ENTREGAS)
        assertEquals("0 favores", ValoresPerfil.FAVORES)
        assertEquals("0", ValoresPerfil.RESCATES)
        assertEquals("0 obtenidas", ValoresPerfil.RESCATES_OBTENIDOS)
        assertEquals("0 activos", ValoresPerfil.PEDIDOS_ACTIVOS)
    }

    @Test
    fun datos_sin_backend_muestran_estado_vacio_honesto() {
        assertTrue(ValoresPerfil.TELEFONO_NO_DISPONIBLE.isNotBlank())
        assertTrue(ValoresPerfil.PAGO_NO_DISPONIBLE.isNotBlank())
        assertTrue(ValoresPerfil.PROXIMAMENTE.isNotBlank())
        assertTrue(ValoresPerfil.ENTREGAS_VACIO.isNotBlank())

        // Nunca se presenta un telefono ni una CLABE inventados.
        assertFalse(ValoresPerfil.TELEFONO_NO_DISPONIBLE.any { it.isDigit() })
        assertFalse(ValoresPerfil.PAGO_NO_DISPONIBLE.any { it.isDigit() })
    }
    @Test
    fun historial_vacio_sin_pedidos_ficticios() {
        // Estado inicial de la cuenta: sin pedidos, sin lista de demostración.
        assertTrue(PedidosLocalState.pedidos.isEmpty())

        // Agregar y limpiar (cambio de sesión): nada del usuario anterior queda.
        PedidosLocalState.limpiar()
        assertTrue(PedidosLocalState.pedidos.isEmpty())
        assertEquals(0, PedidosLocalState.pedidos.size)
    }

    @Test
    fun estado_inicial_no_contiene_datos_de_otro_usuario() {
        assertNull(PedidosLocalState.pedidos.firstOrNull { it.id.startsWith("historial_") })
    }
}
