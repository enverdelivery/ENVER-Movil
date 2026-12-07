package com.uttt.enverdelivery.app.data

import android.content.Context
import android.util.Log
import com.uttt.enverdelivery.app.data.remote.AuthApi
import com.uttt.enverdelivery.app.data.remote.EnverApiV1
import com.uttt.enverdelivery.app.data.remote.EnverHttp
import com.uttt.enverdelivery.app.data.remote.UsersApi
import com.uttt.enverdelivery.app.R
import com.uttt.enverdelivery.app.data.rescuer.AltaRescatista
import com.uttt.enverdelivery.app.data.rescuer.ReglasAlta
import com.uttt.enverdelivery.app.data.rescuer.TelefonoPerfil
import com.uttt.enverdelivery.app.data.rescuer.KeystoreRescuerStore
import com.uttt.enverdelivery.app.data.rescuer.RescuerFeedRepository
import com.uttt.enverdelivery.app.data.rescuer.RescuerStateStore
import com.uttt.enverdelivery.app.data.rescuer.RescuerFeedSource
import com.uttt.enverdelivery.app.data.pedido.ApiPedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.DemoPedidoRepository
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteRepository
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStore
import com.uttt.enverdelivery.app.data.pedido.PedidoSolicitanteStoreFactory
import com.uttt.enverdelivery.app.data.session.Identidad
import com.uttt.enverdelivery.app.data.session.KeystoreTokenStorage
import com.uttt.enverdelivery.app.data.session.SessionManager

// DevSecOps Fase 2 (2026-12-07): el diagnóstico técnico (op/etapa/http/duración)
// solo se escribe en Logcat en compilaciones debug. En release el sumidero es una
// función vacía, así que no se emite nada (además, R8 elimina Log.d/v/i con
// -assumenosideeffects en proguard-rules.pro). El contenido del mensaje no cambia.
internal fun registroDiagnostico(
    tag: String,
    habilitado: Boolean = com.uttt.enverdelivery.app.BuildConfig.DEBUG,
    sumidero: (String, String) -> Unit = { t, m -> Log.d(t, m) }
): (String) -> Unit = if (habilitado) { mensaje -> sumidero(tag, mensaje) } else { _ -> }

// Punto único de composición de la autenticación (sin framework DI: fábrica
// simple según constitución §A.6). Todas las pantallas comparten la MISMA
// instancia para que login/guardado y cierre/limpieza operen sobre la misma
// sesión (y la misma identidad: no existen fuentes de verdad duplicadas).
object AuthGraph {
    @Volatile
    private var instancia: AuthRepository? = null

    @Volatile
    private var sesion: SessionManager? = null

    @Volatile
    private var pedidos: OrdersRepository? = null

    @Volatile
    private var rescuerStore: RescuerStateStore? = null

    @Volatile
    private var rescuerFeed: RescuerFeedRepository? = null

    @Volatile
    private var pedidoSolicitanteStore: PedidoSolicitanteStore? = null

    @Volatile
    private var pedidoSolicitanteRepo: PedidoSolicitanteRepository? = null

    @Volatile
    private var apiPedidoSolicitanteRepo: ApiPedidoSolicitanteRepository? = null

    @Volatile
    private var demoPedidoSolicitanteRepo: PedidoSolicitanteRepository? = null

    @Volatile
    private var ordersApi: com.uttt.enverdelivery.app.data.remote.OrdersApi? = null

    @Volatile
    private var deliveryApi: com.uttt.enverdelivery.app.data.remote.DeliveryApi? = null

    @Volatile
    private var mediaApi: com.uttt.enverdelivery.app.data.remote.MediaApi? = null

    @Volatile
    private var users: UsersApi? = null

    fun repositorio(context: Context): AuthRepository {
        inicializar(context.applicationContext)
        return instancia!!
    }

    // T1.1: repositorio de creación de pedido (misma sesión; sin UI aún).
    fun pedidos(context: Context): OrdersRepository {
        inicializar(context.applicationContext)
        return pedidos!!
    }

    // FT-08: estado de repartidor cifrado por cuenta (NO se limpia en logout).
    fun rescuerStore(context: Context): RescuerStateStore {
        inicializar(context.applicationContext)
        return rescuerStore!!
    }

    // FT-08: feed del repartidor (API o fixtures de test según composición).
    fun rescuerFeed(context: Context): RescuerFeedRepository {
        inicializar(context.applicationContext)
        return rescuerFeed!!
    }

    // FT-10: store en memoria por cuenta del flujo del solicitante.
    fun pedidoSolicitanteStore(context: Context): PedidoSolicitanteStore {
        inicializar(context.applicationContext)
        val store = pedidoSolicitanteStore
        // Aislamiento: el store es de UNA cuenta; si la sesión actual es otra, se descarta y se recrea.
        val claveActual = com.uttt.enverdelivery.app.data.rescuer.RescuerAccountKey.from(tokenActual(context), identidad(context))
        if (store == null || store.clave() == null || store.clave() != claveActual) {
            val nuevo = PedidoSolicitanteStoreFactory.crear(
                token = tokenActual(context),
                identidad = identidad(context),
                registro = com.uttt.enverdelivery.app.data.pedido.PrefsRegistroMarcas(context.applicationContext)
            )
            pedidoSolicitanteStore = nuevo
            return nuevo
        }
        return store
    }

    // FT-12 Fase 2: con sesión → repo REAL (feed/mine/detalle/cancel);
    // sin sesión → también el repo REAL (responde error de sesión honesto).
    // Nunca se sirve el repo DEMO en el camino de producción.
    fun pedidoSolicitanteRepo(context: Context): ApiPedidoSolicitanteRepository {
        inicializar(context.applicationContext)
        return apiPedidoSolicitanteRepo!!
    }

