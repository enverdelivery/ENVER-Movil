package com.uttt.enverdelivery.app.data

import com.uttt.enverdelivery.app.data.pedido.AdjuntoPublicacion
import com.uttt.enverdelivery.app.data.pedido.EstadosBackend
import com.uttt.enverdelivery.app.data.pedido.IntencionPublicacion
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.UbicacionPedido
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.CamposCreacion
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.MediaApi
import com.uttt.enverdelivery.app.data.remote.OrdersApi
import com.uttt.enverdelivery.app.data.remote.PlazoHttp
import com.uttt.enverdelivery.app.data.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.UUID
import java.math.BigInteger
import kotlin.coroutines.coroutineContext

internal sealed interface ResultadoPedido {
    class Exito(val id: String) : ResultadoPedido
    class Rechazado(val mensaje: String) : ResultadoPedido
    class Incierto(val permiteReenvio: Boolean, val permiteLecturaPropia: Boolean, val segundosRestantes: BigInteger) : ResultadoPedido
    data object Conflicto : ResultadoPedido
    data object SesionNoVigente : ResultadoPedido
    data object NoDisponible : ResultadoPedido
}

class OrdersRepository(
    private val api: EnverApiV1,
    private val sesion: SessionManager,
    private val pedidos: OrdersApi,
    private val media: MediaApi? = null,
    private val nanoTime: () -> Long = System::nanoTime
) {
    internal fun nuevaPublicacion(contexto: SessionManager.ContextoOperacion): Publicacion = Publicacion(contexto)

    /** Una instancia efímera por flujo. Nunca reconstruye una escritura pendiente. */
    internal inner class Publicacion(private val contexto: SessionManager.ContextoOperacion) {
        private val guard = Mutex()
        private var intencion: IntencionPublicacion? = null
        private var idConocido: UUID? = null
        private var reenviado = false
        private var lecturaRealizada = false
        private var confirmado: ResultadoPedido.Exito? = null
        private var revisionRequerida = false
        private var conflicto = false
        private var plazo: PlazoHttp? = null

        suspend fun publicar(
            pedido: PedidoSolicitante,
            adjunto: AdjuntoPublicacion,
            adjuntoRevisado: Boolean = false
        ): ResultadoPedido = operar {
            if (confirmado != null) return@operar ResultadoPedido.NoDisponible
            if (conflicto || intencion != null) return@operar estado()
            if (revisionRequerida && !adjuntoRevisado) {
                return@operar ResultadoPedido.Rechazado("Revisa el adjunto antes de volver a publicar.")
            }
            UbicacionPedido.validarTextoUbicacion(pedido.ubicacionEntrega, pedido.direccionCampus)?.let {
                return@operar ResultadoPedido.Rechazado(it)
            }
            // Capa de datos: la regla local no depende de que la pantalla la haya aplicado.
            listOf(pedido.titulo, pedido.detalles, pedido.ubicacionEntrega).firstNotNullOfOrNull {
                com.uttt.enverdelivery.app.data.moderacion.ModeracionTexto.error(it)
            }?.let { return@operar ResultadoPedido.Rechazado(it) }
            val idMedia = when (adjunto) {
                AdjuntoPublicacion.SinFoto -> null
                is AdjuntoPublicacion.ConFoto -> {
                    val subida = media?.reservarYSubir(contexto, adjunto.foto)
                    coroutineContext.ensureActive()
                    if (!sesion.esVigente(contexto)) return@operar ResultadoPedido.SesionNoVigente
                    (subida as? MediaApi.Resultado.Confirmada)?.mediaId ?: run {
                        val tecnico = media?.ultimoDiagnostico
                        tecnico?.let { com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.diagnostico("subida de foto fallida: $it") }
                        return@operar rechazar(com.uttt.enverdelivery.app.data.remote.MensajesFoto.de(subida))
                    }
                }
            }
            val congelada = IntencionPublicacion.congelar(pedido, idMedia)
            if (congelada.longitudPayload > 24_576) return@operar rechazar("Reduce el tamaño de los datos del pedido.")
            enviar(congelada, reenvio = false)
        }

        /** Acción expresa, disponible una sola vez y solo si aún no hay ID confiable. */
        suspend fun reenviar(): ResultadoPedido = operar {
            val pendiente = intencion
            if (pendiente == null || confirmado != null || conflicto || idConocido != null || reenviado || enEspera()) {
                return@operar estado()
            }
            enviar(pendiente, reenvio = true)
        }

        /** Nunca busca una intención por título/datos parecidos en mine. */
        suspend fun conciliar(): ResultadoPedido = operar {
            val id = idConocido?.toString()
            val pendiente = intencion
            if (id == null || pendiente == null || confirmado != null || conflicto || lecturaRealizada || enEspera()) {
                return@operar estado()
            }
            val detalle = leer { token ->
                lecturaRealizada = true
                pedidos.leerDetalleExacto(token, id)
            } ?: return@operar ResultadoPedido.SesionNoVigente
            val ok = detalle.resultado as? AuthApi.Resultado.Ok
            val campos = CamposCreacion.leer(ok?.body)
            if (detalle.httpStatus != 200 || ok?.code != 200 || detalle.lecturaFallida || campos == null ||
                IntencionPublicacion.uuid(campos.texto("id")) != idConocido || !detalleValido(campos, pendiente)) {
                return@operar estado()
            }
            var cursor: String? = null
            val vistos = mutableSetOf<String>()
            repeat(10) {
                val pagina = leer { pedidos.leerVinculoAviso(it, true, cursor) }
                    ?: return@operar ResultadoPedido.SesionNoVigente
                val vinculo = pedidos.vinculoDeAviso(pagina, id) ?: return@operar estado()
                if (vinculo.encontrado) return@operar confirmar(id)
                cursor = vinculo.cursor?.takeIf(vistos::add) ?: return@operar estado()
            }
            estado()
        }

        private suspend fun enviar(pendiente: IntencionPublicacion, reenvio: Boolean): ResultadoPedido {
            coroutineContext.ensureActive()
            val r = sesion.despacharSiVigente(contexto) {
                intencion = pendiente // incluso si se cancela una vez admitida la escritura
                if (reenvio) reenviado = true
                api.crearPedido(it, pendiente)
            } ?: return ResultadoPedido.SesionNoVigente
            if (sesion.invalidarPorHttp(contexto, r.httpStatus) || !sesion.esVigente(contexto)) {
                return ResultadoPedido.SesionNoVigente
            }
            val campos = CamposCreacion.leer(r.body)
            val code = campos?.texto("code")
            if (r.httpStatus == 409 && code == "idempotency_conflict") conflicto = true
            val http = r.httpStatus
            var idConfirmado: UUID? = null
            if (http == 200 || http == 201) {
                val idCuerpo = IntencionPublicacion.uuid(campos?.texto("id"))
                if (r.idLocation == null || idCuerpo == null || r.idLocation == idCuerpo) {
                    idConocido = r.idLocation ?: idCuerpo
                    if (idCuerpo != null && campos != null && detalleValido(campos, pendiente)) idConfirmado = idCuerpo
                }
            }
            val espera = r.retryAfter ?: BigInteger.valueOf(5).takeIf { http == null || http in setOf(429, 500, 503) }
            plazo = espera?.let { PlazoHttp(it, nanoTime()) }
            // Un rechazo del replay no prueba por sí solo que el primer envío no se aplicó.
            if (!reenvio && !conflicto && (http in setOf(400, 403, 404, 413, 415) ||
                    http == 409 && code == "media_not_usable")) {
                val rechazo = rechazar(if (code == "media_not_usable") "La foto ya no se puede adjuntar. Revisa el adjunto."
                    else "El servidor rechazó el pedido. Revisa los datos y el adjunto.")
                coroutineContext.ensureActive()
                return rechazo
            }
            coroutineContext.ensureActive()
            if (idConfirmado != null) return confirmar(idConfirmado.toString())
            return estado()
        }

        private fun detalleValido(d: CamposCreacion, pendiente: IntencionPublicacion): Boolean =
            EstadosBackend.aEtapa(d.texto("status")) != null && !d.texto("category").isNullOrBlank() &&
                !d.texto("title").isNullOrBlank() && d.texto("cost")?.toBigDecimalOrNull()?.signum() == 1 &&
                !d.texto("deliveryTime").isNullOrBlank() && if (pendiente.mediaId == null) d.nuloOAusente("mediaId")
                else IntencionPublicacion.uuid(d.texto("mediaId")) == pendiente.mediaId

        private suspend fun leer(peticion: (String) -> EnverHttp.Respuesta): EnverHttp.Respuesta? {
            coroutineContext.ensureActive()
            val r = sesion.despacharSiVigente(contexto, peticion) ?: return null
            sesion.invalidarPorHttp(contexto, r.httpStatus)
            coroutineContext.ensureActive()
            return r.takeIf { sesion.esVigente(contexto) }
        }

        private fun rechazar(mensaje: String): ResultadoPedido {
            revisionRequerida = true
            intencion = null
            reenviado = false
            plazo = null
            return ResultadoPedido.Rechazado(mensaje)
        }

        private fun confirmar(id: String): ResultadoPedido =
            ResultadoPedido.Exito(id).let { exito ->
                if (sesion.aplicarSiVigente(contexto) { confirmado = exito; intencion = null }) exito
                else ResultadoPedido.SesionNoVigente
            }

        private fun segundosRestantes(): BigInteger = plazo?.restantes(nanoTime()) ?: BigInteger.ZERO
        private fun enEspera(): Boolean = segundosRestantes().signum() > 0

        private fun estado(): ResultadoPedido = when {
            confirmado != null -> checkNotNull(confirmado)
            conflicto -> ResultadoPedido.Conflicto
            intencion != null -> ResultadoPedido.Incierto(!reenviado && idConocido == null,
                !lecturaRealizada && idConocido != null, segundosRestantes())
            else -> ResultadoPedido.NoDisponible
        }

        private suspend fun operar(bloque: suspend () -> ResultadoPedido): ResultadoPedido = withContext(Dispatchers.IO) {
            if (!guard.tryLock()) return@withContext ResultadoPedido.NoDisponible
            try {
                if (!sesion.esVigente(contexto)) return@withContext ResultadoPedido.SesionNoVigente
                bloque()
            } finally {
                guard.unlock()
            }
        }
    }
}
