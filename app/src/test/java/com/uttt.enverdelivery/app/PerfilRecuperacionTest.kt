package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.data.remote.TransporteHttp
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.data.rescuer.LecturaPerfil
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil.Resultado
import com.uttt.enverdelivery.app.data.rescuer.leerPerfilServidor
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.Session
import com.uttt.enverdelivery.app.data.session.SessionManager
import com.uttt.enverdelivery.app.data.session.TokenStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Teléfono y lectura de Perfil con transporte doble: no acredita el PATCH real en Android. */
class PerfilRecuperacionTest {
    @Test
    fun guarda_el_telefono_con_patch_exacto_tras_releer_y_fuera_del_hilo_llamador() = runBlocking<Unit> {
        val f = Fixture()
        f.responder(200, perfil(null))
        f.responder(200, perfil(NUEVO))
        val llamador = Thread.currentThread()
        assertEquals(Resultado.Guardado, f.telefono.guardar("  $NUEVO "))
        assertEquals(listOf("GET", "PATCH"), f.metodos())
        assertEquals("""{"phone":"$NUEVO"}""", f.llamadas.last().body)
        assertTrue(f.llamadas.all { it.path == UsersApi.USERS_ME_PATH && it.token == TOKEN })
        assertTrue(f.llamadas.none { it.hilo === llamador })
    }

    @Test
    fun telefono_ausente_o_invalido_no_abre_red() = runBlocking<Unit> {
        val f = Fixture()
        for (entrada in listOf("", "   ", "5512345678", "+0123", "+1", "+12 34", "+1234567890123456", "+12a")) {
            assertEquals(Resultado.FormatoInvalido, f.telefono.guardar(entrada))
        }
        assertTrue(f.llamadas.isEmpty())
    }

    @Test
    fun telefono_ya_guardado_no_se_reescribe() = runBlocking<Unit> {
        val f = Fixture()
        f.responder(200, perfil(NUEVO))
        assertEquals(Resultado.Guardado, f.telefono.guardar(NUEVO))
        assertEquals(listOf("GET"), f.metodos())
    }

    @Test
    fun rechazo_400_no_se_da_por_guardado() = runBlocking<Unit> {
        val f = Fixture()
        f.responder(200, perfil(null))
        f.responder(400, """{"code":"validation_failed"}""")
        val r = f.telefono.guardar(NUEVO) as Resultado.Rechazado
        assertEquals(TipoProblema.VALIDACION, r.problema.tipo)
        assertEquals(listOf("GET", "PATCH"), f.metodos())
    }

    @Test
    fun resultado_incierto_respeta_la_espera_y_se_concilia_leyendo_sin_repetir_patch() = runBlocking<Unit> {
        val f = Fixture()
        f.responder(200, perfil(null))
        f.responder(503, "")
        assertTrue(f.telefono.guardar(NUEVO) is Resultado.NoConfirmado)
        assertTrue(f.telefono.guardar(NUEVO) is Resultado.Espera)
        assertEquals(2, f.llamadas.size)
        f.ns += 5_000_000_000
        f.responder(200, perfil(NUEVO))
        assertEquals(Resultado.Guardado, f.telefono.guardar(NUEVO))
        assertEquals(listOf("GET", "PATCH", "GET"), f.metodos())
    }

    @Test
    fun un_200_que_no_refleja_el_valor_no_se_da_por_guardado() = runBlocking<Unit> {
        val f = Fixture()
        f.responder(200, perfil(null))
        f.responder(200, perfil(null))
        f.responder(200, perfil(null))
        assertTrue(f.telefono.guardar(NUEVO) is Resultado.NoConfirmado)
        assertEquals(listOf("GET", "PATCH", "GET"), f.metodos())
    }

    @Test
    fun un_401_cierra_la_sesion_vigente_y_un_403_la_conserva() = runBlocking<Unit> {
        for (status in listOf(401, 403)) {
            val f = Fixture()
            f.responder(200, perfil(null))
            f.responder(status, "")
            val r = f.telefono.guardar(NUEVO)
            if (status == 401) assertEquals(Resultado.SesionRechazada, r) else assertTrue(r is Resultado.Rechazado)
            assertEquals(status == 403, f.sesiones.haySesion())
        }
    }

    @Test
    fun sesion_expirada_no_abre_red() = runBlocking<Unit> {
        val f = Fixture()
        f.reloj = 120_000
        assertEquals(Resultado.SesionNoVigente, f.telefono.guardar(NUEVO))
        assertTrue(f.llamadas.isEmpty())
        assertFalse(f.sesiones.haySesion())
    }

