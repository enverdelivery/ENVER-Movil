package com.uttt.enverdelivery.app

import com.sun.net.httpserver.HttpServer
import com.uttt.enverdelivery.app.data.estadisticas.EstadisticasPerfil
import com.uttt.enverdelivery.app.data.estadisticas.LibroPenalizaciones
import com.uttt.enverdelivery.app.data.estadisticas.NivelesRol
import com.uttt.enverdelivery.app.data.estadisticas.PuntosProgreso
import com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStoreFactory
import com.uttt.enverdelivery.app.data.pedido.RegistroMarcas
import com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion
import com.uttt.enverdelivery.app.data.remote.DeliveryApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.rescuer.ReputacionRepartidor
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import com.uttt.enverdelivery.app.ui.screens.pedidos.HistorialRepartidor
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

private class RegistroFalso : RegistroMarcas {
    val datos = mutableMapOf<String, Set<String>>()
    override fun cargar(cuenta: String, tipo: String) = datos["$tipo|$cuenta"].orEmpty()
    override fun agregar(cuenta: String, tipo: String, idPedido: String) {
        datos["$tipo|$cuenta"] = datos["$tipo|$cuenta"].orEmpty() + idPedido
    }
}

private fun ped(id: String, etapa: EtapaPedido, actualizado: String? = null) =
    PedidoSolicitante(id, "", "c", "t-$id", tarifa = "10", etapa = etapa, esDemo = false, actualizadoEn = actualizado)

/** Punto 3: solo una entrega finalizada con éxito suma. */
class ConteoEntregasTest {
    private val ahora = EstadisticasPerfil.let { com.uttt.enverdelivery.app.data.estadisticas.RachaEntregas.epochMs("2026-12-07T20:00:00Z")!! }

    private fun entregas(vararg p: PedidoSolicitante) = EstadisticasPerfil.calcular(emptyList(), p.toList(), ahora).entregasCompletadas

    @Test fun una_completada_y_una_cancelada_son_una_entrega() {
        assertEquals(1, entregas(ped("1", EtapaPedido.COMPLETADO), ped("2", EtapaPedido.CANCELADO)))
    }
    @Test fun pendiente_aceptado_en_curso_y_cancelado_no_suman() {
        for (e in EtapaPedido.values().filter { it != EtapaPedido.COMPLETADO }) assertEquals(e.name, 0, entregas(ped("1", e)))
    }
    @Test fun duplicados_y_actualizaciones_repetidas_cuentan_una_vez() {
        assertEquals(1, entregas(ped("1", EtapaPedido.COMPLETADO, "2026-12-07T10:00:00Z"), ped("1", EtapaPedido.COMPLETADO, "2026-12-07T10:05:00Z")))
        // Un pedido que aparece primero completado y luego cancelado en la misma lista no se infla.
        assertEquals(1, entregas(ped("1", EtapaPedido.COMPLETADO), ped("1", EtapaPedido.CANCELADO).copy(id = "1")))
    }
    @Test fun las_listas_de_ambos_roles_no_se_mezclan() {
        val r = EstadisticasPerfil.calcular(
            solicitados = listOf(ped("a", EtapaPedido.COMPLETADO), ped("b", EtapaPedido.COMPLETADO), ped("c", EtapaPedido.CANCELADO)),
            entregados = listOf(ped("x", EtapaPedido.COMPLETADO), ped("y", EtapaPedido.CANCELADO)), ahoraMs = ahora)
        assertEquals(1, r.entregasCompletadas); assertEquals(2, r.rescatesPedidos)
    }
    @Test fun el_conteo_depende_del_estado_del_servidor_no_de_las_fechas() {
        assertEquals(0, entregas(ped("1", EtapaPedido.CANCELADO, "2026-12-07T10:00:00Z")))
        assertEquals(1, entregas(ped("1", EtapaPedido.COMPLETADO, null)))
    }
}

/** Puntos 5: puntuación de progreso, penalizaciones y niveles. */
class PuntosProgresoTest {
    private fun pen(id: String, etapa: EtapaPedido, rol: RolEstadistica = RolEstadistica.SOLICITANTE) =
        PuntosProgreso.nuevaPenalizacion(id, rol, etapa, "Cancelación tras aceptar")

