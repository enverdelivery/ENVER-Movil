package com.uttt.enverdelivery.app.ui.screens.pedido

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.data.pedido.EtapaPedido
import com.uttt.enverdelivery.app.data.pedido.PedidoPaso
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ResultadoPedidoSolicitante
import com.uttt.enverdelivery.app.data.pedido.ResultadoRecompensa
import kotlinx.coroutines.delay

/**
 * Host del flujo FT-10 (paso 4/4 → calificación/reporte).
 * - Paso inicial derivado de la etapa del pedido.
 * - ESPERA: DEMO acepta a los ~5 s (driver de escenario); REAL solo consulta
 *   al servidor (polling razonado) y navega a SEGUIMIENTO únicamente cuando
 *   el backend confirma etapa ≠ PUBLICADO. Nunca inventa aceptación.
 * - Toda mutación se sincroniza repo → store → estado local.
 * - Atrás: ESPERA/SEGUIMIENTO/LLEGADA/CALIFICACION → Home;
 *   RECEPCION → LLEGADA; PAGO/REPORTE/CANCELACION → paso anterior.
 */
@Composable
fun PedidoFlowHost(
    pedidoInicial: PedidoSolicitante?,
    onVolverALista: () -> Unit,
    onIrAHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { AuthGraph.pedidoSolicitanteRepo(context) }
    val store = remember { AuthGraph.pedidoSolicitanteStore(context) }
    // Producción con sesión: el pedido publicado por API marca esDemo=false.
    // esDemo=true solo si viene del repo DEMO (tests aislados / sin sesión
    // en flujo de prueba). Nunca se usa DEMO como fallback con sesión activa.
    val tieneSesion = AuthGraph.tokenActual(context) != null
    val esDemo = !tieneSesion && pedidoInicial?.esDemo == true

    fun pasoInicial(p: PedidoSolicitante?): PedidoPaso = when {
        p == null -> PedidoPaso.LISTA
        p.etapa == EtapaPedido.PUBLICADO -> PedidoPaso.ESPERA
        p.etapa == EtapaPedido.ACEPTADO ||
            p.etapa == EtapaPedido.CONSIGUIENDO ||
            p.etapa == EtapaPedido.PRODUCTO_CONSEGUIDO ||
            p.etapa == EtapaPedido.EN_CAMINO -> PedidoPaso.SEGUIMIENTO
        p.etapa == EtapaPedido.LLEGUE ||
            p.etapa == EtapaPedido.ESPERANDO_CONFIRMACION ||
            p.etapa == EtapaPedido.ENTREGA_PENDIENTE -> PedidoPaso.LLEGADA
        p.etapa == EtapaPedido.COMPLETADO ->
            if (store.calificacionYaEnviada(p.id)) PedidoPaso.SEGUIMIENTO
            else PedidoPaso.CALIFICACION
        p.etapa == EtapaPedido.CANCELADO -> PedidoPaso.SEGUIMIENTO
        else -> PedidoPaso.SEGUIMIENTO
    }

    var paso by remember { mutableStateOf(pasoInicial(pedidoInicial)) }
    var pedido by remember { mutableStateOf(pedidoInicial) }
    var pasoAnterior by remember { mutableStateOf(PedidoPaso.SEGUIMIENTO) }
    var errorEspera by remember { mutableStateOf<String?>(null) }
    // Backoff progresivo en errores de polling de espera (503/red).
    var fallosEspera by remember { mutableStateOf(0) }
    var errorRecompensa by remember { mutableStateOf<String?>(null) }

    /**
     * Lee el repo, actualiza el store y el estado local (fuente de verdad: repo).
     * En error conserva el último estado conocido y expone [errorEspera] (honesto:
     * no inventa aceptación ni borra el UUID).
     */
    fun refrescar(id: String) {
        kotlinx.coroutines.runBlocking {
            when (val r = repo.consultarEstado(id)) {
                is ResultadoPedidoSolicitante.Publicado -> {
                    store.actualizar(r.pedido)
                    pedido = r.pedido
                    errorEspera = null
                    fallosEspera = 0
                }
                is ResultadoPedidoSolicitante.Error -> {
                    // No sobrescribe `pedido`: se conserva el último estado bueno.
                    errorEspera = r.mensaje
                    fallosEspera = (fallosEspera + 1).coerceAtMost(5)
                }
                ResultadoPedidoSolicitante.SinContrato -> {
                    errorEspera = "No se pudo consultar el estado del pedido."
                    fallosEspera = (fallosEspera + 1).coerceAtMost(5)
                }
            }
        }
    }

    fun irA(p: PedidoPaso) {
        pasoAnterior = paso
        paso = p
    }

    /** Avance DEMO de etapa del repartidor (driver de escenario, sin backend). */
    fun avanzarDemo() {
        if (!esDemo) return
        val p = pedido ?: return
        kotlinx.coroutines.runBlocking {
            when (p.etapa) {
                EtapaPedido.PUBLICADO -> repo.aceptar(p.id, "demo")
                EtapaPedido.ACEPTADO -> repo.marcarConsiguiendo(p.id)
                EtapaPedido.CONSIGUIENDO -> repo.marcarProductoConseguido(p.id)
                EtapaPedido.PRODUCTO_CONSEGUIDO -> repo.marcarEnCamino(p.id)
                EtapaPedido.EN_CAMINO -> repo.marcarLlegada(p.id)
                EtapaPedido.LLEGUE -> repo.marcarEntregado(p.id)
                else -> Unit
            }
        }
        refrescar(p.id)
        val etapaActual = pedido?.etapa
        if ((etapaActual == EtapaPedido.LLEGUE ||
                etapaActual == EtapaPedido.ENTREGA_PENDIENTE ||
                etapaActual == EtapaPedido.ESPERANDO_CONFIRMACION) &&
            paso == PedidoPaso.SEGUIMIENTO
        ) {
            paso = PedidoPaso.LLEGADA
        }
    }

    // --- ESPERA ---
    // DEMO: timer ~5 s que acepta el pedido (driver de escenario local).
    // REAL: polling razonado de consultarEstado mientras la pantalla está
    // visible; sale a SEGUIMIENTO SOLO si el backend confirmó etapa ≠
    // PUBLICADO (aceptación real en otro dispositivo, §22/§23).
    LaunchedEffect(paso, pedido?.id, pedido?.etapa, esDemo) {
        val id = pedido?.id ?: return@LaunchedEffect
        val etapa = pedido?.etapa ?: return@LaunchedEffect
        if (paso != PedidoPaso.ESPERA) return@LaunchedEffect

        if (etapa != EtapaPedido.PUBLICADO) {
            // El servidor ya confirmó otra etapa: salir de espera sin fingir.
            errorEspera = null
            paso = PedidoPaso.SEGUIMIENTO
            return@LaunchedEffect
        }

        if (esDemo) {
            delay(5_000L)
            if (paso == PedidoPaso.ESPERA) {
                repo.aceptar(id, "demo")
                refrescar(id)
                val etapaDespues = pedido?.etapa
                if (paso == PedidoPaso.ESPERA &&
                    etapaDespues != null &&
                    etapaDespues != EtapaPedido.PUBLICADO
                ) {
                    paso = PedidoPaso.SEGUIMIENTO
                }
            }
        } else {
            // REAL: polling continuo con backoff progresivo ante fallos
            // (503/red): 3s → 6s → 12s → 24s → máx 60s. Al recuperar, vuelve
            // a 3s. Conserva el último estado bueno; solo navega si el backend
            // confirmó etapa ≠ PUBLICADO.
            while (paso == PedidoPaso.ESPERA && pedido?.etapa == EtapaPedido.PUBLICADO) {
                delay(
                    when (fallosEspera) {
                        0 -> 3_000L
                        1 -> 6_000L
                        2 -> 12_000L
                        3 -> 24_000L
                        else -> 60_000L
                    }
                )
                if (paso != PedidoPaso.ESPERA) break
                if (pedido?.etapa != EtapaPedido.PUBLICADO) break
                refrescar(id)
                if (pedido?.etapa != null && pedido?.etapa != EtapaPedido.PUBLICADO) {
                    errorEspera = null
                    paso = PedidoPaso.SEGUIMIENTO
                    break
                }
            }
        }
    }

    // --- SEGUIMIENTO REAL: polling razonado mientras la pantalla es visible.
    // Sincroniza avances del repartidor en otro dispositivo (aceptó/en camino/
    // llegó/confirmó). Solo etapas oficiales del backend (§23); sin DEMO.
    LaunchedEffect(paso, pedido?.id, esDemo) {
        if (paso != PedidoPaso.SEGUIMIENTO || esDemo) return@LaunchedEffect
        val id = pedido?.id ?: return@LaunchedEffect
        while (paso == PedidoPaso.SEGUIMIENTO) {
            delay(4_000L)
            if (paso != PedidoPaso.SEGUIMIENTO) break
            refrescar(id)
            val etapa = pedido?.etapa ?: continue
            when {
                etapa == EtapaPedido.COMPLETADO && !store.calificacionYaEnviada(id) -> {
                    paso = PedidoPaso.CALIFICACION
                    break
                }
                etapa == EtapaPedido.LLEGUE ||
                    etapa == EtapaPedido.ESPERANDO_CONFIRMACION ||
                    etapa == EtapaPedido.ENTREGA_PENDIENTE -> {
                    paso = PedidoPaso.LLEGADA
                    break
                }
                etapa == EtapaPedido.PUBLICADO -> {
                    // Retroceso inesperado: volver a espera sin inventar datos.
                    paso = PedidoPaso.ESPERA
                    break
                }
            }
        }
    }

    // --- LLEGADA REAL: sondeo razonado. Sin él la pantalla se queda con la etapa
    // "Llegué" y nunca ve "Esperando confirmación" (el botón «Ya recibí mi pedido»
    // seguiría deshabilitado). Solo lee; no escribe estado ni confirma nada.
    LaunchedEffect(paso, pedido?.id, esDemo) {
        if (paso != PedidoPaso.LLEGADA || esDemo) return@LaunchedEffect
        val id = pedido?.id ?: return@LaunchedEffect
        while (paso == PedidoPaso.LLEGADA) {
            delay(4_000L)
            if (paso != PedidoPaso.LLEGADA) break
            refrescar(id)
            when (pedido?.etapa) {
                EtapaPedido.COMPLETADO -> {
                    paso = if (store.calificacionYaEnviada(id)) PedidoPaso.LISTA else PedidoPaso.CALIFICACION
                    break
                }
                else -> Unit
            }
        }
    }

    // --- BACK DEL SISTEMA POR PASO ---
    BackHandler(enabled = paso != PedidoPaso.LISTA) {
        when (paso) {
            PedidoPaso.ESPERA,
            PedidoPaso.SEGUIMIENTO,
            PedidoPaso.LLEGADA,
            PedidoPaso.CALIFICACION,
            PedidoPaso.EXITO_CALIFICACION -> onIrAHome()
            PedidoPaso.RECEPCION -> paso = PedidoPaso.LLEGADA
            PedidoPaso.PAGO,
            PedidoPaso.REPORTE,
            PedidoPaso.CANCELACION -> paso = pasoAnterior
            else -> onVolverALista()
        }
    }

    when (paso) {
        PedidoPaso.LISTA -> onVolverALista()

        PedidoPaso.ESPERA -> {
            val p = pedido
            if (p != null) {
                EsperaPublicacionScreen(
                    pedido = p,
                    esDemo = esDemo,
                    errorEstado = errorEspera,
                    errorRecompensa = errorRecompensa,
                    onAumentarRecompensa = aumentar@{ inc ->
                        val actual = pedido ?: return@aumentar
                        if (paso != PedidoPaso.ESPERA || actual.id != p.id || actual.esDemo ||
                            actual.etapa != EtapaPedido.PUBLICADO || actual.idRepartidor != null
                        ) return@aumentar
                        val sesiones = AuthGraph.sesion(context)
                        val actor = sesiones.capturarOperacion()
                        if (actor == null) {
                            errorRecompensa = "Inicia sesión para actualizar la recompensa."
                            return@aumentar
                        }
                        val r = kotlinx.coroutines.runBlocking { repo.aumentarRecompensa(p.id, inc, actor) }
                        sesiones.aplicarSiVigente(actor) {
                            when (r) {
                                is ResultadoRecompensa.Ok -> {
                                    errorRecompensa = null
                                    val confirmado = actual.copy(tarifa = r.nuevoTotal)
                                    store.actualizar(confirmado)
                                    pedido = confirmado
                                }
                                is ResultadoRecompensa.Error ->
                                    errorRecompensa = r.mensaje
                                ResultadoRecompensa.SinContrato ->
                                    errorRecompensa =
                                        "La actualización de recompensa no está disponible ahora."
                            }
                        }
                    },
                    onCancelar = { motivo, detalle ->
                        kotlinx.coroutines.runBlocking {
                            repo.cancelar(p.id, motivo, detalle)
                        }
                        refrescar(p.id)
                        onVolverALista()
                    },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.SEGUIMIENTO -> {
            val p = pedido
            if (p != null) {
                SeguimientoScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onAtras = onIrAHome,
                    onVerPago = { irA(PedidoPaso.PAGO) },
                    onReportar = { irA(PedidoPaso.REPORTE) },
                    onCancelar = { irA(PedidoPaso.CANCELACION) },
                    onAvanzarDemo = { avanzarDemo() },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.PAGO -> {
            val p = pedido
            if (p != null) {
                val datos = kotlinx.coroutines.runBlocking {
                    repo.datosBancariosRepartidor(p.id)
                }
                PagoScreen(
                    pedido = p,
                    datos = datos,
                    esDemo = esDemo,
                    onAtras = { paso = pasoAnterior },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.REPORTE -> {
            val p = pedido
            if (p != null) {
                ReporteScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onAtras = { paso = pasoAnterior },
                    onEnviar = { categoria, detalle, uri ->
                        kotlinx.coroutines.runBlocking {
                            repo.reportar(p.id, categoria, detalle, uri?.toString())
                        }
                        store.marcarReporteEnviado(p.id)
                        refrescar(p.id)
                        paso = pasoAnterior
                    },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.CANCELACION -> {
            val p = pedido
            if (p != null) {
                CancelacionScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onCancelar = { motivo, detalle ->
                        kotlinx.coroutines.runBlocking {
                            val r = repo.cancelar(p.id, motivo, detalle)
                            com.uttt.enverdelivery.app.data.estadisticas.PenalizacionesCancelacion.registrar(context, p, r)
                        }
                        refrescar(p.id)
                        onVolverALista()
                    },
                    onVolver = { paso = pasoAnterior },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.LLEGADA -> {
            val p = pedido
            if (p != null) {
                LlegadaScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onRecibir = { paso = PedidoPaso.RECEPCION },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.RECEPCION -> {
            val p = pedido
            if (p != null) {
                RecepcionScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onConfirmar = {
                        var exito = false
                        kotlinx.coroutines.runBlocking {
                            when (repo.confirmarRecepcion(p.id)) {
                                is com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion.Ok ->
                                    exito = true
                                is com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion.Error -> {
                                    // Error honesto: no avanzar sin 2xx (§24).
                                }
                                com.uttt.enverdelivery.app.data.pedido.ResultadoRecepcion.SinContrato -> Unit
                            }
                        }
                        refrescar(p.id)
                        // Avanzar solo si el repo confirmó (2xx) o el estado
                        // real del pedido ya llegó a COMPLETADO.
                        if (exito || pedido?.etapa == EtapaPedido.COMPLETADO) {
                            paso = PedidoPaso.CALIFICACION
                        }
                    },
                    onReportar = { irA(PedidoPaso.REPORTE) },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.CALIFICACION -> {
            val p = pedido
            if (p != null) {
                CalificacionScreen(
                    pedido = p,
                    esDemo = esDemo,
                    onEnviar = { estrellas, etiquetas, comentario ->
                        var exito = false
                        var yaRegistrada = false
                        kotlinx.coroutines.runBlocking {
                            when (repo.calificar(p.id, estrellas, etiquetas, comentario)) {
                                is com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion.Ok ->
                                    exito = true
                                com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion.YaRegistrada ->
                                    yaRegistrada = true
                                is com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion.Error -> {
                                    // Error honesto: no marcar enviado sin 2xx.
                                }
                                com.uttt.enverdelivery.app.data.pedido.ResultadoCalificacion.SinContrato ->
                                    Unit
                            }
                        }
                        refrescar(p.id)
                        if (yaRegistrada) {
                            // El servidor ya tiene la valoración: no se vuelve a ofrecer el formulario.
                            store.marcarCalificacionEnviada(p.id)
                            paso = PedidoPaso.SEGUIMIENTO
                        }
                        if (exito) {
                            store.marcarCalificacionEnviada(p.id)
                            paso = PedidoPaso.EXITO_CALIFICACION
                        }
                    },
                    onReportar = { irA(PedidoPaso.REPORTE) },
                    modifier = modifier
                )
            }
        }

        PedidoPaso.EXITO_CALIFICACION -> ExitoCalificacionScreen(
            onContinuar = onIrAHome,
            modifier = modifier
        )

        else -> onVolverALista()
    }
}
