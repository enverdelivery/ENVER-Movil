package com.uttt.enverdelivery.app.pedido

import com.uttt.enverdelivery.app.data.pedido.DemoPedidoRepository
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.MotivosCancelacionRepartidor
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStore
import com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion
import com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion
import com.uttt.enverdelivery.app.data.pedido.ResultadoPedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion
import com.uttt.enverdelivery.app.data.pedido.RolCancelacion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FT-11 §16: ciclo end-to-end sobre el MISMO pedido (ambos roles) con el
 * repo DEMO + store compartido, incluyendo dobles toques y errores honestos.
 */
class FlujoCompletoCicloTest {

    private val repo = DemoPedidoRepository()
    private val store = PedidoSolicitanteStore(claveCuenta = "test-fts-11")

    private fun publicar(titulo: String = "Cartulina 50x70"): PedidoSolicitante = runBlocking {
        val base = PedidoSolicitante(
            id = "",
            idUsuario = "u1",
            categoria = "Papelería",
            titulo = titulo,
            detalles = "50x70",
            tarifa = "40",
            ubicacionEntrega = "Aula 302",
            tiempoEntrega = "11:30"
        )
        val r = repo.publicar(base)
        val publicado = (r as ResultadoPedidoSolicitante.Publicado).pedido
        store.agregar(publicado)
        publicado
    }

    private fun refrescar(id: String): PedidoSolicitante {
        val r = runBlocking { repo.consultarEstado(id) }
        val remoto = (r as ResultadoPedidoSolicitante.Publicado).pedido
        store.actualizar(remoto)
        return store.obtener(id)!!
    }

    @Test
    fun ciclo_completo_publicar_a_calificar() = runBlocking {
        val p = publicar()

        // Solicitud visible para el repartidor.
        val disponibles = repo.listarDisponibles()
        assertNotNull(disponibles)
        assertTrue(disponibles!!.any { it.id == p.id })

        // Repartidor toma la solicitud.
        val r1 = repo.aceptar(p.id, "rep-1")
        assertTrue(r1 is ResultadoRecepcion.Ok)
        assertEquals(EtapaPedido.ACEPTADO, refrescar(p.id).etapa)
        assertEquals("rep-1", refrescar(p.id).idRepartidor)

        // Ruta normal del repartidor.
        assertTrue(repo.marcarConsiguiendo(p.id) is ResultadoRecepcion.Ok)
        assertEquals(EtapaPedido.CONSIGUIENDO, refrescar(p.id).etapa)
        assertTrue(repo.marcarProductoConseguido(p.id) is ResultadoRecepcion.Ok)
        assertTrue(repo.marcarEnCamino(p.id) is ResultadoRecepcion.Ok)
        assertTrue(repo.marcarLlegada(p.id) is ResultadoRecepcion.Ok)
        assertEquals(EtapaPedido.LLEGUE, refrescar(p.id).etapa)

        // El repartidor termina la ruta pero NO completa el pedido.
        assertTrue(repo.marcarEntregado(p.id) is ResultadoRecepcion.Ok)
        assertEquals(EtapaPedido.ESPERANDO_CONFIRMACION, refrescar(p.id).etapa)

        // Solo el solicitante confirma la recepción.
        assertTrue(repo.confirmarRecepcion(p.id) is ResultadoRecepcion.Ok)
        assertEquals(EtapaPedido.COMPLETADO, refrescar(p.id).etapa)

        // Calificación guardada en el mismo pedido.
        assertTrue(
            repo.calificar(p.id, estrellas = 5, etiquetas = emptySet(), comentario = "")
                is ResultadoCalificacion.Ok
        )
        assertEquals(5, refrescar(p.id).estrellas)
    }

    @Test
    fun doble_aceptar_no_reasigna() = runBlocking {
        val p = publicar()
        assertTrue(repo.aceptar(p.id, "rep-1") is ResultadoRecepcion.Ok)

        val segundo = repo.aceptar(p.id, "rep-2")
        assertTrue(segundo is ResultadoRecepcion.Error)
        assertEquals("rep-1", refrescar(p.id).idRepartidor)
        assertEquals(EtapaPedido.ACEPTADO, refrescar(p.id).etapa)
    }

    @Test
    fun listar_asignados_solo_los_del_repartidor() = runBlocking {
        val p1 = publicar("Pedido A")
        val p2 = publicar("Pedido B")

        // Antes de aceptar: nada asignado (emptyList ≠ error null).
        val antes = repo.listarAsignados("rep-1")
        assertNotNull(antes)
        assertTrue(antes!!.isEmpty())

        assertTrue(repo.aceptar(p1.id, "rep-1") is ResultadoRecepcion.Ok)

        val mios = repo.listarAsignados("rep-1")
        assertNotNull(mios)
        assertEquals(1, mios!!.size)
        assertEquals(p1.id, mios.first().id)
        assertTrue(mios.none { it.id == p2.id })

        // Otro repartidor no ve el pedido asignado de rep-1.
        val deOtro = repo.listarAsignados("rep-2")
        assertNotNull(deOtro)
        assertTrue(deOtro!!.isEmpty())
    }