    @Test fun la_penalizacion_depende_de_la_etapa_y_siempre_esta_entre_10_y_20() {
        assertNull(pen("1", EtapaPedido.PUBLICADO)); assertNull(pen("1", EtapaPedido.COMPLETADO)); assertNull(pen("1", EtapaPedido.CANCELADO))
        assertEquals(10, pen("1", EtapaPedido.ACEPTADO)!!.puntos)
        assertEquals(15, pen("1", EtapaPedido.EN_CAMINO)!!.puntos)
        assertEquals(20, pen("1", EtapaPedido.LLEGUE)!!.puntos)
        assertEquals(20, pen("1", EtapaPedido.ESPERANDO_CONFIRMACION)!!.puntos)
        for (e in EtapaPedido.values()) PuntosProgreso.penalizacionPorEtapa(e)?.let { assertTrue(it in 10..20) }
        assertNull(PuntosProgreso.nuevaPenalizacion("", RolEstadistica.SOLICITANTE, EtapaPedido.ACEPTADO, "x"))
    }

    @Test fun sube_y_baja_de_nivel_sin_pasar_de_los_limites() {
        val r = RolEstadistica.REPARTIDOR
        assertEquals(1, PuntosProgreso.nivel(9, emptyList(), r)); assertEquals(2, PuntosProgreso.nivel(10, emptyList(), r))
        val p = listOf(pen("a", EtapaPedido.EN_CAMINO, r)!!)
        assertEquals("25 éxitos − 15 = 10 → nivel 2", 2, PuntosProgreso.nivel(25, p, r))
        assertEquals("sin penalizar sería nivel 3", 3, PuntosProgreso.nivel(25, emptyList(), r))
        assertEquals("no baja de 0 ni del nivel 1", 1, PuntosProgreso.nivel(5, listOf(pen("b", EtapaPedido.LLEGUE, r)!!), r))
        assertEquals(0, PuntosProgreso.puntos(5, listOf(pen("b", EtapaPedido.LLEGUE, r)!!), r))
        assertEquals(10, PuntosProgreso.nivel(500, emptyList(), r))
    }

    @Test fun una_penalizacion_no_se_aplica_dos_veces_ni_cruza_de_rol() {
        val s = RolEstadistica.SOLICITANTE
        val una = pen("a", EtapaPedido.ACEPTADO, s)!!
        assertEquals(20, PuntosProgreso.puntos(30, listOf(una, una, una.copy(puntos = 20)), s))
        assertEquals("no afecta al otro rol", 30, PuntosProgreso.puntos(30, listOf(una), RolEstadistica.REPARTIDOR))
    }

    @Test fun el_libro_es_idempotente_persistente_y_por_cuenta() {
        val reg = RegistroFalso()
        val libro = LibroPenalizaciones(reg)
        val p = pen("a", EtapaPedido.EN_CAMINO)!!
        assertTrue(libro.registrar("sub:1", p)); assertFalse(libro.registrar("sub:1", p))
        assertEquals(1, LibroPenalizaciones(reg).listar("sub:1").size) // «otra sesión» con el mismo registro
        assertEquals(p, LibroPenalizaciones(reg).listar("sub:1").single())
        assertTrue(libro.listar("sub:2").isEmpty())
        assertFalse(libro.registrar(null, p)); assertTrue(libro.listar(null).isEmpty())
        reg.datos["penalizacion|sub:3"] = setOf("x|ROL_RARO|ACEPTADO|10|m", "y|SOLICITANTE|ACEPTADO|99|m", "basura")
        assertTrue("registros corruptos o fuera de rango se ignoran", libro.listar("sub:3").isEmpty())
    }

    @Test fun el_perfil_aplica_la_misma_regla_que_la_pantalla_de_calidad() {
        val entregas = (1..12).map { ped("e$it", EtapaPedido.COMPLETADO) } + ped("c", EtapaPedido.CANCELADO)
        val p = listOf(pen("z", EtapaPedido.ACEPTADO, RolEstadistica.REPARTIDOR)!!)
        val perfil = EstadisticasPerfil.calcular(emptyList(), entregas, 1L, penalizaciones = p)
        val calidad = ReputacionRepartidor.resumir(entregas, p)
        assertEquals(perfil.puntosRepartidor, calidad.puntos); assertEquals(perfil.nivelRepartidor, calidad.nivel)
        assertEquals(2, calidad.puntos); assertEquals(1, calidad.nivel)
        assertEquals(NivelesRol.umbral(2), calidad.puntosSiguienteNivel)
    }

