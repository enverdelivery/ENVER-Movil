package com.uttt.enverdelivery.app

import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto
import com.uttt.enverdelivery.app.data.remote.MensajesFoto
import com.uttt.enverdelivery.app.data.remote.MediaApi
import com.uttt.enverdelivery.app.data.remote.OperacionHttp
import com.uttt.enverdelivery.app.data.remote.ProblemaOperacionHttp
import com.uttt.enverdelivery.app.data.remote.ConflictoHttp
import com.uttt.enverdelivery.app.data.remote.TipoProblema
import com.uttt.enverdelivery.app.security.SecurityTestSupport
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FotoObligatoriaTest {
    private fun fuente(ruta: String) =
        File(SecurityTestSupport.srcMain, "java/com/uttt.enverdelivery/app/$ruta").readText()

    private fun fallo(tipo: TipoProblema, http: Int?, conflicto: ConflictoHttp? = null) =
        MediaApi.Resultado.Fallo(ProblemaOperacionHttp(tipo, http, conflicto, null, OperacionHttp.SUBIR_MEDIA))

    @Test
    fun una_foto_de_50_megapixeles_se_reduce_a_una_muestra_que_cabe_en_el_contrato() {
        // 8160x6120 (S24): muestreo 4 → 2040x1530; escala final a 1600.
        assertEquals(4, PreparadorFoto.muestreo(8160, 6120))
        assertEquals(1, PreparadorFoto.muestreo(1200, 900))
        assertEquals(1f, PreparadorFoto.escala(1200, 900), 0f)
        assertEquals(1600f / 2040f, PreparadorFoto.escala(2040, 1530), 0.0001f)
        assertEquals(1, PreparadorFoto.muestreo(0, 0))
    }

    @Test
    fun la_moderacion_o_formato_rechazado_se_distingue_de_un_fallo_de_red() {
        val moderada = fallo(TipoProblema.CONFLICTO, 409, ConflictoHttp.MEDIA)
        assertTrue(MensajesFoto.requiereOtraFoto(moderada))
        assertEquals(MensajesFoto.RECHAZADA, MensajesFoto.de(moderada))
        val invalida = fallo(TipoProblema.VALIDACION, 400)
        assertEquals(MensajesFoto.RECHAZADA, MensajesFoto.de(invalida))
        assertEquals(MensajesFoto.DEMASIADO_GRANDE, MensajesFoto.de(fallo(TipoProblema.VALIDACION, 413)))
        for (t in listOf(TipoProblema.RED, TipoProblema.INDISPONIBLE, TipoProblema.SERVIDOR, TipoProblema.LIMITE)) {
            val r = fallo(t, null)
            assertFalse(MensajesFoto.requiereOtraFoto(r))
            assertEquals(MensajesFoto.REINTENTAR, MensajesFoto.de(r))
        }
        assertEquals(MensajesFoto.VENCIDA, MensajesFoto.de(MediaApi.Resultado.ReservaVencida))
        assertEquals(MensajesFoto.INESPERADA, MensajesFoto.de(MediaApi.Resultado.RespuestaInvalida))
        assertEquals(MensajesFoto.NO_DISPONIBLE, MensajesFoto.de(null))
    }

    @Test
    fun el_flujo_permite_publicar_sin_foto_y_usa_el_id_del_servidor() {
        assertTrue(fuente("ui/screens/createorder/CreateOrderStep4Screen.kt").contains("Publicar sin foto"))
        assertTrue(fuente("ui/components/navigation/MainScaffold.kt").contains("AdjuntoPublicacion.SinFoto"))
        val paso1 = fuente("ui/screens/createorder/CreateOrderFlowScreen.kt")
        assertFalse(paso1.contains("fotoOk"))
        assertTrue(paso1.contains("Foto del producto (opcional)"))
        assertTrue(paso1.contains("ImportadorFoto.copiar"))
        assertTrue(fuente("ui/components/navigation/MainScaffold.kt").contains("PreparadorFoto.preparar"))
        assertTrue(fuente("data/OrdersRepository.kt").contains("MensajesFoto.de(subida)"))
        // La URL de la foto es la del servidor (OrderDetail.imageUrl), no una ruta local.
        assertTrue(fuente("data/pedido/PedidoSolicitanteRepository.kt").contains("imageUrl = imageUrl?.takeIf"))
    }
}
