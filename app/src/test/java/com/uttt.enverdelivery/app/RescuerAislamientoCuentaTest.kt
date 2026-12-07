package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAviso
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.PedidoRemotoMapper
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStore
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento
import com.uttt.enverdelivery.app.ui.components.navigation.procesarAvisoPedido
import kotlinx.coroutines.runBlocking
import com.uttt.enverdelivery.app.data.rescuer.EstadoPerfilRepartidor
import com.uttt.enverdelivery.app.data.rescuer.InMemoryRescuerStateStore
import com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey
import com.uttt.enverdelivery.app.data.session.Identidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RescuerAislamientoCuentaTest {

    private val store = InMemoryRescuerStateStore()

    private val activadoAna = EstadoPerfilRepartidor(
        activado = true,
        reglasAceptadasEnMillis = 1_000L,
        versionReglasAceptada = "fixture-v1",
        enGuardia = true,
        titular = "Ana Maria Lopez",
        cuenta = "012180000118359713"
    )

    @Test
    fun clave_preferida_es_sub_del_jwt() {
        val token = "header." + base64Url("""{"sub":"user-42","email":"a@b.mx"}""") + ".sig"
        val clave = RescuerAccountKey.from(token, Identidad("Ana", "ana@uttt.edu.mx"))
        assertEquals("sub:user-42", clave)
    }

    @Test
    fun clave_fallback_email_minusculas() {
        val clave = RescuerAccountKey.from(null, Identidad("Ana", "Ana@UTTT.EDU.MX"))
        assertEquals("email:ana@uttt.edu.mx", clave)
    }

    @Test
    fun sin_token_ni_email_no_persiste() {
        assertNull(RescuerAccountKey.from(null, null))
        assertNull(RescuerAccountKey.from(null, Identidad("Solo Nombre", "")))
        assertNull(RescuerAccountKey.from("sin.puntos", Identidad("Ana", "no-email")))
    }

    @Test
    fun dos_cuentas_no_comparten_estado() {
        val claveA = "sub:user-a"
        val claveB = "sub:user-b"
        store.save(claveA, activadoAna)

        assertTrue(store.load(claveA)?.activado == true)
        assertNull(store.load(claveB))

        // Cuenta B guarda otro estado; no pisa A ni lee A.
        store.save(claveB, EstadoPerfilRepartidor())
        assertFalse(store.load(claveB)?.activado == true)
        assertTrue(store.load(claveA)?.activado == true)
        assertNotEquals(store.load(claveA), store.load(claveB))
        assertEquals(setOf(claveA, claveB), store.keys())
    }

    @Test
    fun logout_no_borra_estado_de_repartidor() {
        // El store de repartidor NO está en SessionManager: logout limpia
        // token+identidad pero el estado por cuenta permanece.
        store.save("email:ana@uttt.edu.mx", activadoAna)
        // Simulación de logout: SessionManager.clearSession() no toca este store.
        val trasLogout = store.load("email:ana@uttt.edu.mx")
        assertEquals(activadoAna, trasLogout)
        assertTrue(trasLogout?.activado == true)
    }

    @Test
    fun misma_cuenta_relogueada_recupera_activacion() {
        val clave = RescuerAccountKey.from(
            null,
            Identidad("Ana Maria", "ana@uttt.edu.mx")
        )!!
        store.save(clave, activadoAna)
        // Re-login con mismo email → misma clave → mismo estado.
        val clave2 = RescuerAccountKey.from(
            null,
            Identidad("Ana Maria Lopez", "ANA@uttt.edu.mx")
        )
        assertEquals(clave, clave2)
        assertEquals(activadoAna, store.load(clave2!!))
    }

    @Test
    fun estado_blanco_por_defecto_no_es_activado() {
        val e = EstadoPerfilRepartidor()
        assertFalse(e.activado)
        assertFalse(e.enGuardia)
        assertFalse(e.tieneDatosBancarios())
        assertNull(e.titular)
        assertNull(e.cuenta)
    }

    private fun base64Url(json: String): String =
        java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(json.toByteArray(Charsets.UTF_8))

    @Test fun avisoSinSesionYDeSesionAnteriorNoDespacha() = runBlocking {
        val gestor = sesionesAvisoFixture()
        val anterior = gestor.capturarOperacion()
        gestor.guardarSesion("token-cuenta-nueva", 60)
        val evento = AvisoPedidoEvento("10000000-0000-0000-0000-000000000001", AvisoPedidoEvento.Rol.SOLICITANTE)
        var efectos = 0
        for (contexto in listOf(null, anterior)) {
            procesarAvisoPedido(evento, gestor, contexto, { true }, { efectos++ }, { efectos++ },
                { _, _, _, _ -> efectos++; ResultadoAviso.NoDisponible }, { efectos++ })
        }
        assertEquals(0, efectos)
    }

    @Test fun reloginConMismaCredencialDuranteLecturaDescartaIncluso401() = runBlocking {
        val gestor = sesionesAvisoFixture()
        val evento = AvisoPedidoEvento("10000000-0000-0000-0000-000000000001", AvisoPedidoEvento.Rol.REPARTIDOR)
        var efectos = 0
        procesarAvisoPedido(evento, gestor, gestor.capturarOperacion(), { true }, { efectos++ }, { efectos++ },
            { _, _, _, _ ->
                gestor.guardarSesion("token-fixture", 60)
                ResultadoAviso.NoAutenticado
            }, { efectos++ })
        assertEquals(0, efectos)
        assertTrue(gestor.haySesion())
    }

    @Test fun solo401VigenteUsaRecuperacionDeSesion() = runBlocking {
        val gestor = sesionesAvisoFixture()
        val evento = AvisoPedidoEvento("10000000-0000-0000-0000-000000000001", AvisoPedidoEvento.Rol.REPARTIDOR)
        val efectos = mutableListOf<String>()
        procesarAvisoPedido(evento, gestor, gestor.capturarOperacion(), { true }, { efectos += "ack" },
            { efectos += "login" }, { _, _, _, _ -> ResultadoAviso.NoAutenticado },
            { assertNull(it); efectos += "limpiar" })
        assertEquals(listOf("limpiar", "ack", "login"), efectos)
        assertFalse(gestor.haySesion())
    }

    @Test fun refrescoDescartaRespuestaEnVueloYNoDespachaConGeneracionVencida() = runBlocking {
        val gestor = sesionesAvisoFixture()
        val id = "10000000-0000-0000-0000-000000000001"
        val respaldo = EnverHttp(baseUrl = "http://127.0.0.1:1", allowInsecureHttpForTests = true)
        for (siguiente in listOf("token-cuenta-distinta", "token-fixture")) {
            gestor.guardarSesion("token-fixture", 60)
            val contexto = checkNotNull(gestor.capturarOperacion())
            var gets = 0
            val transporte = object : TransporteHttp by respaldo {
                override fun get(op: String, path: String, accessToken: String?): EnverHttp.Respuesta {
                    gets++
                    assertEquals("token-fixture", accessToken)
                    // Cambio determinista después del despacho y antes de entregar el 200.
                    gestor.guardarSesion(siguiente, 60)
                    return EnverHttp.Respuesta(AuthApi.Resultado.Ok(200,
                        """{"id":"$id","status":"Aceptado","requesterName":"Nombre tardío"}"""))
                }
            }
            val repo = ApiPedidoSolicitanteRepository(ordersApi = OrdersApi(transporte), sesiones = gestor)
            assertNull(repo.refrescarDetalleRepartidor(contexto, id))
            assertNull(repo.refrescarDetalleRepartidor(contexto, id))
            assertEquals(1, gets)
        }
    }

    @Test fun proyeccionVisibleRevalidaAlAplicarYNoLeeNombreDelStoreDeOtraGeneracion() {
        val gestor = sesionesAvisoFixture()
        val id = "10000000-0000-0000-0000-000000000001"
        val anterior = checkNotNull(PedidoRemotoMapper.desdeDetalle(
            id, "Publicado", null, null, null, null, null, null, null, "Nombre anterior"
        ))
        val sinNombre = anterior.copy(nombreSolicitante = null)
        for (siguiente in listOf("token-cuenta-distinta", "token-fixture")) {
            gestor.guardarSesion("token-fixture", 60)
            val contexto = checkNotNull(gestor.capturarOperacion())
            val pedidos = PedidoSolicitanteStore(null)
            var visible = anterior
            pedidos.actualizarProyeccionRepartidor(gestor, contexto, anterior, sinNombre) { visible = it }
            assertEquals("Nombre anterior", visible.nombreSolicitante)
            assertEquals(visible, pedidos.obtener(id))
            val revision = pedidos.revision.value
            pedidos.actualizarProyeccionRepartidor(gestor, contexto, visible, sinNombre.copy(id = "otro")) {
                error("No se debe publicar otro pedido")
            }
            gestor.guardarSesion(siguiente, 60)
            pedidos.actualizarProyeccionRepartidor(gestor, contexto, visible, sinNombre.copy(nombreSolicitante = "Tardío")) {
                error("No se debe publicar un resultado de otra generación")
            }
            assertEquals(revision, pedidos.revision.value)
            assertEquals(anterior, pedidos.obtener(id))
            val nueva = checkNotNull(gestor.capturarOperacion())
            pedidos.actualizarProyeccionRepartidor(gestor, nueva, sinNombre, sinNombre) { visible = it }
            assertNull(visible.nombreSolicitante)
            assertEquals(visible, pedidos.obtener(id))
        }
    }
}