    @Test fun calidad_separa_estrellas_de_puntos_y_no_inventa() {
        val vacio = ReputacionRepartidor.resumir(emptyList(), emptyList())
        assertEquals(0, vacio.puntos); assertNull(vacio.tasaCumplimiento); assertNull(vacio.valoracion)
        assertEquals(4.7, ReputacionRepartidor.resumir(emptyList(), emptyList(), 4.7).valoracion!!, 0.0)
        assertNull(ReputacionRepartidor.resumir(emptyList(), emptyList(), 0.0).valoracion)
        assertNull(ReputacionRepartidor.resumir(emptyList(), emptyList(), 7.0).valoracion)
        assertEquals("las estrellas no mueven los puntos", 0, ReputacionRepartidor.resumir(emptyList(), emptyList(), 5.0).puntos)
        val dup = ReputacionRepartidor.resumir(listOf(ped("1", EtapaPedido.COMPLETADO), ped("1", EtapaPedido.COMPLETADO)), emptyList())
        assertEquals(1, dup.entregasCompletadas)
        assertEquals(1.0, dup.tasaCumplimiento!!, 0.0)
    }

    @Test fun cancelar_antes_de_aceptar_o_con_error_no_registra() {
        val src = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/data/estadisticas/PuntosProgreso.kt").readText()
        assertTrue(src.contains("resultado != com.uttt.enverdelivery.app.data.pedido.ResultadoCancelacion.Ok"))
        assertNull(pen("1", EtapaPedido.PUBLICADO))
    }
}

/** Punto 6: historial por rol y valoración única. */
class HistorialPorRolTest {
    @Test fun agrupa_las_entregas_del_repartidor_sin_duplicar() {
        val g = HistorialRepartidor.agrupar(listOf(ped("1", EtapaPedido.COMPLETADO), ped("1", EtapaPedido.COMPLETADO),
            ped("2", EtapaPedido.CANCELADO), ped("3", EtapaPedido.EN_CAMINO), ped("", EtapaPedido.COMPLETADO)))
        assertEquals(listOf("1"), g.completadas.map { it.id }); assertEquals(listOf("2"), g.canceladas.map { it.id })
        assertEquals(listOf("3"), g.enCurso.map { it.id })
    }

    @Test fun el_repartidor_nunca_recibe_las_pantallas_del_solicitante() {
        fun f(r: String) = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$r").readText()
        val scaffold = f("ui/components/navigation/MainScaffold.kt")
        assertTrue(scaffold.contains("modoInicio == ModoInicio.REPARTIDOR && pedidoSeleccionado == null"))
        assertTrue(scaffold.contains("PedidosRepartidorScreen"))
        val repartidor = f("ui/screens/pedidos/PedidosRepartidorScreen.kt") + f("ui/screens/rescuer/RescuerDetalleCompletadoScreen.kt")
        for (prohibido in listOf("CalificacionScreen", "RecepcionScreen", "Recibiste todo en orden", "Califica tu experiencia", "Confirma y envía"))
            assertFalse(prohibido, repartidor.contains(prohibido))
        assertTrue(f("ui/screens/rescuer/RescuerDetalleCompletadoScreen.kt").contains("DetallePedidoSolicitanteCard"))
    }

    @Test fun la_valoracion_enviada_sobrevive_al_reinicio_y_es_por_cuenta() {
        val reg = RegistroFalso()
        val a = PedidoSolicitanteStoreFactory.crear(null, Identidad("Ana", "ana@uttt.edu.mx"), reg)
        assertFalse(a.calificacionYaEnviada("p1"))
        a.marcarCalificacionEnviada("p1")
        val trasReinicio = PedidoSolicitanteStoreFactory.crear(null, Identidad("Ana", "ana@uttt.edu.mx"), reg)
        assertTrue(trasReinicio.calificacionYaEnviada("p1"))
        assertFalse(PedidoSolicitanteStoreFactory.crear(null, Identidad("Beto", "beto@uttt.edu.mx"), reg).calificacionYaEnviada("p1"))
        assertFalse("un pedido no valorado sigue pudiendo valorarse", trasReinicio.calificacionYaEnviada("p2"))
    }

