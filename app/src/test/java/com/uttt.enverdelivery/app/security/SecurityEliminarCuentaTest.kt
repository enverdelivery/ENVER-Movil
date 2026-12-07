package com.uttt.enverdelivery.app.security

import com.uttt.enverdelivery.app.ui.screens.perfil.CuentaEliminacionSinContrato
import com.uttt.enverdelivery.app.ui.screens.perfil.EstadoEliminarCuenta
import com.uttt.enverdelivery.app.ui.screens.perfil.EstadoServicioEliminacion
import com.uttt.enverdelivery.app.ui.screens.perfil.EliminarCuentaMaquina
import com.uttt.enverdelivery.app.ui.screens.perfil.ResultadoEliminacionCuenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-09 T-D3 + contrato §ACCOUNT DELETION · Riesgo: aparentar una
 * eliminación de cuenta que el servidor no confirmó (falsificación de
 * efectos). Solo 204 confirma; el resto es mensaje honesto sin limpiar
 * sesión por el camino de la máquina.
 */
class SecurityEliminarCuentaTest {

    @Test
    fun estado_inicial_oculto_sin_dialogo() {
        val maquina = EliminarCuentaMaquina()
        assertEquals(EstadoEliminarCuenta.OCULTO, maquina.estado)
        assertTrue(maquina.efectos.isEmpty())
    }

    @Test
    fun abrir_muestra_confirmacion() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        assertEquals(EstadoEliminarCuenta.CONFIRMACION, maquina.estado)
        assertTrue(maquina.efectos.isEmpty())
    }

    @Test
    fun cancelar_cierra_sin_efectos() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.cancelar()
        assertEquals(EstadoEliminarCuenta.OCULTO, maquina.estado)
        assertTrue(
            "Cancelar no debe producir efectos: ${maquina.efectos}",
            maquina.efectos.isEmpty()
        )
    }

    @Test
    fun confirmar_sin_sesion_muestra_mensaje_honesto_sin_borrado_falso() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        val mensaje = maquina.confirmar()
        assertEquals(EliminarCuentaMaquina.MENSAJE_NO_DISPONIBLE_CONTRATO, mensaje)
        assertEquals(EstadoEliminarCuenta.MENSAJE_NO_DISPONIBLE, maquina.estado)
        assertTrue(
            "Confirmar sin sesión no debe marcar borrado confirmado: ${maquina.efectos}",
            maquina.efectos.none { it == "borrado_confirmado" }
        )
        assertTrue(mensaje.contains("Inicia sesión"))
    }

    @Test
    fun confirmar_sin_repo_no_simula_exito() {
        val repo = CuentaEliminacionSinContrato()
        assertTrue(repo.estadoServicio() is EstadoServicioEliminacion.SinContrato)
        val maquina = EliminarCuentaMaquina(repo)
        maquina.abrir()
        maquina.confirmar()
        assertTrue(maquina.efectos.none { it == "borrado_confirmado" })
    }

    @Test
    fun resultado_confirmado_marca_efecto_y_mensaje() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.confirmar()
        maquina.resultado(ResultadoEliminacionCuenta.Confirmado)
        assertTrue(maquina.efectos.contains("borrado_confirmado"))
        assertEquals(
            EliminarCuentaMaquina.MENSAJE_BORRADO_CONFIRMADO,
            maquina.mensajeResultado
        )
    }

    @Test
    fun resultado_reautenticacion_no_marca_borrado() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.confirmar()
        maquina.resultado(ResultadoEliminacionCuenta.ReautenticacionRequerida)
        assertFalse(maquina.efectos.contains("borrado_confirmado"))
        assertEquals(
            EliminarCuentaMaquina.MENSAJE_REAUTENTICACION,
            maquina.mensajeResultado
        )
    }

    @Test
    fun resultado_entrega_activa_no_marca_borrado() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.confirmar()
        maquina.resultado(ResultadoEliminacionCuenta.EntregaActiva)
        assertFalse(maquina.efectos.contains("borrado_confirmado"))
        assertEquals(
            EliminarCuentaMaquina.MENSAJE_ENTREGA_ACTIVA,
            maquina.mensajeResultado
        )
    }

    @Test
    fun resultado_no_confirmado_conserva_cuenta_activa_en_mensaje() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.confirmar()
        maquina.resultado(
            ResultadoEliminacionCuenta.NoConfirmado(
                EliminarCuentaMaquina.MENSAJE_NO_CONFIRMADO
            )
        )
        assertFalse(maquina.efectos.contains("borrado_confirmado"))
        assertTrue(maquina.mensajeResultado!!.contains("sigue activa"))
    }

    @Test
    fun cerrar_el_mensaje_vuelve_a_oculto() {
        val maquina = EliminarCuentaMaquina()
        maquina.abrir()
        maquina.confirmar()
        maquina.cerrarMensaje()
        assertEquals(EstadoEliminarCuenta.OCULTO, maquina.estado)
        assertEquals(null, maquina.mensajeResultado)
    }

    @Test
    fun confirmar_fuera_de_dialogo_no_hace_nada() {
        val maquina = EliminarCuentaMaquina()
        val mensaje = maquina.confirmar()
        assertEquals("", mensaje)
        assertEquals(EstadoEliminarCuenta.OCULTO, maquina.estado)
    }

    @Test
    fun textos_declarados_para_ui() {
        assertEquals("Eliminar cuenta", EliminarCuentaMaquina.TEXTO_BOTON)
        assertTrue(EliminarCuentaMaquina.MENSAJE_CONFIRMACION.contains("permanente"))
        assertTrue(EliminarCuentaMaquina.CANCELAR.isNotEmpty())
        assertTrue(EliminarCuentaMaquina.CONFIRMAR.isNotEmpty())
    }
}