    @Test
    fun doble_pulsacion_envia_un_solo_patch() = runBlocking<Unit> {
        val f = Fixture()
        val dentro = CompletableDeferred<Unit>()
        val soltar = CountDownLatch(1)
        f.responder(200, perfil(null)) {
            dentro.complete(Unit)
            soltar.await(5, TimeUnit.SECONDS)
        }
        f.responder(200, perfil(NUEVO))
        val primera = async(Dispatchers.Default) { f.telefono.guardar(NUEVO) }
        dentro.await()
        assertEquals(Resultado.EnCurso, f.telefono.guardar(NUEVO))
        soltar.countDown()
        assertEquals(Resultado.Guardado, primera.await())
        assertEquals(listOf("GET", "PATCH"), f.metodos())
    }

    @Test
    fun perfil_se_lee_fuera_del_hilo_llamador_y_solo_el_servidor_confirma_elegibilidad() = runBlocking<Unit> {
        val llamador = Thread.currentThread()
        for ((status, body, esperado) in listOf(
            Triple(200, """{"rescuerEnabled":true}""", true),
            Triple(200, """{"rescuerEnabled":false}""", false),
            Triple(503, "", null),
            Triple(200, "<html>", null)
        )) {
            val f = Fixture()
            // El perfil dice true a propósito: la elegibilidad sale solo de rescuer-status.
            f.responder(200, """{"id":"$ID","rescuerEnabled":true}""")
            f.responder(status, body)
            val leida = leerPerfilServidor(f.usuarios, f.sesiones, f.sesiones.capturarOperacion()!!) as LecturaPerfil.Leida
            assertEquals(esperado, leida.elegibilidad)
            assertTrue(f.llamadas.none { it.hilo === llamador })
        }
        val rechazada = Fixture()
        rechazada.responder(401, "")
        assertEquals(LecturaPerfil.SesionRechazada,
            leerPerfilServidor(rechazada.usuarios, rechazada.sesiones, rechazada.sesiones.capturarOperacion()!!))
        assertFalse(rechazada.sesiones.haySesion())
    }

    private fun perfil(telefono: String?) =
        """{"id":"$ID","phone":${telefono?.let { "\"$it\"" } ?: "null"}}"""

    private class Llamada(val metodo: String, val path: String, val body: String?, val token: String?, val hilo: Thread)

    private class Fixture : TransporteHttp {
        var ns = 0L
        var reloj = 0L
        val llamadas = ConcurrentLinkedQueue<Llamada>()
        private val respuestas = ConcurrentLinkedQueue<Pair<EnverHttp.Respuesta, () -> Unit>>()
        val sesiones = SessionManager(Memoria(), clock = { reloj }).apply { guardarSesion(TOKEN, 60) }
        val usuarios = UsersApi(this)
        val telefono = TelefonoPerfil(usuarios, sesiones, sesiones.capturarOperacion()!!, nanoTime = { ns })

        fun responder(status: Int, body: String, antes: () -> Unit = {}) {
            val resultado = if (status in 200..299) AuthApi.Resultado.Ok(status, body)
            else AuthApi.Resultado.Http(status, body)
            respuestas += EnverHttp.Respuesta(resultado) to antes
        }

        fun metodos() = llamadas.map { it.metodo }

        private fun atender(metodo: String, path: String, body: String?, token: String?): EnverHttp.Respuesta {
            llamadas += Llamada(metodo, path, body, token, Thread.currentThread())
            val (respuesta, antes) = checkNotNull(respuestas.poll()) { "Petición no prevista: $metodo $path" }
            antes()
            return respuesta
        }

        override fun get(op: String, path: String, accessToken: String?) = atender("GET", path, null, accessToken)
        override fun post(op: String, path: String, jsonBody: String?, accessToken: String?, extras: Map<String, String>) =
            atender("POST", path, jsonBody, accessToken)
        override fun put(op: String, path: String, jsonBody: String?, accessToken: String?, extras: Map<String, String>) =
            atender("PUT", path, jsonBody, accessToken)
        override fun patch(op: String, path: String, jsonBody: String?, accessToken: String?) =
            atender("PATCH", path, jsonBody, accessToken)
        override fun delete(op: String, path: String, accessToken: String?) = atender("DELETE", path, null, accessToken)
    }

    private class Memoria : TokenStorage {
        private var sesion: Session? = null
        override fun save(session: Session) { sesion = session }
        override fun load() = sesion
        override fun clearSession() { sesion = null }
        override fun clear() = clearSession()
        override fun saveIdentity(fullName: String, email: String, id: String) = Unit
        override fun loadIdentity(): Identidad? = null
        override fun clearIdentity() = Unit
    }

    private companion object {
        const val TOKEN = "fixture-bearer"
        const val ID = "00000000-0000-0000-0000-000000000002"
        const val NUEVO = "+990000000000"
    }
}