    @Test fun el_servidor_que_ya_tiene_la_valoracion_se_traduce_a_yaregistrada_y_otros_errores_no() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var respuesta = 409 to """{"code":"rating_already_exists"}"""
        server.createContext("/") { ex ->
            val b = respuesta.second.toByteArray(); ex.requestBody.readBytes()
            ex.sendResponseHeaders(respuesta.first, b.size.toLong()); ex.responseBody.use { it.write(b) }; ex.close()
        }
        server.start()
        try {
            val http = EnverHttp("http://127.0.0.1:${server.address.port}", allowInsecureHttpForTests = true)
            val repo = ApiPedidoSolicitanteRepository(deliveryApi = DeliveryApi(http), tokenProvider = { "t" })
            runBlocking {
                assertEquals(ResultadoCalificacion.YaRegistrada, repo.calificar("p1", 5, emptySet(), "ok"))
                respuesta = 409 to """{"code":"order_state_conflict"}"""
                assertTrue(repo.calificar("p1", 5, emptySet(), "ok") is ResultadoCalificacion.Error)
                respuesta = 201 to """{"id":"r1","orderId":"p1","score":5}"""
                assertEquals(ResultadoCalificacion.Ok, repo.calificar("p1", 5, emptySet(), "ok"))
                assertTrue("fuera de 1..5 ni se envía", repo.calificar("p1", 0, emptySet(), "") is ResultadoCalificacion.Error)
            }
        } finally { server.stop(0) }
    }
}

/** Punto 7: la sesión depende del token de 900 s (sin refresh en el contrato). */
class PersistenciaSesionTest {
    private class Mem : TokenStorage {
        var s: Session? = null; var id: Identidad? = null
        override fun save(session: Session) { s = session }
        override fun load() = s
        override fun clearSession() { s = null }
        override fun clear() { s = null; id = null }
        override fun saveIdentity(fullName: String, email: String, id: String) { this.id = Identidad(fullName, email) }
        override fun loadIdentity() = id
        override fun clearIdentity() { id = null }
    }

    @Test fun reabrir_la_app_conserva_la_sesion_mientras_el_token_no_expire() {
        var ahora = 1_000_000L
        val almacen = Mem()
        SessionManager(almacen) { ahora }.guardarSesion("tok", 900)
        ahora += 899_000L
        val reabierta = SessionManager(almacen) { ahora } // proceso nuevo, mismo almacenamiento
        assertEquals("tok", reabierta.tokenActual()); assertTrue(reabierta.haySesion())
    }

    @Test fun al_expirar_el_token_de_900s_la_sesion_se_limpia_sin_simular_estar_autenticado() {
        var ahora = 1_000_000L
        val almacen = Mem()
        val m = SessionManager(almacen) { ahora }
        m.guardarSesion("tok", 900)
        ahora += 900_000L
        assertNull(m.tokenActual()); assertFalse(m.haySesion()); assertNull(almacen.s)
    }

    @Test fun solo_cerrar_sesion_o_un_401_la_terminan_antes() {
        var ahora = 0L
        val m = SessionManager(Mem()) { ahora }
        m.guardarSesion("tok", 900)
        ahora += 600_000L // segundo plano / bloqueo: no la cierra
        assertTrue(m.haySesion())
        val ctx = checkNotNull(m.capturarOperacion())
        assertFalse(m.invalidarPorHttp(ctx, 403)); assertFalse(m.invalidarPorHttp(ctx, 503)); assertTrue(m.haySesion())
        assertTrue(m.invalidarPorHttp(ctx, 401)); assertFalse(m.haySesion())
        m.guardarSesion("otro", 900); m.cerrarSesionLocal(); assertFalse(m.haySesion())
    }

    @Test fun al_cerrar_sesion_no_queda_la_identidad_de_la_cuenta_anterior() {
        val almacen = Mem()
        val m = SessionManager(almacen) { 0L }
        m.guardarSesion("tok", 900); almacen.saveIdentity("Ana", "ana@uttt.edu.mx", "1")
        m.cerrarSesionLocal()
        assertNull(m.identidad()); assertNull(almacen.s)
    }

    @Test fun el_contrato_no_ofrece_refresh_y_el_codigo_no_guarda_contrasenas() {
        val base = File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/data")
        val codigo = base.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse(codigo.contains("refreshToken")); assertFalse(codigo.contains("auth/refresh"))
        assertFalse("la contraseña nunca se persiste", Regex("""(save|put)\w*\([^)]*password""", RegexOption.IGNORE_CASE).containsMatchIn(
            File(base, "session").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }))
    }
}
