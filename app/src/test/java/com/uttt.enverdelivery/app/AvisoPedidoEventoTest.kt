package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository.ResultadoAviso
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.ui.components.navigation.procesarAvisoPedido
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.util.UUID
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento.Rol
import com.uttt.enverdelivery.app.navigation.AvisoPedidoEvento
import com.uttt.enverdelivery.app.navigation.RecepcionAvisoPedido
import com.uttt.enverdelivery.app.navigation.RecepcionAvisoPedido.Companion.Vacia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class AvisoPedidoEventoTest {
    private val sesion = Any()
    private val pedidoA = "10000000-0000-0000-0000-000000000001"
    private val pedidoB = "10000000-0000-0000-0000-000000000002"

    @Test fun frioYToquePosteriorDelMismoPedidoTienenIdentidadPropia() {
        var lecturasIntent = 0
        val frio = RecepcionAvisoPedido.alCrear(false, null, sesion) {
            lecturasIntent++
            Vacia.recibir(pedidoA, "rescuer", sesion)
        }
        val primero = checkNotNull(frio.pendiente(sesion))
        val consumido = frio.confirmar(primero.id)
        val caliente = consumido.recibir(pedidoA, "rescuer", sesion)
        val segundo = checkNotNull(caliente.pendiente(sesion))

        assertEquals(1, lecturasIntent)
        assertEquals(Rol.REPARTIDOR, primero.rol)
        assertEquals(primero.orderId, segundo.orderId)
        assertNotEquals(primero.id, segundo.id)
        assertNull(caliente.confirmar(segundo.id).pendiente(sesion))
    }

    @Test fun ackTardioPorElMismoPedidoNoConsumeElNuevoToque() {
        var recepcion = Vacia.recibir(pedidoA, "rescuer", sesion)
        val anterior = checkNotNull(recepcion.pendiente(sesion))
        val ackAnterior = { recepcion = recepcion.confirmar(anterior.id) }
        recepcion = recepcion.recibir(pedidoA, "rescuer", sesion)
        val vigente = checkNotNull(recepcion.pendiente(sesion))

        ackAnterior()
        assertNotEquals(anterior.id, vigente.id)
        assertSame(vigente, recepcion.pendiente(sesion))
        recepcion = recepcion.confirmar(vigente.id) // Terminal incluso si falló la resolución.
        ackAnterior()
        assertNull(recepcion.pendiente(sesion))
    }

    @Test fun otroPedidoYRolSustituyenSinApilarElAnterior() {
        val primero = Vacia.recibir(pedidoA, "rescuer", sesion)
        val siguiente = primero.recibir(pedidoB, "requester", sesion)
        val vigente = checkNotNull(siguiente.pendiente(sesion))

        assertSame(siguiente, siguiente.confirmar(checkNotNull(primero.pendiente(sesion)).id))
        assertEquals(pedidoB, vigente.orderId)
        assertEquals(Rol.SOLICITANTE, vigente.rol)
        assertNull(siguiente.confirmar(vigente.id).pendiente(sesion))
    }

    @Test fun recrearPendientePreservaLaIdentidadYPermiteConfirmarla() {
        val inicial = Vacia.recibir(pedidoA, "requester", sesion)
        val evento = checkNotNull(inicial.pendiente(sesion))
        val restaurada = recrear(inicial)

        assertSame(evento, restaurada.pendiente(sesion))
        assertNull(restaurada.confirmar(evento.id).pendiente(sesion))
    }

    @Test fun recrearUnConsumoTerminalNoExponeEventoNiReleeElIntent() {
        val pendiente = Vacia.recibir(pedidoA, "rescuer", sesion)
        val consumida = pendiente.confirmar(checkNotNull(pendiente.pendiente(sesion)).id)

        assertNull(recrear(consumida).pendiente(sesion))
        assertNull(recrear(recrear(consumida)).pendiente(sesion))
    }

    @Test fun recreacionSinRetencionNoReproduceElIntentAunqueAhoraHayaSesion() {
        assertNull(recrear(null).pendiente(sesion))
    }

    @Test fun nuevaGeneracionNoHeredaEventoNiEnVivoNiAlRecrear() {
        val pendiente = Vacia.recibir(pedidoA, "rescuer", sesion)
        val relogin = Any()

        assertNull(pendiente.pendiente(null))
        assertNull(pendiente.pendiente(relogin))
        assertNull(recrear(pendiente, relogin).pendiente(relogin))
        val inicioSinSesion = Vacia.recibir(pedidoA, "rescuer", null)
        assertNull(inicioSinSesion.pendiente(relogin))
    }

    @Test fun extrasInvalidosNoReemplazanElUltimoToqueValido() {
        val pendiente = Vacia.recibir(pedidoA, "rescuer", sesion)
        for (id in listOf(null, "", "../mine", "00000000-0000-0000-0000-000000000000")) {
            assertSame(pendiente, pendiente.recibir(id, "rescuer", sesion))
        }
        for (rol in listOf(null, "otro")) {
            assertSame(pendiente, pendiente.recibir(pedidoB, rol, sesion))
        }
    }

    @Test fun toqueSolapadoDelMismoPedidoDescartaResultadoYTieneResolucionPropia() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        var recepcion = Vacia.recibir(pedidoA, "rescuer", contexto.generacion)
        val primero = checkNotNull(recepcion.pendiente(contexto.generacion))
        val empezo = CompletableDeferred<Unit>()
        val devolver = CompletableDeferred<Unit>()
        val lecturas = mutableListOf<String>()
        val acks = mutableListOf<UUID>()
        fun pedido(id: String) = PedidoSolicitante(id, "", "Papelería", "Cuaderno", tarifa = "25.00", esDemo = false)
        var destino = pedido(pedidoB)

        suspend fun procesar(evento: AvisoPedidoEvento) = procesarAvisoPedido(
            evento, sesiones, contexto, { recepcion.pendiente(contexto.generacion)?.id == it },
            { acks += it; recepcion = recepcion.confirmar(it) }, { fail("Sin rechazo de sesión") },
            { _, id, solicitante, _ ->
                assertEquals(false, solicitante)
                lecturas += id
                if (evento.id == primero.id) {
                    empezo.complete(Unit)
                    devolver.await()
                    ResultadoAviso.NoAutenticado // Un 401 obsoleto tampoco debe cerrar la sesión.
                } else ResultadoAviso.Abierto(pedido(id))
            }
        ) { destino = checkNotNull(it) }

        val viejo = async { procesar(primero) }
        empezo.await()
        recepcion = recepcion.recibir(pedidoA, "rescuer", contexto.generacion)
        val segundo = checkNotNull(recepcion.pendiente(contexto.generacion))
        devolver.complete(Unit)
        viejo.await()
        assertEquals(pedidoB, destino.id)
        assertEquals(emptyList<UUID>(), acks)
        procesar(segundo)
        assertEquals(pedidoA, destino.id)
        assertEquals(listOf(pedidoA, pedidoA), lecturas)
        assertEquals(listOf(segundo.id), acks)
        assertNull(recepcion.pendiente(contexto.generacion))
    }

    @Test fun esperaHastaHomeYElFalloTerminalLimpiaB() = runBlocking {
        val sesiones = sesionesAvisoFixture()
        val contexto = checkNotNull(sesiones.capturarOperacion())
        var recepcion = Vacia.recibir(pedidoA, "rescuer", contexto.generacion)
        val evento = checkNotNull(recepcion.pendiente(contexto.generacion))
        var destino: String? = pedidoB
        var lecturas = 0
        suspend fun llegarAHome() = procesarAvisoPedido(
            evento, sesiones, contexto, { recepcion.pendiente(contexto.generacion)?.id == it },
            { recepcion = recepcion.confirmar(it) }, { fail("Sin rechazo de sesión") },
            { _, id, _, _ -> assertEquals(pedidoA, id); lecturas++; ResultadoAviso.NoDisponible }
        ) { destino = it?.id }

        assertSame(evento, recepcion.pendiente(contexto.generacion)) // Onboarding aún no monta Home.
        assertEquals(0, lecturas)
        llegarAHome()
        llegarAHome() // Reentrada tras el ack.
        assertEquals(1, lecturas)
        assertNull(destino)
    }

    private fun recrear(retenida: RecepcionAvisoPedido?, generacion: Any? = sesion) =
        RecepcionAvisoPedido.alCrear(true, retenida, generacion) {
            fail("Recrear no debe releer el Intent ni producir otra entrega")
            Vacia
        }
}

internal fun sesionesAvisoFixture(): SessionManager = SessionManager(object : TokenStorage {
    private var sesion: Session? = null
    override fun save(session: Session) { sesion = session }
    override fun load(): Session? = sesion
    override fun clearSession() { sesion = null }
    override fun clear() = clearSession()
    override fun saveIdentity(fullName: String, email: String, id: String) = Unit
    override fun loadIdentity(): Identidad? = null
    override fun clearIdentity() = Unit
}) { 0L }.apply { guardarSesion("token-fixture", 60) }