    @Test
    fun no_avanza_sin_orden_de_estados() = runBlocking {
        val p = publicar()
        // EN_CAMINO sin haber conseguido el producto: fuera de orden.
        assertTrue(repo.marcarEnCamino(p.id) is ResultadoRecepcion.Error)
        assertEquals(EtapaPedido.PUBLICADO, refrescar(p.id).etapa)

        // No puede cancelar el repartidor sin haber aceptado.
        val cancel = repo.cancelarRepartidor(
            idPedido = p.id,
            motivo = MotivosCancelacionRepartidor.REGISTRO_PRODUCTO_NO_DISPONIBLE,
            detalle = ""
        )
        assertTrue(cancel is ResultadoCancelacion.Error)
        assertEquals(EtapaPedido.PUBLICADO, refrescar(p.id).etapa)
    }

    @Test
    fun no_completa_sin_confirmacion_del_solicitante() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")
        repo.marcarConsiguiendo(p.id)
        repo.marcarProductoConseguido(p.id)
        repo.marcarEnCamino(p.id)
        repo.marcarLlegada(p.id)

        // Confirmar antes de la entrega del repartidor: error honesto.
        val antes = repo.confirmarRecepcion(p.id)
        assertTrue(antes is ResultadoRecepcion.Error)

        repo.marcarEntregado(p.id)
        // Aún sin confirmación el pedido NO está completado.
        assertEquals(EtapaPedido.ESPERANDO_CONFIRMACION, refrescar(p.id).etapa)
    }

    @Test
    fun cancelar_repartidor_con_motivo_justificado() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")
        repo.marcarConsiguiendo(p.id)

        val r = repo.cancelarRepartidor(
            idPedido = p.id,
            motivo = MotivosCancelacionRepartidor.REGISTRO_PRODUCTO_NO_DISPONIBLE,
            detalle = ""
        )
        assertTrue(r is ResultadoCancelacion.Ok)

        val tras = refrescar(p.id)
        assertEquals(EtapaPedido.CANCELADO, tras.etapa)
        assertEquals(MotivosCancelacionRepartidor.REGISTRO_PRODUCTO_NO_DISPONIBLE, tras.motivoCancelacion)
        assertEquals(RolCancelacion.REPARTIDOR, tras.canceladoPor)

        // Después de cancelar nadie confirma recepción.
        assertTrue(repo.confirmarRecepcion(p.id) is ResultadoRecepcion.Error)
    }

    @Test
    fun cancelar_repartidor_sin_motivo_invalido() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")

        // "Otro motivo" sin comentario queda rechazado en dominio.
        val r = repo.cancelarRepartidor(
            idPedido = p.id,
            motivo = MotivosCancelacionRepartidor.MOTIVO_OTRO,
            detalle = ""
        )
        assertTrue(r is ResultadoCancelacion.Error)
        assertEquals(EtapaPedido.ACEPTADO, refrescar(p.id).etapa)
    }

    @Test
    fun cancelar_repartidor_en_en_camino_rechazado() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")
        repo.marcarConsiguiendo(p.id)
        repo.marcarProductoConseguido(p.id)
        repo.marcarEnCamino(p.id)

        val r = repo.cancelarRepartidor(
            idPedido = p.id,
            motivo = "Emergencia personal",
            detalle = ""
        )
        assertTrue(r is ResultadoCancelacion.Error)
        assertEquals(EtapaPedido.EN_CAMINO, refrescar(p.id).etapa)
    }

    @Test
    fun doble_toque_en_marcar_no_duplica_efecto() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")

        val primero = repo.marcarConsiguiendo(p.id)
        val segundo = repo.marcarConsiguiendo(p.id)
        assertTrue(primero is ResultadoRecepcion.Ok)
        assertTrue(segundo is ResultadoRecepcion.Error)
        assertEquals(EtapaPedido.CONSIGUIENDO, refrescar(p.id).etapa)
    }

    @Test
    fun store_y_repo_comparten_el_mismo_pedido() = runBlocking {
        val p = publicar()

        // Ninguna de las dos fuentes duplica el pedido.
        assertEquals(1, store.todos().count { it.id == p.id })
        repo.aceptar(p.id, "rep-1")
        refrescar(p.id)
        assertEquals(1, store.todos().count { it.id == p.id })

        // El estado observado por el solicitante es el del repo (sync).
        val visto = store.obtener(p.id)!!
        val remoto = (repo.consultarEstado(p.id) as ResultadoPedidoSolicitante.Publicado).pedido
        assertEquals(remoto.etapa, visto.etapa)
        assertEquals(remoto.idRepartidor, visto.idRepartidor)
        assertNotNull(visto.idRepartidor)
        assertFalse(visto.idRepartidor.isNullOrBlank())
    }

    @Test
    fun cancelar_solicitante_y_repartidor_conviven_en_el_mismo_campo() = runBlocking {
        val p = publicar()
        repo.aceptar(p.id, "rep-1")

        val r = repo.cancelar(
            idPedido = p.id,
            motivo = "Emergencia personal",
            detalle = ""
        )
        assertTrue(r is ResultadoCancelacion.Ok)
        val tras = refrescar(p.id)
        assertEquals(RolCancelacion.SOLICITANTE, tras.canceladoPor)
        assertEquals("Emergencia personal", tras.motivoCancelacion)
    }
}