    // Repo DEMO explícito SOLO para tests de flujo local (nunca desde UI).
    fun pedidoSolicitanteRepoDemo(context: Context): PedidoSolicitanteRepository {
        inicializar(context.applicationContext)
        return demoPedidoSolicitanteRepo!!
    }

    // FT-12: API de pedidos con diagnóstico compartido.
    fun ordersApi(context: Context): com.uttt.enverdelivery.app.data.remote.OrdersApi {
        inicializar(context.applicationContext)
        return ordersApi!!
    }

    // FT-12 Fase 3: API de delivery (accept/start/arrive/request/confirm).
    fun deliveryApi(context: Context): com.uttt.enverdelivery.app.data.remote.DeliveryApi {
        inicializar(context.applicationContext)
        return deliveryApi!!
    }

    // FT-13 T5.1: Media C2, vinculada al mismo gestor de sesión.
    fun mediaApi(context: Context): com.uttt.enverdelivery.app.data.remote.MediaApi {
        inicializar(context.applicationContext)
        return mediaApi!!
    }

    // FT-12: API de perfil/roles/estado de rescuerista (misma sesión).
    fun usersApi(context: Context): UsersApi {
        inicializar(context.applicationContext)
        return users!!
    }

    // D2: el texto es el visible (RescuerReglas); solo la versión se configura. Vacía = sin envío.
    fun reglasAlta(context: Context): ReglasAlta? =
        ReglasAlta.conVersion(context.getString(R.string.enver_rescuer_rules_version))

    fun altaRescatista(context: Context): AltaRescatista? {
        val gestor = sesion(context)
        val reglas = reglasAlta(context)
        return gestor.capturarOperacion()?.let {
            AltaRescatista(usersApi(context), gestor, it,
                autoriza = { texto, version -> reglas?.autoriza(texto, version) == true },
                diagnostico = registroDiagnostico("EnverAlta"))
        }
    }

    fun telefonoPerfil(context: Context): TelefonoPerfil? {
        val gestor = sesion(context)
        return gestor.capturarOperacion()?.let {
            TelefonoPerfil(usersApi(context), gestor, it,
                diagnostico = registroDiagnostico("EnverAlta"))
        }
    }

    // Identidad real del registro (fullName/email) para saludo, perfil y la
    // pantalla de éxito. Null cuando aún no hay registro en este dispositivo.
    fun identidad(context: Context): Identidad? {
        inicializar(context.applicationContext)
        return sesion!!.identidad()
    }

    // Token de la sesión actual (solo para derivar clave de cuenta local;
    // nunca se registra ni se envía a diagnósticos desde aquí).
    fun tokenActual(context: Context): String? {
        inicializar(context.applicationContext)
        return sesion!!.tokenActual()
    }

    // Gestor de sesión compartido (p. ej. limpieza tras DELETE /users/me 204).
    fun sesion(context: Context): SessionManager {
        inicializar(context.applicationContext)
        return sesion!!
    }

    @Synchronized
    private fun inicializar(appContext: Context) {
        if (instancia != null) return
        val almacenamiento = KeystoreTokenStorage(appContext)
        val gestor = SessionManager(almacenamiento)
        // Diagnóstico temporal en Logcat (sólo op/etapa/http-o-fallo/duración;
        // nunca cuerpos, credenciales, tokens ni identidad). Suficiente para
        // leer en el dispositivo por qué falla una petición de autenticación.
        val api = AuthApi(diagnostico = registroDiagnostico("EnverAuth"))
        val apiV1 = EnverApiV1(diagnostico = registroDiagnostico("EnverOrders"))
        com.uttt.enverdelivery.app.data.pedido.PreparadorFoto.diagnostico = registroDiagnostico("EnverFoto")
        // FT-12: transporte compartido para users/me, orders y derivados.
        val http = EnverHttp(diagnostico = registroDiagnostico("EnverUsers"))
        val ordersApi = com.uttt.enverdelivery.app.data.remote.OrdersApi(http)
        val deliveryApi = com.uttt.enverdelivery.app.data.remote.DeliveryApi(http)
        val mediaApi = com.uttt.enverdelivery.app.data.remote.MediaApi(http, gestor)
        sesion = gestor
        pedidos = OrdersRepository(apiV1, gestor, ordersApi, mediaApi)
        val usersApi = UsersApi(http)
        users = usersApi
        instancia = AuthRepositoryApi(api, gestor, usersApi::me)
        this.ordersApi = ordersApi
        this.deliveryApi = deliveryApi
        this.mediaApi = mediaApi
        rescuerStore = KeystoreRescuerStore(appContext)
        // Feed del repartidor: la UI REAL usa pedidoSolicitanteRepo (con sesión).
        // esBuildDemo=false: el feed de producción nunca nace en modo DEMO.
        rescuerFeed = RescuerFeedSource.porDefecto(esBuildDemo = false)
        pedidoSolicitanteStore = PedidoSolicitanteStoreFactory.crear(token = null, identidad = null)
        demoPedidoSolicitanteRepo = DemoPedidoRepository()
        apiPedidoSolicitanteRepo = ApiPedidoSolicitanteRepository(
            ordersRepository = pedidos,
            ordersApi = ordersApi,
            deliveryApi = deliveryApi,
            tokenProvider = { sesion?.tokenActual() },
            sesiones = gestor,
            usuarios = usersApi
        )
        // Selector por sesión está en pedidoSolicitanteRepo(); este campo es
        // solo arranque interno (API real; el DEMO vive en pedidoSolicitanteRepoDemo).
        pedidoSolicitanteRepo = apiPedidoSolicitanteRepo
    }
}
