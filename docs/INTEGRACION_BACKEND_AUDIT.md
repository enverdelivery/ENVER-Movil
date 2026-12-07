# INTEGRACION_BACKEND_AUDIT — Estado real de integración ENVER ↔ backend

> **Lectura vigente:** [§12 — Auditoría integral FT-12](#12-auditoría-integral-ft-12-p0p10) consolida contrato 2.0, código actual y evidencia del Oppo. §§0–11D se conservan como histórico; en particular, no usar sus instrucciones de media/S3, supuestos de disponibilidad global, versiones de reglas ni observaciones históricas de push como evidencia de esta pasada.

> Auditoría **Fase 0** de la misión «Integración real del backend» (2026-12-03); **actualizada al cerrar Fases 1–7** (mismo día), **al cierre de bloque del 2026-12-04** (ver §10) y **al P0/P1 de aceptación + latencia (2026-12-04, ver §11C)**.
> Fuentes: (a) **`GuiaEnver/GUIA_INTEGRACION_BACKEND_ANDROID.md`** — archivo de la guía en el repo, leído completo (21 endpoints; fuente principal del contrato); (b) inspección directa del código (`ruta:línea`); (c) sondas `curl.exe` solo-lectura contra `https://d3htt8nzgp6ksn.cloudfront.net` (2026-12-03); (d) docs previos `specs/FT-07-integracion-api-v1/`, `docs/FT-07_FLOW_DEPENDENCIES.md`, `docs/DEVSECOPS_AUDIT.md`; (e) **`DocumentacionActualizada/backend-api-contract.md`** (contrato nuevo, fuente primaria de §23/§14).
> Regla: nada se declara «real» sin evidencia; los estados son **real / parcial / mock / local / pendiente**.
> Estado del slice FT-12 P0–P4: ver §11D. Para el alta y el deep-link de repartidor, §11D prevalece sobre las descripciones históricas de §2, §8, §10.4 y §11C.

## 0. Sonda de infraestructura (2026-12-03, curl, solo lectura)

| Ruta | Método | Resultado | Interpretación |
|---|---|---|---|
| `/health` | GET | **200** `Healthy` | gateway OK |
| `/api/v1/orders` | POST (sin token) | **401** `authentication_failed` | **única ruta de negocio viva**: enruta y exige auth |
| `/api/v1/auth/login` | POST | 503 `temporarily_unavailable` | auth caído |
| `/api/v1/auth/register` | POST | 503 | auth caído |
| `/api/v1/orders` · `/mine` · `/assigned-to-me` · `/{id}` | GET | 503 | no se alcanza el handler |
| `/api/v1/users/me` · `/rescuer-status` · `active-role` (PUT) | GET/PUT | 503 | idem |
| `/{id}/cancel` · `/{id}/rating` · `/{id}/start-delivery` · `/{id}/confirm-completion` | POST/PUT | 503 | idem |
| `/api/v1/media/presign` · `/users/me/rescuer-enrollment` | POST | 503 | idem |

**Conclusión de infra:** el backend está **mayoritariamente caído (503)** salvo `/health` y el enrutamiento+auth de `POST /orders`. E2E real solo es posible hoy para `POST /orders` (con token cuando auth vuelva). Todo lo demás: integración por código + tests de contrato con dobles, con bloqueo de infra documentado (misión §15). **Prohibido** sustituir estos 503 por respuestas DEMO (misión §0.7).

## 1. Autenticación: qué funciona y qué no

| Pieza | Estado | Evidencia |
|---|---|---|
| `POST /auth/register` (fullName, email, password) | **real** (código + tests contrato) | `data/remote/AuthApi.kt:53-60`; `AuthRepository.kt:124-141`; `AuthApiIntegrationTest` (28 tests) |
| `POST /auth/login` → guarda `accessToken` + `expiresIn` | **real** | `AuthApi.kt:62-68`; `AuthRepository.kt:54-67`; `SessionManager.kt:31-47` |
| `POST /auth/logout` Bearer + cuerpo vacío, espera 204, limpia sesión en cualquier fallo | **real** | `AuthRepository.kt:169-217`; `AuthApiIntegrationTest` |
| Token cifrado AES-256/GCM (Keystore), expiración respetada, sin refresh token | **real** | `KeystoreTokenStorage.kt:26-33,117-132`; `SessionManager.kt:63-71` |
| `phone` en registro | **real** (Fase 1, D1 resuelto) | `AuthApi.registrar(fullName,email,password,phone?)` envía `phone` **solo si no está vacío** (nunca `phone:null`); `AuthRepositoryApi.normalizarTelefono` → E.164 `+521`+10 dígitos o `+` ya formado; inválido = error sin red (`AuthRegistroTelefonoTest` 5/5) |
| `GET /users/me` (perfil real) | **código real + tests** (pendiente consumidor UI) | `UsersApi.me()` + `PerfilDto` nullable (`UsersApiContractTest`); aún sin cablear a `PerfilScreen` |
| `PATCH /users/me` · `PUT /users/me/active-role` · `GET rescuer-status` · `POST rescuer-enrollment` | **código real + tests** (pendiente consumidor UI) | `UsersApi.actualizarPerfil/activarRol/rescuerStatus/inscribirRescatista`; whitelist `SecurityCapendTest` aprobada; ver §6 riesgo PATCH/JVM |
| E2E con servidor real | **bloqueado** | login/register → 503 (sonda §0); cubierto por tests con servidor JDK local (`AuthApiIntegrationTest`) |

## 2. Tabla maestra de funcionalidades

| Funcionalidad | Pantalla/flujo | Archivo y símbolo | Fuente de datos actual | Endpoint (guía) | Estado | Cambio mínimo necesario | Riesgos/dependencias | Pruebas necesarias |
|---|---|---|---|---|---|---|---|---|
| Registro | `RegisterScreen` | `AuthApi.registrar`, `AuthRepositoryApi.registrarCuenta` | **real** | `POST /auth/register` | **real** (infra 503) | ~~Enviar `phone` si no está vacío~~ **hecho (Fase 1)** | 503 hoy | contrato phone ✓ (`AuthRegistroTelefonoTest`) |
| Login + sesión | `LoginScreen` | `AuthRepositoryApi.iniciarSesion`, `SessionManager` | **real** | `POST /auth/login` | **real** (infra 503) | conservar; nada | 503 | ya existente |
| Logout | `PerfilScreen` | `AuthRepositoryApi.cerrarSesion` | **real** | `POST /auth/logout` | **real** (infra 503) | conservar | — | ya existente |
| Perfil / mi usuario | `PerfilScreen` | `UsersApi.me` (nuevo; consumidor UI pendiente) | **local** (UI) + **código real** | `GET /users/me` | **código real** (pendiente UI) | pintar fullName/email/phone/rol/elegibilidad/nivel/calificación desde `PerfilDto` | 503; UI aún sin consumir | contrato ✓ (`UsersApiContractTest`) |
| Actualizar perfil | `PerfilScreen` | `UsersApi.actualizarPerfil` (pendiente UI) | **local** (UI) | `PATCH /users/me` | **código real** (pendiente UI) | solo `fullName`/`phone`; solo campos modificados ✓ | 503 | contrato body ✓ |
| Cambio rol activo | no existe UI | `UsersApi.activarRol` (pendiente UI) | — | `PUT /users/me/active-role` | **código real** (pendiente UI) | conmutador Solicitante/Rescatista → modo de navegación (no concede elegibilidad) | 503; cambia navegación (baseline) | contrato ✓ + spec UI |
| Elegibilidad repartidor | `PerfilScreen`/`RescuerFlowHost` | `UsersApi.rescuerStatus` (pendiente UI) | **local** | `GET /users/me/rescuer-status` | **código real** (pendiente UI) | distinguir habilitado/deshabilitado/desconocido (503 ≠ deshabilitado) ✓ | 503 | contrato ✓ + lógica de estados |
| Inscripción repartidor | `RescuerFlowHost` (CTA 214) | `UsersApi.inscribirRescatista` (pendiente UI) | **local** | `POST /users/me/rescuer-enrollment` | **código real** (pendiente UI) | `acceptedRules:true` + `rulesVersion` exacta ✓; sin datos bancarios inventados | 503; spec FT-08 lo marcó «pendiente aprobación» | contrato ✓ |
| Crear pedido (paso 4) | `MainScaffold:156-188` | `MainScaffold` → **`DemoPedidoRepository.publicar`** | **mock** (repo REAL sin consumidor: `AuthGraph.kt:51-54`) | `POST /orders` | **parcial**: `EnverApiV1.crearPedido` **existe y está probado** pero la UI publica en DEMO | Cablear UI → `OrdersRepository` REAL; `Idempotency-Key` UUID por intención (misma al reintentar); guardar ID real | 401/503 hoy; sin `Idempotency-Key` en código (0 ocurrencias) | contrato body (ya) + idempotencia + UI no-muestra-éxito-sin-2xx |
| Feed disponibles (repartidor) | `RescuerHomeScreen` | `RescuerFeedSource.porDefecto(true)` → **fixtures** | **mock** | `GET /orders?limit=20&cursor=` | **pendiente** | paginación `{items,nextCursor}`; estado vacío propio; sin datos inventados | 503; envoltorio documentado en guía | contrato paginación + vacío |
| Feed solicitante / Home | `HomeScreen` | `SampleArticles` (demo) | **mock** | `GET /orders` | **pendiente** | misma API que feed; distinguir «disponibles» de «míos» | 503 | contrato |
| Detalle de pedido | `ArticleDetailScreen`/`RescuerOrderDetailScreen` | `SampleArticles` / fixtures | **mock** | `GET /orders/{id}` | **pendiente** | usar UUID real; `locationDetail` nullable ≠ error | 503 | contrato nullable |
| Mis pedidos | `PedidosScreen` | `PedidosLocalState`/store en memoria | **local** | `GET /orders/mine` | **pendiente** | reemplazar store local; no filtrar cancelados/completados | 503; envoltorio sin confirmar | contrato |
| Cancelar pedido | `CancelacionScreen` (solicitante) | `DemoPedidoRepository.cancelar` (+motivo) | **mock** | `POST /orders/{id}/cancel` **sin motivo** | **pendiente** | quitar obligatoriedad/envío de motivo (guía: endpoint sin cuerpo de motivo); 409 → reconsultar; no marcar local antes de 2xx | discrepancia con flujo DEMO FT-10 (motivo) — ver §5 D3 | contrato sin body + 409 |
| Estados del pedido | `EtapaPedido` (10 valores locales) | `correspondenciaOficial()` `PedidoSolicitanteModels.kt:362-374` | **local** | 7 estados oficiales (`Publicado`…`Cancelado`) | **parcial** | **centralizar** mapeo JSON→`EtapaPedido`; `CONSIGUIENDO`/`PRODUCTO_CONSEGUIDO`/`ENTREGA_PENDIENTE` son estados internos sin equivalente (ver §5 D4) | mapeo decide UI de ambos roles | tests de mapeo |
| Transiciones (aceptar/iniciar/llegar/solicitar/confirmar) | `PedidoFlowHost`/`RescuerPedidoFlowHost` → `DemoPedidoRepository` | **mock** | `POST /orders/{id}/accept · start-delivery · arrive · request-completion · confirm-completion` (sin cuerpo) | **pendiente** | reemplazar llamadas DEMO en modo REAL; esperar respuesta; anti doble toque ya existe | 503; sin cuerpo JSON; roles por servidor | contrato + permisos por rol |
| Calificación | `CalificacionScreen` → `repo.calificar` | **mock** | `POST /orders/{id}/rating {score,comment}` | **pendiente** | éxito solo con 200/201; 409 → información verificada | 503 | contrato idempotencia |
| Reporte | `ReporteScreen` | `repo.reportar` → `SinContrato` | **local** | **no documentado en la guía** | **pendiente/bloqueado** | sin endpoint → dejar honesto (ya lo es) | sin contrato | — |
| Subida de foto (wizard) | `CreateOrderFlowScreen` (cámara, `cacheDir/order_photos`) | **local**; `mediaId` siempre `null` (`ApiPedidoSolicitanteRepository.kt:21`) | **local** | `POST /media/presign` → upload multipart a `uploadUrl` | **pendiente** | presign+upload+S3 **sin Bearer**; validar MIME/1B–5MiB; conservar `mediaId` → `crearPedido` | 503; S3; sin moderación de contenido (§5 D5) | contrato presign + upload sin token |
| Coordenadas pedido | paso 2 (`selectedLat/selectedLng/selectedAddressLabel` `CreateOrderFlowScreen.kt:88-90`) | **local, NO se envían** (`MainScaffold.kt:160-170` solo texto) | `POST /orders` (`selectedLat/selectedLng/…`) | **parcial** | enviar coordenadas **completas o ambas ausentes**; `locationDetail` o `selectedAddressLabel`; jamás `0,0` | ya existen en payload `EnverApiV1.kt:45-52` (verificar) | contrato body + test |
| Mapa creación | paso 2 `CreateOrderStep2Screen.kt:407-430` | **real** (Google Maps + `onMapClick` + Geocoder) | — | **real** | conservar; sin 0,0; permisos ya pedidos en contexto | `MAPS_API_KEY` local; Geocoder sin red puede fallar | manual en dispositivo |
| Mapa seguimiento | `SeguimientoScreen.kt:550+` Canvas decorativo | **local** (declarado) | — | **local** | no confundir con mapa real; sin inventar posición | — | — |
| Notificaciones repartidor | `SolicitudNotifier` (local, canal DEMO, tap→modo repartidor) | **local** | **no hay endpoint de notificación en la guía** | **parcial** | (a) polling razonable de `GET /orders` con dedup + solo si sigue `Publicado`; (b) push real **requiere FCM u otra infra externa** → documentar componente faltante | sin FCM/WorkManager en el proyecto (0 ocurrencias); batería; permiso POST_NOTIFICATIONS | dedup (ya testeado) + honestidad sobre push |
| Errores HTTP | `AuthRepository.kt:69-92,147-166` + `OrdersRepository.kt:57-79` (patrón **duplicado**) | **parcial** | Problem Details (`code`, `traceId`, `Retry-After`) | **parcial** | centralizar clasificación 400/401/403/404/409/429/500/503 con reglas de la §10 de la misión; 401→login, 403 no logout, 500 no asumir fallo de escritura, 503 no-desabilitado | tocar repos existentes con cuidado | tests por código |
| Rol/navegación | `MainScaffold.ModoInicio` **local en memoria** (`MainScaffold.kt:43,59`) | **local** | `active-role` + `rescuer-status` | **pendiente** | cambiar rol modifica modo; elegibilidad solo del servidor | cambio visible de navegación (spec obligatorio) | UI + contrato |
| Idempotency-Key | — | **real en transporte** (Fase 1) | `POST /orders` header | **parcial** | `EnverApiV1.crearPedido(idempotencyKey)` obligatorio; `OrdersRepository` genera UUID por intención (reutilizable en reintento); falta cablear al paso 4 (Fase 2) | — | ✓ reutilización (`EnverApiV1IntegrationTest` +3) |

## 3. Infraestructura de prueba y automatización existente

- **Unit/contrato:** 380 tests / 51 suites / 0 fallos (última ejecución 2026-12-03, cierre de Fases 2–7; era 329/45 al cerrar Fase 1). Contratos HTTP con servidor JDK local: `AuthApiIntegrationTest` (28), `EnverApiV1IntegrationTest` (16), `EnverHttpWireTest` (11), `UsersApiContractTest` (16), `OrdersApiContractTest`, `DeliveryApiContractTest`, `MediaApiContractTest`, `UbicacionPedidoTest`, `NotificacionFeedDedupTest`, `ProblemasHttpTest` (11), `AuthRegistroTelefonoTest` (5), seguridad `app.security.*` (10 archivos).
- **Instrumentada:** 1 (`ExampleInstrumentedTest`) — ejecutada 1/0 en `SM-S926B` (2026-12-03).
- **CI** (`.github/workflows/ci.yml`): secret-scan → assemble → test → suite seguridad → lint → SCA dependency-check (`|| true`, no bloqueante) → artefactos. **CD: no existe** (no hay workflow de despliegue).
- **Mapa:** `maps-compose 6.12.2` + `play-services-maps/location` ya en el stack (compatible documentada). **Sin** Firebase/FCM/WorkManager/AlarmManager (0 ocurrencias en código y toml).
- **MCP:** 0 en configuración. **Agents:** 10 (`.opencode/agents`). **Skills:** 2 (`enver-maps-camera-permissions`, `enver-ui-preservation`).
- **Gates Fases 2–7 (2026-12-03):** `compileDebugKotlin` OK · `testDebugUnitTest` **380/0** (51 suites) · `assembleDebug` OK · `lintDebug` BUILD SUCCESSFUL.

## 4. Qué se conserva sin tocar (identidad visual y flujos)

- Login/logout/registro (contrato cumplido salvo `phone`), Keystore de sesión, `MainScaffold` (header/tabs), todo el diseño de pantallas FT-08/10/11, máquina de estados local como capa de UI, modo DEMO etiquetado mientras exista.
- `EnverApiV1.crearPedido` y sus tests: **reutilizar, no duplicar** (misión §11).
- Transiciones DEMO intermedias (`CONSIGUIENDO`/`PRODUCTO_CONSEGUIDO`) se conservan solo en modo DEMO; en REAL se usan las 5 oficiales (§23).

## 5. Discrepancias registradas (guía vs documentación/código del repo)

| # | Discrepancia | Fuente A | Fuente B | Criterio aplicado |
|---|---|---|---|---|
| D1 | `phone` en registro | `specs/APIs/AUTH-INTEGRATION-PLAN.md:15` «exactamente esos 3 campos» | Guía §7.1: teléfono opcional E.164, omitir si vacío | **RESUELTO (Fase 1)**: se envía solo si no está vacío; nunca `phone:null`; normalización `+521`+10 dígitos (ver D7) |
| D2 | Shape de `GET /users/me` | FT-07 spec: `[CAPEND]` campos | Guía §10: objeto plano `id,fullName,email,phone?,activeRole,rescuerEnabled,rescuerLevel?,rating?` | **RESUELTO (Fase 1)**: guía completa en repo (§10 da tipos); `PerfilDto` nullable defensivo; `rating`/`rescuerLevel` vía `rawField` (tipo no fijo) |
| D3 | Cancelación con motivo | Flujo DEMO FT-10/11 exige motivo (frames) | Guía §4: endpoint **sin** motivo; UI no debe obligarlo | Guía: en REAL no enviar motivo; el flujo DEMO local puede conservarlo (modo demo), pero la UI real no lo exige |
| D4 | Estados internos `CONSIGUIENDO`/`PRODUCTO_CONSEGUIDO`/`ENTREGA_PENDIENTE` | FT-10/11 (frames) | Guía: 7 estados oficiales | Mapa central: oficiales → `EtapaPedido`; internos solo existen en DEMO/optimista, **nunca** se envían al backend |
| D5 | Moderación de contenido | Guía §6 no menciona moderación | Misión §17: no afirmar moderación si no existe | No afirmar; validar solo MIME/tamaño |
| D6 | `POST /orders` vivo (401) vs resto 503 | Sondas 2026-11-25 (todo 503 en POST) | Sondas 2026-12-03 (§0) | Estado actual documentado arriba; re-sondear antes de cada cierre de fase |
| D7 | Formato de `phone` al enviar | UI captura 10 dígitos (`RegisterScreen.kt:370`) | Guía §7.1: E.164, ejemplo `+5215512345678` | **Aplicado (Fase 1):** 10 dígitos → `+521`+número (convención móvil del ejemplo de la guía); valores con `+` ya formados se respetan si cumplen 3–16; otro → error sin red |

## 6. Riesgos y deuda de esta auditoría

1. **Infra caída (503)**: bloquea E2E de casi todo; obliga a tests con dobles + documentación de bloqueo (misión §15). Re-sondear antes de cada fase.
2. ~~**Sin archivo de guía en repo**~~ **RESUELTO**: `GuiaEnver/GUIA_INTEGRACION_BACKEND_ANDROID.md` existe y es la fuente principal (D2 resuelto con §10).
3. ~~**`SecurityCapendTest` prohíbe rutas de la misión**~~ **RESUELTO (Fase 1)**: whitelist de prefijos de la guía (`SecurityCapendTest` 2/2; ampliada con `/api/v1/media` en Fase 5).
4. **Cambio de fuente de datos en UI** (paso 4, feed, mis pedidos): toca flujos vivos de FT-10/11 → exige spec SDD (FT-12) y preservación visual. **Hecho en Fases 2–5** con separación DEMO/REAL.
5. **Login real + backend caído** = la app no puede abrir sesión hoy (preexistente, no introducido por nosotros).
6. **PATCH wire no verificable en JVM de pruebas** (nuevo, Fase 1): el JDK rechaza `setRequestMethod("PATCH")` y la reflexión sobre `java.net.HttpURLConnection.method` exige `--add-opens` (toque a `build.gradle` **no autorizado**). Mitigación: contrato PATCH probado con doble de `TransporteHttp` (`UsersApiContractTest`); el fallback de reflexión opera en Android (runtime sin módulos) y queda **pendiente de verificación en dispositivo** (`connectedDebugAndroidTest` con servidor alcanzable).
7. ~~**`id` del registro no se persiste aún**~~ **RESUELTO (T7.4)**: `Identidad` incluye `id` (UUID del registro, default `""`); `TokenStorage.saveIdentity(fullName, email, id)`; blob cifrado `id\nfullName\nemail` con retrocompatibilidad de 2 líneas; `AuthRepository.registrarCuenta` guarda el `id` de la respuesta 201.
8. ~~**Consumidores UI pendientes**~~ **PARCIALMENTE RESUELTO (Fases 2–5 + T7.4)**: feed/mine/detalle/cancel, publicación con ubicación, delivery, confirm, rating, feed REAL del repartidor y **`UsersApi.me` en PerfilScreen** (nombre/correo/teléfono/reputación del servidor con fallback a identidad local) están cableados. Queda: subida real de media a S3.

## 7. §mapa — Límites de mapa/geocoding (T5.3)

| Tema | Estado | Límite / decisión |
|---|---|---|
| Mapa creación (paso 2) | **real** (Google Maps Compose + `onMapClick` + Geocoder) | Clave: `leerMapsApiKey()` lee `findProperty` **o** `local.properties` (Gradle no auto-carga local.properties — fix T-P4). Sin clave en ninguna → mapa vacío en runtime (preexistente; **pendiente del propietario** proveer `MAPS_API_KEY`). Geocoder sin red puede fallar → no inventar dirección. |
| Coordenadas al backend | **real** (código + tests) | `selectedLat`/`selectedLng` ambas o ninguna; rangos −90..90 / −180..180; jamás `0,0`; al menos `locationDetail` o `selectedAddressLabel` (guía §18–§19). `UbicacionPedido` valida antes de abrir red. |
| Mapa seguimiento | **local** (Canvas decorativo) | Declarado decorativo; no confundir con posición real; sin inventar coords. |
| Dependencias nuevas | **no se añadieron** | Se reutiliza `maps-compose 6.12.2` + `play-services-maps/location` ya en el stack. |
| Geocoding inverso / rutas | **no implementado** | Fuera de alcance FT-12; sin API de rutas en la guía. |

## 8. §notificaciones — Push real: lado Android listo, infra externa pendiente (T6.2 + T-P2/P3 2026-12-04)

| Componente | Estado | Nota |
|---|---|---|
| Notificación local DEMO | **local** | `SolicitudNotifier`: canal local, dedup por id, etiqueta DEMO; sin red. |
| Detección razonada del feed | **parcial → polling REAL** | `LaunchedEffect(fuente, revision)` + **polling REAL 5 s** en `RescuerHomeScreen` (feed + assigned-to-me); notificación local solo si sigue `Publicado` + `enGuardia` + dedup. Solicitante: polling 3 s en ESPERA y 4 s en SEGUIMIENTO (`PedidoFlowHost`); repartidor 4 s en SEGUIMIENTO (`RescuerPedidoFlowHost`). Sin WorkManager/AlarmManager. |
| Residuo DEMO post-publicación | **corregido (T7.4)** | Timer de aceptación ~5 s solo si `esDemo`; REAL espera a que el backend confirme etapa ≠ PUBLICADO (nunca acepta ni navega en falso). |
| Conflicto 409 (aceptación atómica) | **corregido (T7.4)** | `RescuerPedidoFlowHost.ejecutar` re-consulta `consultarEstado` tras Error (incl. 409); no avanza local sin 2xx. |
| SDK FCM Android | **código listo (T-P2)** | `firebase-bom` 33.12.0 + `firebase-messaging`; `EnverFirebaseMessagingService` + `FcmTokenStore` + `PushNotifier` (canal `solicitudes_fcm`) + deep-link pedido en MainActivity/AppNavHost. Plugin `google-services` **solo si** existe `app/google-services.json` (hoy ausente → Firebase no se inicializa; build verde). |
| Contrato register/emisor | **documentado, NO implementado** | `docs/CONTRATO_FCM.md`: `POST /devices/fcm`, `DELETE /devices/fcm/{token}`, payload `data` con `orderId`/`type`/`role`. **Sin llamadas a rutas inventadas** en el código (SecurityCapendTest). |
| Push real end-to-end | **pendiente / faltante** | Requiere: (1) proyecto Firebase + `google-services.json`; (2) endpoint de registro de token en el backend; (3) emisor server al crear pedido; (4) dispositivo(s) con Play services. **No se declara operativo.** |
| Permiso POST_NOTIFICATIONS | **real** | Solicitado al activar "En guardia" (API 33+); denegado → la app sigue sin avisos. Push usa el mismo permiso. |

## 9. Informe por fase (misión §18)

| Fase | Qué se entregó | Evidencia | Límite |
|---|---|---|---|
| 0 | Auditoría + SDD | `docs/INTEGRACION_BACKEND_AUDIT.md`, `specs/FT-12-*` | — |
| 1 | EnverHttp, ProblemasHttp, UsersApi, Idempotency-Key, phone E.164 | 329 tests al cierre | PATCH wire JVM |
| 2 | OrdersApi, EstadosBackend, repo REAL, UI feed/mine | compile + tests | 503 E2E |
| 3 | DeliveryApi + transiciones + rescuer-status/enrollment + feed REAL | `DeliveryApiContractTest`, RescuerFlowHost | enrollment "en revisión" (guía §14) |
| 4 | confirm-completion + rating honestos | DeliveryApiContractTest + PedidoFlowHost | 503 E2E |
| 5 | MediaApi + coordenadas | MediaApiContractTest, UbicacionPedidoTest | **S3 no verificado**; MAPS_API_KEY local |
| 6 | Dedup notificaciones + docs FCM faltante + polling REAL | NotificacionFeedDedupTest + §8 | push real = infra externa |
| 7 | Gates 380/0 + docs cierre | assemble/test/lint OK | matriz 26 preguntas sin texto del propietario |
| 7.4 | Cierre multi-dispositivo: sin residuo DEMO, polling, 409 re-query, assigned-to-me, UsersApi.me, UUID registro | `testDebugUnitTest` **382/0** · assemble/lint OK (2026-12-03) | **E2E físico NO ejecutado** (backend 503); S3 sin verificar |
| P (2026-12-04) | FCM Android (deps+servicio+token+deep-link), contrato `docs/CONTRATO_FCM.md`, fix lectura `MAPS_API_KEY` desde local.properties, auditoría sync | `testDebugUnitTest` **389/0** · assemble/lint OK (2026-12-04) | push E2E y mapa runtime **pendientes** (google-services.json + MAPS_API_KEY + backend emisor + 503) |
| D (2026-12-04) | Diagnóstico E2E físico: 403 accept, recompensa +$10, mapa lejano → fixes Android (mensaje 403+re-enrollment, copy SinContrato, sin DefaultCampusCenter) | `testDebugUnitTest` **391/0** · assemble/lint OK (2026-12-04); `Aceptar403YRecompensaTest` 2/2 | aceptar con `rescuerEnabled=true` real y centrado de mapa **en dispositivo** pendientes; T7.2 sin texto |
| A (2026-12-04) | Auditoría correctiva post-pruebas físicas: DEMO fuera de producción, botón recompensa eliminado, 503/backoff en espera, notificaciones sin DEMO+dedup persistente+tap sin re-login, mensajes sin jerga HTTP/rescuerEnabled | `testDebugUnitTest` **391/0** · assemble/lint OK (2026-12-04) | verificación física Oppo/Samsung de esta tanda; 503 backend intermitente; push FCM; T7.2 |

## 11. Diagnóstico E2E físico (2026-12-04): 403, recompensa, mapa

> Evidencia del propietario (Oppo + Samsung) + inspección de código. Nada aquí simula aceptación ni inventa endpoints.

### 11.1 HTTP 403 al aceptar

| Pregunta | Respuesta con evidencia |
|---|---|
| ¿Android envía la petición correcta? | **Sí.** `POST /api/v1/orders/{id}/accept` + `Authorization: Bearer` + body 0 bytes (`DeliveryApi.kt:92-93,173-194`; test `DeliveryApiContractTest`). Coincide guía §23. |
| ¿Es error de sesión? | **No.** 403 = autenticado sin permiso (§28). No se cierra sesión. |
| ¿Causa más probable? | **Autorización backend:** `rescuerEnabled=false` (o enrollment no completado — §14 «en revisión»). `activeRole="Rescatista"` y `activado` local **no** autorizan (§12). |
| Fix Android (sin debilitar seguridad) | **Auditoría A (posterior):** mensaje 403 **funcional sin jerga** (sin HTTP/`rescuerEnabled`/detail): «Tu cuenta todavía no está habilitada para aceptar pedidos. Revisa tu elegibilidad en Inicio o envía tu inscripción.» §28: no re-login. Botón **Reintentar inscripción** en Home cuando `rescuerEnabled==false` (`RescuerFlowHost.enviarInscripcion`, `RescuerHomeScreen`). |
| Test | `Aceptar403YRecompensaTest.aceptar_403_mensaje_funcional_sin_jerga_tecnica` |

**Pendiente real:** verificar en Samsung qué devuelve `GET /users/me/rescuer-status` y si `POST /rescuer-enrollment` devuelve `rescuerEnabled:true`. Hasta entonces el 403 se reporta como **rechazo de autorización del backend**, no como bug de wire Android.

### 11.2 Aumentar recompensa +$10 *(historial; superado por §11B — contrato nuevo)*

- **Guía vieja** no tenía endpoint de `tarifa` → botón eliminado en auditoría A; repo `SinContrato` (estado histórico).
- **Contrato nuevo (`DocumentacionActualizada`)**: `POST /api/v1/orders/{id}/increase-reward` IMPLEMENTADO (§Rewards). Ver §11B.

### 11.3 Mapa arranca lejos (Monterrey)

- **Causa:** `DefaultCampusCenter = LatLng(25.6517, -100.4062)` al cargar el estilo sin selección ni ubicación (`CreateOrderStep2Screen.kt`).
- **Fix:** eliminado el centro por defecto. Prioridad de cámara: **selección → ubicación real del dispositivo → sin ninguna, mapa manual** + copy («Obteniendo tu ubicación…» / «Sin ubicación del dispositivo…»). Geocoder sin bounds de ciudad inventada.
- **Pendiente:** validación visual en dispositivo (capturas).

### 11.4 Gates 2026-12-04 (post-fix)

| Gate | Comando | Resultado |
|---|---|---|
| Build + unit | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` | **BUILD SUCCESSFUL — 391 tests / 0 failures / 53 suites** |
| Lint | `.\gradlew.bat :app:lintDebug` | **BUILD SUCCESSFUL — 0 errors, 47 warnings** (deprecación preexistentes) |

## 11A. Auditoría correctiva (2026-12-04, post-pruebas físicas)

> Síntomas del propietario (Oppo/Samsung) atendidos en prioridad: DEMO+jerga → notificaciones/sesión → aceptación → 503 espera → recompensa. **Supera** las copys de §11.1–11.2 que aún mencionaban HTTP/`rescuerEnabled` o el diálogo de recompensa.

### 11A.1 DEMO fuera de producción

- `AuthGraph.pedidoSolicitanteRepo` → **siempre** repo API; sin sesión → error honesto (nunca repo DEMO). `pedidoSolicitanteRepoDemo` solo tests. `rescuerFeed` con `esBuildDemo=false`.
- `SolicitudNotifier`: canal/título sin etiquetas DEMO («Nueva solicitud disponible»). UI con `esDemo=true` solo en paths de test aislado.
- Reputación: copys «modelo DEMO» → «Aún no se calcula automáticamente…».

### 11A.2 Recompensa +$10 *(historial; superado por §11B)*

- En la auditoría A el botón salió de `EsperaPublicacionScreen` porque la guía vieja no documentaba el endpoint. El contrato nuevo sí lo documenta → ver §11B.

### 11A.3 Espera / 503

- Polling REAL en bucle con backoff 3→6→12→24→60 s. Error **no borra** el último `pedido` conocido.
- Copy servidor en espera: «No pudimos actualizar el estado ahora. Conservamos el último estado disponible; vuelve a intentarlo en unos momentos.» (sin código HTTP).

### 11A.4 Notificaciones y sesión

- Dedup **persistente** (`SharedPreferences`) en local + FCM; `sembrarIds` en la **primera carga del feed** (no avisar histórico).
- Tap: `singleTop` + `onNewIntent` + `AppNavHost` con `haySesionInicial` → raíz **HOME** si hay sesión (no re-pide login).

### 11A.5 Mensajes sin jerga

- `mensajeDeProblema`: sin `(HTTP $…)` ni `rescuerEnabled` en UI; 403 funcional (§11.1 actualizado). `MediaApi` sin `(HTTP $code)`.

### 11A.6 Gates auditoría 2026-12-04

| Gate | Comando | Resultado |
|---|---|---|
| Build + unit + lint | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` | **BUILD SUCCESSFUL — 391 tests / 0 failures / 53 suites · lint 0 errors, 50 warnings** (estado de §11A; ver §11B para gates posteriores) |

**Pendiente:** lista de pruebas físicas Oppo/Samsung (ver `Memoria.md` §2026-12-04 auditoría); 503 backend si persiste más allá del backoff → reporte a backend (no se sustituye por DEMO).

## 11B. Contrato nuevo + cierre P5–P8 (2026-12-04, `DocumentacionActualizada`)

> Fuente primaria: `DocumentacionActualizada/backend-api-contract.md` (supera la guía vieja en conflicto). Sin commits/push/PR.

### 11B.1 Recompensa — endpoint vivo, UI restaurada

- `POST /api/v1/orders/{id}/increase-reward` **IMPLEMENTADO** (body `{incremento}`, `Idempotency-Key` UUID obligatoria; `reward_limit_exceeded` en 99999.99).
- Cableado: `DeliveryApi.aumentarRecompensa` + `ApiPedidoSolicitanteRepository` (mensajes `reward_limit_exceeded`/`idempotency_conflict`/`order_state_conflict` sin jerga).
- UI restaurada: botón + diálogo de incremento en `EsperaPublicacionScreen`; `PedidoFlowHost.onAumentarRecompensa` → `refrescar` en Ok.
- Tests: `Aceptar403YRecompensaTest` (ruta/cuerpo/Idempotency-Key/límite/categorías reporte).

### 11B.2 P5 / P6 / P8 — verificados sin cambio de código

| Punto | Evidencia |
|---|---|
| P5 backoff 503 | `PedidoFlowHost` 3→6→12→24→60 s; conserva último estado; copy sin HTTP; `ProblemasHttpTest`/`EnverHttpWireTest`/`OrdersApiContractTest` |
| P6 permisos contextuales | ubicación en paso 2 al tocar mapa; cámara al tomar foto; POST_NOTIFICATIONS al activar «En guardia» (API 33+) |
| P8 cancelación | `LogicaCancelacionTest` + `OrdersApiContractTest` cancel (sin body, 409/503/401/red) + `FlujoCompletoCicloTest` + `CancelacionRepartidorTest` |

### 11B.3 P7 — CAPEND en `src/main` = 0

Comentarios obsoletos corregidos: `RescuerRepository`, `RescuerModels`, `RescuerOrderDetailScreen`, `PerfilScreen` (el copy de desactivación sigue honesto: sin conteo de entregas activas en contrato). DEMO en UI solo tras `esDemo`/`pedido.esDemo`.

### 11B.4 Gates 2026-12-04 (cierre P5–P8)

| Gate | Comando | Resultado |
|---|---|---|
| Build + unit + lint | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` | **BUILD SUCCESSFUL — 408 tests / 0 failures / 53 suites · lint 0 errors** |

**Pendiente (NO aprobado):** pruebas físicas Oppo/Samsung; E2E aceptación `rescuerEnabled=true`; push FCM; T7.2 (26 preguntas); matriz P9 16 áreas (sin texto fuente); sin commits/push/PR.

## 10. Cierre de bloque (2026-12-04): MapLibre + feed cursor + deep-link push con reconsulta

> Hechos verificados el **2026-12-04** con evidencia citada (comandos reales y `ruta:línea`). Esta sección **prevalece** sobre las menciones históricas de Google Maps / `maps-compose` / `MAPS_API_KEY` de las secciones §2, §3 y §7 (redactadas antes de la migración); esas filas no se borraron y se conservan como rastro histórico. Nada aquí es «aprobado» en lo que respecta a E2E (ver §10.7 bloqueos).

### 10.1 Gates reales ejecutados (2026-12-04)

| Gate | Comando real | Resultado |
|---|---|---|
| Compilación + pruebas unitarias | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` | **BUILD SUCCESSFUL** — **389 tests, 0 failures, 52 suites** |
| Lint | `.\gradlew.bat :app:lintDebug` | **BUILD SUCCESSFUL** — solo warnings de deprecación **preexistentes** (`Icons.AutoMirrored`/`Divider`) |
| Compilación Kotlin tras migración de mapa | `compileDebugKotlin` (tras migración MapLibre) | **OK** |

### 10.2 MapLibre + OpenFreeMap (reemplaza Google Maps)

| Pieza | Cambio | Evidencia |
|---|---|---|
| Versiones | Eliminados `mapsCompose` 6.12.2 y `playServicesMaps` 20.1.0; añadido `maplibreAndroid = "13.7.1"` → librería `org.maplibre.gl:android-sdk-opengl` (OpenGL ES, minSdk 24) | `gradle/libs.versions.toml:16,40-41` |
| Build app | Eliminados `leerMapsApiKey()`, `manifestPlaceholders["MAPS_API_KEY"]` y deps maps-compose/play-services-maps; añadido `libs.maplibre.android` | `app/build.gradle.kts:8,59-61` |
| Manifest | Eliminado el meta-data `com.google.android.geo.API_KEY` | `app/src/main/AndroidManifest.xml:32` (nota) |
| Application | `MapLibre.getInstance(this)` en `onCreate` antes de crear cualquier MapView | `EnverApp.kt:20-24` |
| Mapa paso 2 | Reescrito con `AndroidView` + `MapView` (SDK crudo) + estilo OpenFreeMap Liberty `https://tiles.openfreemap.org/styles/liberty`; lifecycle del MapView con `LifecycleEventObserver` (onStart/onResume/onPause/onStop); pin por `MarkerOptions().position()`; click vía `addOnMapClickListener`; contrato `selectedLat`/`selectedLng` preservado (líneas 430, 446-447); Geocoder y permisos FusedLocation conservados | `CreateOrderStep2Screen.kt:91-92,427-500` |
| Layout preservado | Mapa **240dp** alto, esquinas **24dp**, overlays («📌 14 rescatistas activos cerca» + banda inferior `EnverDarkGreen`) iguales | `CreateOrderStep2Screen.kt:431-435,502+` |

- **Nota técnica:** `maplibre-compose` 0.21.0 exigía compileSdk 37.2 (proyecto en 37.1) → se usó el **SDK crudo** MapLibre; no se tocó `compileSdk`.
- **Sin API key:** el mapa paso 2 ya no depende de `MAPS_API_KEY` (las filas históricas de clave de §2/§7 quedan obsoletas para el paso 2).

### 10.3 Feed con paginación por cursor

- `MAX_PAGINAS = 10` (`ApiPedidoSolicitanteRepository.kt:33`).
- `listarMisPedidos` / `listarDisponibles` / `listarAsignados` recorren `cursor`/`nextCursor` acumulando páginas con `distinctBy { it.id }` y cortan al agotar el cursor o alcanzar `MAX_PAGINAS` (`ApiPedidoSolicitanteRepository.kt:108-138,169-175,207-213`).
- Cualquier página con error → resultado `null` (**≠** `emptyList()`): error no se confunde con vacío.
- Soporte de página en el DTO: `OrdersApi.nextCursor` (`data/remote/OrdersApi.kt:6,30,220`) y `DeliveryApi.ResultadoPagina` (`DeliveryApi.kt:25,74`).

### 10.4 Deep-link push → reconsulta al backend

- `AppNavHost.kt` / `MainScaffold.kt`: parámetros `orderIdPush`, `pushRole`, `onPushPedidoConsumido` (`AppNavHost.kt:26,35,85`; `MainScaffold.kt:56`).
- Al recibir push **con sesión**, `MainScaffold` ejecuta `consultarEstado(id)` (**GET /orders/{id}**) y abre `PedidoFlowHost` con el estado **REAL** (solicitante) o entra a modo repartidor (`MainScaffold.kt:95-135`); **sin sesión** no consulta (la lista muestra el estado de sesión); **error/503/SinContrato** → mensaje honesto en la lista (`mensajePush` → `PedidosScreen.mensajeExterno`), **sin inventar etapa** (`MainScaffold.kt:121-132`).
- `PedidosScreen.kt`: parámetro `mensajeExterno` para mostrar el error de reconsulta push (`PedidosScreen.kt:71,103,112,122`).
- **Histórico:** `RescuerFlowHost` / `RescuerHomeScreen` abrían el subflujo solo si el ID aparecía en el feed. El flujo de repartidor vigente consulta el detalle independientemente del feed (ver §11D, P1).
- Contrato actualizado en `docs/CONTRATO_FCM.md` (deep-link reconsulta; emisor/registro de token siguen **NO IMPLEMENTADOS**).

### 10.5 Mensajes de diagnóstico HTTP (ya presentes, documentados aquí)

- `mensajeDeProblema` en `ApiPedidoSolicitanteRepository.kt:322` añade `(HTTP $it)` + `detail` truncado para DENEGADO/CONFLICTO/INDISPONIBLE/SERVIDOR/OTRO. Usado desde `:93,98,268,293,316`.

### 10.6 DEMO fuera del flujo de producción (ya verificado en turnos anteriores con gates verdes)

- Sin toggle DEMO en `RescuerHomeScreen`.
- Sin sesión → errores honestos en Home/Pedidos/RescuerFeed.
- DEMO solo en repo de tests (`DemoPedidoRepository` como doble de prueba).

### 10.7 Bloqueos (NO verificado — queda PENDIENTE, nunca aprobado)

| Bloqueo | Detalle |
|---|---|
| Backend en **503** (`temporarily_unavailable`) en TODAS las rutas de negocio | E2E físico (Oppo/Samsung), aceptación real, push entrante y multi-dispositivo en vivo: **BLOQUEADO**. |
| Sin `app/google-services.json` ni emisor FCM en backend | Push real **no verificable**; sin el JSON el plugin google-services no se aplica (build verde intencional). |
| Sin endpoint de refresh token | Sesión limitada a `expiresIn` (900 s). |

## 11C. P0 aceptación + P1 latencia de aviso (2026-12-04)

### 11C.1 Síntoma reportado y causa raíz (trazada)

**Síntoma (Samsung, rescatista):** al tocar «Tomar este rescate» el mensaje «No se pudo confirmar tu elegibilidad…» aparecía **duplicado**; el botón seguía habilitado pero la aceptación **nunca completaba**.

| # | Causa | Evidencia |
|---|---|---|
| 1 | **Doble render** del mismo texto de elegibilidad: gate estático en `RescuerDetallePedidoScreen` **y** `mensajeError` que `RescuerPedidoFlowHost.onAceptar` asignaba cuando `rescuerHabilitado != true` | `RescuerDetallePedidoScreen.kt` (bloque gate + `mensajeError`); `RescuerPedidoFlowHost.kt` `onAceptar` |
| 2 | **Accept HTTP nunca invocado** cuando la elegibilidad era `null` (desconocida) o `false`: el gate devolvía solo el mensaje, sin llamar `repo.aceptar()`; botón sin `enabled=false` → toque infinito sin progreso | `RescuerPedidoFlowHost.kt` `if (rescuerHabilitado == true \|\| pedido.esDemo) accionPrincipal() else mensajeError=…` |
| 3 | **`null` congelado:** `GET /users/me/rescuer-status` se consultaba una sola vez al entrar a `RescuerFlowHost`; Error/Red → `null` sin reintente; Home solo ofrecía re-enroll si `false`, no recheck si `null` | `RescuerFlowHost.kt` `LaunchedEffect(accountKey, token)`; `RescuerHomeScreen` CTA solo si `== false` |

**No es:** DTO mal mapeado (`rescuerEnabled` se lee bien en `UsersApi`), path/accept body erróneo (`DeliveryApi.accept` = POST sin body §23), ni 503 confundido con denegación (`null ≠ false` ya se distinguía en el modelo).

### 11C.2 Fix aplicado (sin bypass de elegibilidad)

- **`ElegibilidadAceptar`** (`data/rescuer/ElegibilidadAceptar.kt`): decisión pura `true→Aceptar` / `false→Deshabilitado` / `null→Reconsultar`; `botonHabilitado`; **`mensajeElegibilidad` fuente única**; `mensajeOperacionVisible` evita el duplicado con errores HTTP de accept.
- **Detalle:** botón deshabilitado **solo** si el servidor confirmó `false` (o flujo DEMO de tests); `null` → toque **reconsulta** `rescuer-status` y solo invoca accept si el servidor devuelve `true`.
- **`RescuerPedidoFlowHost.reconsultarElegibilidad`:** actualiza `elegibilidadLocal` + callback `onElegibilidadActualizada` al padre (badge Home).
- **Home:** `null` → «Revisar elegibilidad» (solo status §13); `false` → «Reintentar inscripción» (enrollment §14).
- **Mensajes distintos:** `false` = «Tu cuenta aún no está habilitada…»; `null` = «No se pudo confirmar… Toca… para revisarla de nuevo.»

### 11C.3 Condición de elegibilidad de la cuenta Samsung vs contrato

Para que `POST /orders/{id}/accept` no devuelva 403, el backend exige **`rescuerEnabled=true`** (§23). Camino del contrato (§14):

1. Cuenta activa + correo institucional + **teléfono** en el perfil.
2. `POST /users/me/rescuer-enrollment` con `acceptedRules:true` y `rulesVersion` autorizada → éxito `{"rescuerEnabled":true}` (flag apagado en backend → **503** en enrollment y `false` en status).
3. `GET /users/me/rescuer-status` debe devolver `true` en el momento de accept.

**Si la cuenta Samsung no tiene `true` en el servidor, el cliente no debe ni puede aceptar** (el fix no simula éxito). Pendiente del propietario/infra: verificar teléfono+enrollment de esa cuenta y el flag del backend DEV.

### 11C.4 P1 — traza de latencia de la notificación (10–15 s)

| Segmento | Estado | Nota |
|---|---|---|
| Backend crea `Publicado` → emisor | **NO existe** en contrato | sin endpoint push (§NOTIFICATIONS del inventario) |
| FCM → dispositivo | **bloqueado** | sin `google-services.json`; sin registro de token; servicio Android listo pero no invocado |
| Aviso local al usuario | **real, limitado** | solo mientras `RescuerHomeScreen` está visible (`LaunchedEffect`+`delay(5000)`); dedup en `SolicitudNotifier` |
| Lecturas por ciclo | **mejorado** | `listarDisponibles` + `listarAsignados` ahora **en paralelo** → ciclo `5 s + max(T1,T2)` (antes `5 s + T1 + T2`); **intervalo sin cambio** (exigiría medición en dispositivo) |

**Límite honesto:** sin FCM ni servicio en segundo plano, no hay notificación cuando la app está cerrada o en otra pantalla; el backend no emite push. Bajar el intervalo de 5 s sin baseline en hardware no se hizo (riesgo de batería/confiabilidad sin evidencia).

### 11C.5 Gates P0–P3 (2026-12-04)

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL — 414 tests / 0 failures / 54 suites · lint 0 errors** (`ElegibilidadAceptarTest` +6). Sin commits/push/PR. E2E físico Oppo→Samsung del accept corregido: **PENDIENTE**.

## 11D. FT-12, slice P0–P4: alta, aviso local y nombre del solicitante

### Flujo y evidencia de código

| Punto | Estado comprobado por inspección | Referencia |
|---|---|---|
| P0 · Alta | Antes el CTA de bienvenida disparaba el enrollment; un error de perfil podía devolver a primera visita. Ahora `GET /users/me` distingue teléfono ausente (`Ok` sin teléfono) de no verificado (fallo de consulta); no se envía el alta en ninguno de esos casos y se conserva el paso con su mensaje. Completar u omitir datos bancarios inicia el `POST /users/me/rescuer-enrollment` antes de bienvenida. Solo `Ok` con `rescuerEnabled=true` persiste el alta por cuenta y muestra bienvenida; el CTA solo navega. Al reabrir, `GET /users/me/rescuer-status` con `true` recupera el alta aunque falte la marca local. La marca local permite llegar a Home, no concede `accept`: manda la elegibilidad del servidor. | `RescuerFlowHost.kt:68–145,177–230,250–281`; `RescuerPedidoFlowHost` / `ElegibilidadAceptar` (§11C.2) |
| P1 · Aviso local | `SolicitudNotifier` entrega `orderId` y rol `rescuer`; la URI única por pedido distingue los `PendingIntent`. Con sesión, `MainScaffold` abre el modo repartidor sin consumir el ID al cambiar de modo; si falta completar onboarding, queda pendiente hasta Home. Allí se consulta `GET /orders/{id}` sin esperar al feed y se verifica que el ID coincida. Se rechaza un pedido cancelado; para abrir otros estados no publicados se comprueba la asignación a la cuenta mediante `assigned-to-me`. Home consume el ID al resolver la consulta y muestra el error del aviso separado del error del feed. No es una prueba de entrega FCM. | `SolicitudNotifier.kt:106–125`; `MainScaffold.kt:99–110,173–174`; `RescuerFlowHost.kt:250–281`; `RescuerHomeScreen.kt:237–286` |
| P2 · Nombre | `OrderDetail.requesterName` se lee como opcional y se propaga por el repositorio al modelo compartido (`nombreSolicitante`) y al modelo de repartidor. En refresh, el nombre del servidor prevalece; si falta, solo se conserva el previo para el mismo ID, sin inventar ni transferir un nombre entre pedidos. | `OrdersApi.kt:245`; `ApiPedidoSolicitanteRepository.kt:89`; `PedidoRemotoMapper`; `PedidoRepartidorMapper.kt:21`; `RescuerPedidoFlowHost.kt:88` |

### P3 · Gate ejecutado y verificado

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --max-workers=2` → **BUILD SUCCESSFUL (3m55s)** en la corrida final. Los dos intentos con límites de **300 s** y **360 s** expiraron; no cuentan como ejecuciones exitosas.

- **XML unitario:** `app/build/test-results/testDebugUnitTest/TEST-*.xml`, **422 pruebas en 55 suites, 0 fallos, 0 errores, 0 saltos**.
- **Lint:** `app/build/reports/lint-results-debug.txt`, **0 errores**.
- **Cobertura nueva (+8 pruebas netas):** un caso en `OrdersApiContractTest` para ausencia de `requesterName` en detalle y siete en `PedidoDetalleSolicitanteMapperTest` para el mapeo y la conservación del nombre. `NotificacionFeedDedupTest` y `UsersApiContractTest` son cobertura existente, no pruebas nuevas del tap ni del onboarding en dispositivo.

### P4 · Revisión visual y verificación pendiente

- **Revisión estática realizada:** paso bancario (feedback de alta), bienvenida (CTA), Home (error del aviso) y detalle de repartidor (nombre). `ENVER_UI_BASELINE.md` no inventaría los frames de repartidor: no hay comparación de esos frames contra baseline ni capturas de dispositivo. No se ejecutaron pruebas instrumentadas ni E2E de este slice.
- **Prueba física pendiente (solo un dispositivo en ADB):** publicar en Oppo (solicitante) y validar en Samsung (repartidor). Confirmar cuenta y flag en backend, `200` con `rescuerEnabled=true` para el enrollment y recuperación por status al reabrir; comprobar tap del aviso local en frío y caliente y que el detalle muestre el nombre real del solicitante también tras refresh.
- **Pendiente separado:** `PerfilScreen` muestra el teléfono, pero no permite editarlo; no se añadió edición en este slice.
- **Deuda preexistente, no corregida:** el polling sigue activo al abrir un detalle interno (`RescuerHomeScreen.kt:187–235,294–314`); el error de push `requester` con selección previa puede quedar oculto por el detalle anterior (`MainScaffold.kt:119–126`).
- **Estado:** registro técnico, no cierre humano. Sin commits/push/PR. Esta actualización no modifica código.

## 12. Auditoría integral FT-12 P0–P10

**2026-12-04 · Registro documental, no cierre de producción.** Se separa lo que exige el contrato, lo que muestra el árbol Android actual y lo que se observó en el dispositivo. Las correcciones de la matriz son propuestas pendientes, no cambios aprobados.

### Fuentes y precedencia

- **C2:** [catálogo MD](../DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md) y [JSON](../DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.json), source `65301218e49b76eab19f81884705bb3029a296e9`. Digest DEV **reportado**, no comprobado aquí en los hosts: `sha256:78ac69737334da2fbc9151fa3e8e1118e3088128155b20dc1ba740974f7037a8`.
- **C1:** [catálogo anterior](../DocumentacionActualizada/backend-api-contract.md), source `95ee6f113b2497e65dc1d3c823f5089f67fc634d`. Comparados cuatro pares C1 → C2:

  | Par | Diferencia relevante |
  |---|---|
  | `backend-api-contract.md` | Inventario por actor, autenticación, contrato y verificación DEV; CLABE propia con canario reportado y CLABE de pedido aún sin fixture. Se mantienen las condiciones de alta/accept y el PUT raw de media. |
  | `backend-api-contract.json` | Añade metadatos por operación (estado, actor, dependencias, pantalla y evidencia DEV); separa CLABE propia de la consulta por pedido. |
  | `backend-api-types.ts.txt` | Solo cambia el SHA del comentario; no cambian las declaraciones. |
  | `enver-mobile-api-context.md` | Actualiza procedencia, evidencia, fichas de CLABE y tabla de consumo; no es evidencia independiente del runtime. |

- También se leyeron el handoff Android [MD](../DocumentacionActualizada/DocumentacionActualizada2.0/ENVER_BACKEND_MOBILE_HANDOFF.md) y [JSON](../DocumentacionActualizada/DocumentacionActualizada2.0/ENVER_BACKEND_MOBILE_HANDOFF.json). Ambos resumen **29 READY + 2 READY_WITH_CONDITION** para 31 operaciones de negocio. Para estado se prefiere C2: **28 READY + 2 READY_WITH_CONDITION** (`rescuer-enrollment`, `accept`) **+ 1 E2E_PENDING** (CLABE por pedido), más **2 BACKEND_ONLY** y **0 rutas de notificaciones**. `READY` no significa E2E ni amplía derechos de cuenta, propiedad, asignación o elegibilidad. La [guía Android](../GuiaEnver/GUIA_INTEGRACION_BACKEND_ANDROID.md) de 21 endpoints queda como antecedente, no como fuente para resolver divergencias de wire.

### Evidencia física y del gate

- **E1 · Artefacto y dispositivo (agente principal):** árbol Git ya sucio antes de esta edición. ADB solo mostró **Oppo CPH2205**; app **1.0/1**, último update **2026-12-04 02:02:41**. Prefijo del hash del APK físico `351ce365`, distinto del APK local `0a4f2874`. No se instaló ni se debe instalar otro APK en esta pasada. No hay logs de Samsung. Ni la versión visible ni el código actual identifican el wire del APK instalado.
- **E2 · Logcat Oppo, tag `EnverUsers`, 12-04 (hora del dispositivo, no UTC inferido):** `GET /api/v1/users/me/rescuer-status` → **200 a las 14:34:25.611**, sin body observado. Después se ven **tres** `GET /api/v1/users/me` → **200**, cada uno seguido por un `POST /api/v1/users/me/rescuer-enrollment` → **503**, a las **14:34:29.692**, **14:34:33.021** y **14:36:09.845**. Se observaron códigos HTTP, no el JSON enviado ni el recibido. No se puede inferir categoría de error, validez/formato del teléfono, flags, `traceId`, si hubo `GET` posterior ni el estado resultante del alta.
- **E3 · Sonda PC (agente principal):** `GET /health` público → **200** real. Es liveness, no readiness; no prueba dependencias ni disponibilidad de rutas de negocio.
- **E4 · Gate del agente principal:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (12s)**. El unitario quedó **UP-TO-DATE**; últimos `app/build/test-results/testDebugUnitTest/TEST-*.xml`: **422 pruebas / 55 suites / 0 fallos**; `app/build/reports/lint-results-debug.txt`: **0 errores**. No es una corrida nueva de las pruebas ni evidencia del APK físico. Sin pruebas nuevas, instrumentadas ni E2E en esta pasada.
- **E5 · JVM fresca:** `.\gradlew.bat :app:testDebugUnitTest --rerun --max-workers=2` ejecutó la suite existente, **BUILD SUCCESSFUL (16s)**. Sin código ni casos nuevos en esta auditoría.
- **E6 · Origen del cliente auditado:** Gradle no define flavors ni sustituye el origen entre debug y release. `AuthApi.AUTH_BASE_URL` y `EnverApiV1.API_BASE_URL` coinciden con el DEV de C2; `AuthGraph` usa `EnverHttp` con ese origen para perfil/status/enrollment y pedidos/aceptación. `HttpURLConnection` arma origen + ruta completa y añade Bearer al transporte protegido, sin interceptor que reescriba el host. Las bases loopback encontradas pertenecen a JVM. E1 no verifica el wire del APK físico.

### Matriz de operaciones y trazabilidad P0–P10

La auditoría actual asigna P0 a fuentes y origen (E6), P1/P2 a contrato y diagnóstico del alta (E1–E3), P3 a validación por cuenta, P4 al aviso, P5 al nombre, P6 a imágenes, P7 a `accept`, P8 a pruebas (E4–E5), P9 a documentos y P10 al informe. Las etiquetas de los slices anteriores no son requisitos de esta auditoría.

| Operación adicional | Fuente y evidencia Android | Brecha y acción | Responsable |
|---|---|---|---|
| Auth | C2 §Auth; `AuthApi` + `SessionManager` (Keystore y expiración). No hay refresh. | Tratar 401 protegido en el alta según la sesión, sin interpretar un 403 como expiración. | Android |
| Teléfono | C2 §Editar perfil; `UsersApi.actualizarPerfil` ofrece PATCH con `PhonePatch.Valor`, pero `PerfilScreen` no lo invoca para editar teléfono. | E.164 (`+`, primer dígito ASCII 1–9 y resto ASCII, 3–16 caracteres totales); guardar valor confirmado, volver al alta y reintentar explícitamente. | Android |
| Rol activo | C2 §Cambiar rol activo; `UsersApi.activarRol` serializa el `PUT`; modo de `MainScaffold` no acredita permiso. | Mantener preferencia separada de autorización. | Android |
| Aceptación | C2 §Aceptar pedido; `DeliveryApi`, repo y `RescuerPedidoFlowHost.tomarRescate`. POST sin body; solo reconsulta status cuando el valor previo es `null`. | Para este encargo exigir GET reciente en la misma intención incluso si había `true`; 409 reconcilia y no avanza por simulación. E2E Samsung bloqueado hasta confirmar elegibilidad. | Android + QA; Backend para grant/flag |

Las rutas de negocio abreviadas en la matriz llevan prefijo `/api/v1`. Las referencias a tests señalan cobertura existente; E4 no la reejecutó. §11D y §11B conservan la numeración de sus slices históricos.

| Punto | Contrato | Fuente / sección | Implementación actual | Brecha | Evidencia | Corrección propuesta | Responsable |
|---|---|---|---|---|---|---|---|
| P0 · Alta, perfil y accept | Perfil propio, rol como preferencia, alta condicional y gate de elegibilidad. | C2 §Users, §Rescuer, §Eligibility, §Delivery/Accept; C1 mismas fichas. | `UsersApi`/`EnverHttp`: Bearer y JSON de alta con `acceptedRules:true` y `academic-v1`. `RescuerFlowHost` distingue teléfono ausente de consulta fallida; un teléfono no vacío no equivale a validación. Solo éxito con `true` adelanta el onboarding actual; al reabrir consulta status. `PerfilScreen` no permite editar teléfono. | Tres 503 del APK instalado; no hay GET inmediato tras éxito en el host actual, ni reconciliación ante fallo ambiguo; 503 y otros errores caen en el mensaje genérico (salvo conflictos específicos), sin cooldown de `Retry-After`. Versión efectiva y resultado físico no confirmados. | E1–E3; `UsersApi`, `RescuerFlowHost.kt:68–175`, `RescuerPedidoFlowHost.kt:196–237`, `ElegibilidadAceptarTest`. | Investigar con backend; separar estados confirmado/no habilitado/desconocido, reconciliar con GET y aplicar cooldown; diseñar editar teléfono. Validar gate: `true` del servidor → puede enviar accept, `false` → bloquea, desconocido → reconsulta y solo envía si `true`; nunca usar `activeRole` o alta local como permiso. | Backend/Infra + Android/Producto + QA |
| P1 · Avisos | Feed y detalle autenticados; no hay endpoints de notificaciones en 2.0. | C2 §Orders, §Capacidades no implementadas; audit §11D. | Aviso local desde polling, dedup, `PendingIntent` por `orderId`, retiene ID durante onboarding y reconsulta `GET /orders/{id}` sin depender del feed. Valida ID y asignación cuando aplica. Receptor FCM en Android no equivale a registro/emisor backend. | No se atribuye origen (local/FCM) a ningún aviso físico de esta pasada; no hay E2E ni medición de latencia. | `SolicitudNotifier`, `RescuerHomeScreen`, `MainScaffold`, `NotificacionFeedDedupTest`; E1. | Probar tap frío/caliente, dedup y error de lectura con dos equipos; FCM queda pendiente de contrato, configuración y emisor. | Android + QA; Backend/Infra para FCM |
| P2 · Nombre del solicitante | `OrderDetail.requesterName` es string no nulo en el contrato. | C2 §OrderDetail; audit §11D. | `OrdersApi` tolera ausencia; repo y mapper propagan al detalle. Un nombre nuevo prevalece; si falta se conserva el anterior solo para el mismo ID al refrescar. | No se observó un valor real del servidor ni su render en el equipo. | `OrdersApi.kt:245`, `PedidoRepartidorMapper`, `RescuerPedidoFlowHost`, `PedidoDetalleSolicitanteMapperTest`. | Con fixture sintético de otro usuario, validar nombre al abrir por aviso y tras refresh; no inventar ni transferir entre pedidos. | Android + QA |
| P3 · Gate | Evidencia de build, tests y lint no sustituye prueba física ni aprobación. | AGENTS §§3/6/8; constitución §A. | Gate exacto documentado en E4. | Unitarios no reejecutados; artefacto físico distinto. | E1/E4. | Tras un slice aprobado, ejecutar gate y pruebas de regresión nuevas; identificar por hash el artefacto de cualquier prueba física autorizada. | Android + QA |
| P4 · Alineación 2.0 y media | Inventario C2; reserva + PUT autenticado 201/200; CLABE por pedido `E2E_PENDING`; reportes sin evidencias en proveedor normal. | C1/C2 §Media; C2 §Inventario, §Reports, §Account Deletion, §Payments. | `MediaApi` aún usa multipart sin Bearer; carga no compatible. Avatar/banco locales no demuestran API remota. `DeliveryApi` tiene creación de reporte y `UsersApi` eliminación; no equivale a mediación ni pagos. | Wire de media y render remoto pendientes; handoff discrepa del catálogo; sin fixture CLABE por pedido y sin confirmación TLS extremo interno. | Comparación de fuentes; `MediaApi`, `CreateOrderFlowScreen`, `EnverImage`; tabla de imágenes abajo. | Reaprobar R13 y el slice de medio; separar reserva/subida/render y probar con fixture. No habilitar datos bancarios reales ni funciones no contratadas. | Android + Backend/Infra + Producto/QA |
| P5 · 503 y reintentos | Errores por HTTP + `code` cuando existe; reconciliar escrituras inciertas antes de repetir. | C2 §Reglas transversales, §Eligibility; audit §11B.2. | `EnverHttp` lee `Retry-After` en segundos; `ProblemasHttp` clasifica 503; `PedidoFlowHost` usa backoff 3→6→12→24→60 s y conserva el último pedido. | Ese backoff no es el de enrollment; no atribuir el 503 a una dependencia sin trazas. | E2/E3; `ProblemasHttpTest`, `EnverHttpWireTest`, `PedidoFlowHost`. | Aplicar política acotada a alta, impedir doble envío y mostrar recuperación sin inventar éxito. | Android + Backend/Infra |
| P6 · Permisos e imágenes | Backend recibe bytes JPEG/PNG y coordenadas conforme al contrato; no prescribe galería. | C2 §Media y §Crear pedido; audit §11B.2. | Cámara contextual con `TakePicture`/`FileProvider`; mapa con permiso en contexto; avisos al activar guardia donde aplica. | No hay prueba física de captura, denegaciones, ubicación ni render remoto; no asumir selector de galería. | `CreateOrderFlowScreen`, `CreateOrderStep2Screen`, `RescuerHomeScreen`; tabla de imágenes. | Verificar flujos y fallback en hardware sin ampliar permisos; revisar privacidad y baseline si cambia UI. | Android + QA + Seguridad |
| Regresión · Recompensa | `POST /orders/{id}/increase-reward`, `IncreaseRewardRequest`, UUID idempotente; 200 solo para operación admitida. | C2 §Rewards; audit §11B.1. | `DeliveryApi`, `ApiPedidoSolicitanteRepository`, `PedidoFlowHost` y UI de espera ya cableados. | No se confirmó aumento ni reintento tras fallo real en esta pasada. | `Aceptar403YRecompensaTest` (existente). | Conservar comportamiento; no repetir con un UUID nuevo ante resultado incierto. | Android + QA |
| P8 · Cancelación y transiciones | `cancel` y acciones de Delivery sin body, por actor/estado; 409 requiere reconsulta. | C2 §Orders/Cancel, §Delivery y máquina de estados; audit §11B.2. | `OrdersApi`, `DeliveryApi` y flujos de ambos roles; los motivos locales no amplían permisos ni se envían a `cancel`. | Sin regresión física reciente; no deducir que el rescatista pueda usar la ruta de cancelación del solicitante. | `OrdersApiContractTest`, `DeliveryApiContractTest`, `FlujoCompletoCicloTest`, `CancelacionRepartidorTest`. | Verificar cancelación y conflicto con ambos roles, y transición real sin éxito simulado. | Android + QA |
| P10 · Cierre documental | Trazabilidad y revisión humana, no firma automática. | AGENTS §§3/6; FT-12 spec/plan/tasks. | Esta sección centraliza contrato, evidencia y reporte. | Implementación, revisión SDD y salida a producción no cerradas. | Diff documental y E1–E4. | Revisar spec → plan → tasks con aprobación humana por paso antes de implementar; verificación física y revisión de arquitectura, seguridad y preservación visual según el slice. | Producto/revisor humano + Android + QA |

### Contrato de consumo y ejemplos sintéticos (no ejecutados)

Los modelos y errores por operación se definen en C2 §Detalle por operación y §Esquemas de respuesta compartidos; esto resume los puntos que Android debe verificar, no reemplaza las fichas. HTTPS al origen oficial, un `Authorization: Bearer <JWT>` por solicitud protegida; `Content-Type: application/json` UTF-8 solo cuando hay body JSON; `Accept: application/json, application/problem+json` es opcional. Operaciones sin body: cero bytes, no `{}` ni `null`; `204`: cero bytes de respuesta. No añadir query si la ficha no la admite. UUID D no cero, fechas ISO-8601 UTC y dinero como string decimal; `Idempotency-Key` solo en crear pedido y aumentar recompensa: mismo UUID y payload si se reintenta la misma intención.

| Operación (prefijo `/api/v1`) | Request → éxito/modelo | Matices de consumo |
|---|---|---|
| `POST /auth/register`, `POST /auth/login`, `POST /auth/logout` | Registro (`fullName`, `email`, `password`, `phone` opcional no nulo) → `201 RegisterResponse`; login (`email`, `password`) → `200 LoginResponse`; logout autenticado sin body → `204`. | Registro y login sin Bearer; registro no abre sesión. Login entrega `accessToken`, `tokenType`, `expiresIn` (900 s por contrato); no hay refresh ni recuperación. |
| `GET`/`PATCH /users/me`; `PUT /users/me/active-role` | GET sin body, `ProfilePatch` (`fullName` y/o `phone`), o `ActiveRoleRequest` (`activeRole`: `Solicitante` o `Rescatista`) → `200 ProfileResponse`. | `phone` E.164; omitir campo para conservarlo, `null` para limpiar teléfono. Perfil devuelve `id`, `fullName`, `email`, `phone`, `activeRole`, `rescuerEnabled`, `rescuerLevel`, `rating`. El modo no cambia elegibilidad. |
| `GET /users/me/rescuer-status`; `POST /users/me/rescuer-enrollment` | GET sin body; POST `EnrollmentRequest` (máximo 4096 bytes) → `200 RescuerStatus`: boolean `rescuerEnabled` y `rescuerLevel` string nullable. | Alta nueva: cuenta activa, correo institucional, teléfono válido, flag y versión autorizada. C1 y C2: `academic-v1` es ejemplo del checkout, no garantía en runtime. `false` es respuesta confirmada, no equivale a fallo/estado desconocido. |
| `GET /orders`, `/orders/mine`, `/orders/assigned-to-me`, `/orders/{id}` | Sin body → `200`, páginas `OrderFeedPage`/`OrderSummaryPage` (`items`, `nextCursor`) o `OrderDetail`. | Usar cursor opaco según ficha; detalle sujeto a visibilidad. `requesterName` no nulo por contrato; `imageUrl` temporal o `null`; instrucciones y adjunto del detalle sujetos a proyección. |
| `POST /orders`; `POST /orders/{id}/increase-reward` | `OrderCreateRequest` → `201` o `200 OrderDetail`; `IncreaseRewardRequest` → `200 OrderDetail`. | Idempotencia en ambas; coordenadas como par o ausentes; `mediaId` solo tras subida confirmada. Recompensa en pedido propio publicado y sin asignar. |
| `POST /orders/{id}/{acción}` | `cancel`, `accept`, `start-delivery`, `arrive`, `request-completion`, `confirm-completion`: Bearer, sin body → `200 OrderDetail`. | Usar actor/estado de C2; cancel y confirmación son del solicitante; `accept` exige rescatista elegible distinto del solicitante. No adelantar estado local ante 409. |
| `POST /orders/{id}/rating`; `POST /orders/{id}/reports`; `GET /users/me/reports`; `GET /reports/{id}` | `RatingRequest` (`score` 1–5, `comment` opcional) o `ReportRequest` (`category`, `description`, sin adjunto activo) → `201` o `200`; lecturas → `200 ReportPage`/`ReportDetail`. | Rating solo del solicitante tras completado; reportar en entrega activa. Reportes propios, sin estado/resolución ni mediación operativa. |
| `DELETE /users/me`; `GET`/`PUT`/`DELETE /users/me/rescuer-payment-details`; `GET /orders/{id}/rescuer-payment-details` | Borrar cuenta → `204`. CLABE propia: GET sin body y PUT `PaymentPair` → `200 MaskedPaymentDetails` (`titular`, `clabeLast4`); DELETE → `204`. Por pedido: GET sin body → `200 PaymentPair` (`titular`, `clabe` de 18 dígitos como string). | Cuenta: login reciente y sin entrega activa. CLABE por pedido: solo solicitante activo del pedido propio activo y rescatista distinto, activo, asignado y con datos; falta fixture. Canario propio reportado por backend, no comprobado aquí; no implica transferencias ni wallet. No usar datos bancarios reales sin confirmación de TLS interno. |

Ejemplo del JSON que serializa **el árbol actual**, no una captura del APK físico, y respuesta esperada por contrato para un alta confirmada:

```http
POST /api/v1/users/me/rescuer-enrollment
Authorization: Bearer <JWT_DE_FIXTURE>
Content-Type: application/json

{"acceptedRules":true,"rulesVersion":"academic-v1"}
```

`200 RescuerStatus` de ejemplo: `{"rescuerEnabled":true,"rescuerLevel":null}`. Confirmar versión autorizada antes de probar; tras una escritura exitosa o de resultado incierto, **propuesta Android**: consultar `GET /api/v1/users/me/rescuer-status` con Bearer y sin body, sin reenviar ciegamente. Ejemplos de cuerpos independientes: PATCH `{"phone":null}`, modo `{"activeRole":"Rescatista"}`, crear `{"selectedCategory":"Papelería","orderTitle":"Pedido de prueba","tarifa":"25.00","deliveryTime":"Ahora"}`, recompensa `{"incremento":"10.00"}`, rating `{"score":5,"comment":null}`, reporte `{"category":"Otro motivo","description":"Descripción de prueba"}`.

**Errores:** usar HTTP y `code` si existe; `application/problem+json` puede incluir `type`, `title`, `status`, `detail?`, `instance?`, `code`, `traceId` y en algunos 400 `errors` por campo. El router/edge puede devolver otro formato o ningún body. Ejemplo ficticio, **no** respuesta del Oppo: `{"type":"about:blank","title":"Conflict","status":409,"code":"rescuer_rules_version_conflict","traceId":"<TRACE_DE_FIXTURE>"}`.

| HTTP | Acción Android esperada |
|---|---|
| `400 validation_failed`, `413 payload_too_large`, `415 unsupported_media_type` | Corregir entrada/tamaño/formato; no reintentar igual. |
| `401 authentication_failed`, `403 forbidden` | 401 protegido: restablecer sesión según contrato (`WWW-Authenticate: Bearer`); 403: conservarla, revisar actor/alcance (o reautenticar si `reauthentication_required`). |
| `404 not_found` / `media_not_found` / sin código | No asumir visibilidad ni inventar datos; revisar ruta, recurso o reserva. |
| `409` | `rescuer_phone_required`: pedir teléfono válido, sin prometer edición desde el Perfil actual; `rescuer_rules_version_conflict`: obtener reglas autorizadas, no adivinar versiones. `order_state_conflict`: reconsultar; `idempotency_conflict`: no forzar otra escritura; distinguir `media_not_usable`, `reward_limit_exceeded`, `rating_already_exists`, `report_already_exists` y `active_delivery_conflict` según ficha. |
| `429 rate_limited`, `500 internal_error`, `503 temporarily_unavailable`, error de red | Respetar `Retry-After` en segundos si se emite; para 503/red conservar estado y reconciliar escrituras inciertas antes de reintentar; modo, estado y éxito no se deducen de un fallo. No exponer `detail` crudo, JWT, teléfonos, CLABE o URLs temporales; canal restringido para correlación de soporte. |

### Media e imágenes

**El multipart antiguo ya era incompatible con C1; no es una ruptura introducida por C2.** C1/C2 §Media: `POST /api/v1/media/presign` autenticado con JSON `MediaPresignRequest`, p. ej. `{"fileName":"fixture.jpg","contentType":"image/jpeg"}` → **201** `MediaPresignResponse` de ejemplo:

```json
{"mediaId":"419cdf77-8039-4ef2-927b-302068d35b51","expiresIn":300,"imageUrl":null,"uploadMethod":"PUT","uploadUrl":"/api/v1/media/419cdf77-8039-4ef2-927b-302068d35b51/upload"}
```

Resolver `uploadUrl` relativa contra el **mismo origen HTTPS** (no duplicar `/api/v1`, no seguir redirecciones a otro origen con Bearer). Enviar `PUT /api/v1/media/{mediaId}/upload` con `Authorization: Bearer <JWT_DE_FIXTURE>`, `Content-Type: image/jpeg` o `image/png` **exactamente** el reservado, sin parámetros ni `Content-Encoding`, y `Content-Length` igual al número real de bytes del fixture (**1 B–5 MiB** inclusive). Body: bytes crudos del archivo, sin multipart, `uploadFields`, base64, ni URI escrita como texto. Solo tras **200** con `MediaUploadResponse` (`{"mediaId":"419cdf77-8039-4ef2-927b-302068d35b51"}` para el ejemplo) y el ID correspondiente, asociarlo al JSON de Create. Un 201 de reserva no confirma la subida; consultar C2 §Media para 404/409/413/415 y caducidad de la reserva.

| Superficie | Evidencia del código actual | Brecha / verificación pendiente |
|---|---|---|
| Cámara, preview y publicación | `CreateOrderFlowScreen` usa permiso contextual y `TakePicture` con URI de `FileProvider`; preview local. No hay consumidor de `AuthGraph.mediaApi` en el flujo de publicación y `ApiPedidoSolicitanteRepository` envía `mediaId = null`. `MediaApi` conserva código `POST multipart` sin Bearer; no implementa el `PUT` contratado. | Corregir tanto el wire como su conexión al wizard; validar cámara/denegación y reserva→upload→asociación en hardware sin asumir galería ni ampliar permisos. |
| Feed y `ArticleDetailScreen` | `OrdersApi` lee `imageUrl` en items; `HomeScreen` y `ArticleDetailScreen` pueden pasar `ImageSource.Remote`; `EnverImage` renderiza un placeholder para Remote. | Un URL presente no prueba render; validar `null`, caducidad y fallback sin registrar URL ni reutilizar Bearer de la API para lectura externa. |
| Detalle remoto del pedido | `OrdersApi` y el mapeo a modelo de detalle actual no propagan `imageUrl`, aun cuando C2 lo proyecta como nullable. | Cablear y probar luego del SDD; diferenciar ausencia, expiración y acceso denegado; verificar apertura y refresh. |
| Avatar y recursos empaquetados | `PerfilScreen` usa avatar local; `ImageSource.Local` y drawables cubren recursos locales. | No hay prueba de upload/sync del avatar; conservar recursos y placeholders, no tratarlos como evidencia de imagen backend. |

### Reporte para Backend/Infra — enrollment 503 en DEV

**Pendiente de envío/diagnóstico.** Evidencia: Oppo CPH2205, app 1.0/1, APK físico `351ce365` (no corresponde a `0a4f2874` local), tag `EnverUsers`. El 12-04 hubo status GET 200 **14:34:25.611** sin payload disponible y tres pares perfil GET 200 → enrollment POST **503** a **14:34:29.692**, **14:34:33.021** y **14:36:09.845** (hora del dispositivo; correlacionar zona y desfase antes de buscar). `/health` 200 desde PC solo acredita liveness. Sin captura de body/cabeceras ni logs de Samsung; causa interna no determinada.

1. Con fixture institucional activo y autorizado en DEV, confirmar privadamente los prerrequisitos y la versión de reglas. Iniciar sesión, consultar perfil y status, abrir alta de rescatista, aceptar reglas y completar u omitir el paso bancario; observar un `POST` y consultar status después. Registrar hora/zona y sólo identificadores de correlación en canal restringido; no adjuntar PII, token ni datos bancarios.
2. Correlacionar las tres ventanas entre edge/ALB y origen para ubicar emisor del 503; comprobar si se generó `ProblemDetails` (HTTP + `code`, `traceId`/`X-Correlation-ID` si existen). Confirmar en **api-a y api-b** digest y configuración efectivos (`RescuerEnrollment.Enabled`, versión autorizada), y salud/errores de la dependencia usada por el alta. Son verificaciones solicitadas, no atribución de causa.
3. **Esperado con prerrequisitos confirmados:** `POST` → **200** con `rescuerEnabled:true` y posterior `GET /users/me/rescuer-status` → **200** con `rescuerEnabled:true`; reproducir en un artefacto identificado antes de probar el gate de `accept`. Si no se cumple, devolver origen, código y evidencia redactada y acordar el siguiente paso con Android.

**Seguimiento:** [§13.1](#131-alta-de-rescatista-bloqueo-antes-del-post) identifica el aviso previo al POST en el cliente actual. No añade un cuarto 503 ni resuelve el origen de los tres anteriores.

### Seguimiento FT-13 antes de aprobación

- El propietario informa que el mensaje genérico se repite en otra ejecución local. No hay una traza nueva que permita atribuirle el mismo HTTP que a E2: los tres 503 históricos siguen siendo la última evidencia HTTP autenticada disponible. `EnverUsers` imprime operación, fase, HTTP y duración, no cuerpo ni correlación. `ProblemasHttp` conserva `status`/`code`/`detail` acotado y `Retry-After`; no conserva `traceId` ni `X-Correlation-ID`. Acotar `detail` no lo vuelve apto para UI ni para logs. En caso de I/O después de recibir cabeceras, `EnverHttp` puede devolver solo un fallo de red aunque ya haya registrado el HTTP.
- **Wire y cobertura:** `UsersApiContractTest.inscripcion_envia_accepted_rules_boolean_y_version` comprueba la ruta, método y JSON exactos con un doble; usa **201** como respuesta simulada, aunque C2 exige **200**. `EnverHttpWireTest` prueba JSON y Bearer en un POST a loopback, pero no prueba la cadena conjunta de Enrollment POST→GET. El PATCH llama a `HttpURLConnection` con fallback por reflexión; su prueba de contrato con un doble no demuestra que PATCH se transmita en Android. Planificar una comprobación de wire del PATCH y del Enrollment con credenciales de fixture, sin usar las cuentas físicas durante los slices.
- **Avisos:** `MainActivity.onNewIntent` asigna un `NotifExtras` cuyos campos participan en igualdad estructural. Con los mismos extras consecutivos, Compose puede no emitir otra entrega después de haberse consumido la anterior. Los criterios deben distinguir una recreación (no reabrir un aviso ya consumido) de un nuevo toque legítimo al mismo ID (resolverlo una vez); la deduplicación de emisión del aviso no sustituye esta distinción.
- **Línea base revalidada:** `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL (11 s); `:app:testDebugUnitTest --rerun --max-workers=2` → BUILD SUCCESSFUL (13 s), XML 422 pruebas / 55 suites, sin fallos, errores ni omisiones; lint 0 errores. Sin cambios de producción ni pruebas nuevas para FT-13. El APK `app/build/outputs/apk/debug/app-debug.apk` es la línea base, no la entrega final para probar.
- **Dependencias separadas:** se puede implementar y verificar con dobles tras las aprobaciones SDD sin esperar hardware ni el diagnóstico de DEV. Antes de un envío real de Enrollment hace falta la versión y el texto autorizado; la validación física se agrupa al final en una sola ronda del propietario, con el mismo artefacto en ambos equipos. Ningún APK instalado ni escrito en DEV en esta pasada.

## 13. FT-13: verificación parcial

**2026-12-05 · Registro T7.3.** Esta sección actualiza el estado de FT-13; §12 y su seguimiento previo a la aprobación se conservan como evidencia histórica. El propietario respondió **«Mantener alcance actual»** al pedir incluir `OrdersRepository.kt` y `MainScaffold.kt` en T6.1. La publicación confirmada aún entrega solo el ID a la UI; no se cambió ese flujo ni se añadió una URL del feed o una lectura extra. T6.1–T6.3 permanecen abiertas.

**Ejecutado por el agente principal:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (24s)**. XML: **532 pruebas / 59 suites / 0 fallos, errores u omisiones**; lint: **0 errores**. [Registro T7.1 y rutas de reportes](../specs/FT-13-backend-20/tasks.md#evidencia-t71). `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `B81C29D5FF27BBDA952D5E1C07BEFDFD4781FFC3BA78B84BD82B4847B0F44C6C`: **APK parcial, no final ni instalado**. No se volvió a ejecutar Gradle para esta actualización documental.

| Aceptación del [spec firmado](../specs/FT-13-backend-20/spec.md#6-criterios-de-aceptación-observables) | Evidencia técnica y límite |
|---|---|
| A1 · Perfil | [T0.1/T1.x](../specs/FT-13-backend-20/tasks.md#evidencia-t01): evaluación documental de OkHttp 5.1.0, no seleccionado. P bloqueado por D1. Sin wire PATCH ni revisión de seguridad de la dependencia; faltan compatibilidad y resolución efectivas en Gradle y autorización separada antes de tocar build. |
| A2 · Alta | [T2.4](../specs/FT-13-backend-20/tasks.md#evidencia-t24) y [T2.5](../specs/FT-13-backend-20/tasks.md#evidencia-t25): `UsersApi`/`AltaRescatista` verifican POST→GET con fixture; la acción expresa es [finalizar el Paso 2](#132-alta-de-rescatista-finalizacion-del-paso-2). Sin texto/versión D2 ni entrega confirmados por Producto/Backend, no se habilita el POST real. |
| A3 · Accept | [T3.1](../specs/FT-13-backend-20/tasks.md#evidencia-t31): guard de intención vigente en host/repositorio, GET `true` fresco antes del POST de cero bytes. **35 JVM dirigidas**; aceptación visual humana y ejecución con elegibilidad real pendientes. |
| A4 · Recuperación | [T2.1–T2.3](../specs/FT-13-backend-20/tasks.md#evidencia-t21): generación vigente, clasificación HTTP/espera y correlación privada con fixture. D3 conserva lo aprobado; D4 real sin formato ni canal restringido confirmados: no divulgar. |
| A5 · Aviso y nombre | [T4.1–T4.3](../specs/FT-13-backend-20/tasks.md#evidencia-t41): identificación por entrega, resolución de detalle exacto y nombre limitado a ID/sesión en refresh. JVM y revisión estática; no hay prueba física ni atribución a FCM. |
| A6 · Regresiones | [T3.2](../specs/FT-13-backend-20/tasks.md#evidencia-t32): **96 JVM dirigidas / 487 en suite completa**, lint **0 errores**, sin cambios de producción en cancelación. [T3.3](../specs/FT-13-backend-20/tasks.md#evidencia-t33): recompensa con intención retenida y total confirmado en fixture. Sin aceptación en hardware. |
| A7 · Subida | [T5.1–T5.3](../specs/FT-13-backend-20/tasks.md#evidencia-t51): `MediaApi` usa PUT autenticado binario al mismo origen, no el multipart histórico. Asociación y confirmación en el flujo de publicación verificadas localmente. El lint posterior de T5.1 lo ejecutó el **agente principal** (`BUILD SUCCESSFUL`, **6m24s**), no el propietario. Cámara/denegación y recorrido físico pendientes. |
| A8 · Render | [T6.1–T6.3](../specs/FT-13-backend-20/tasks.md#evidencia-t61): proyección bloqueada por alcance; cargador y render no iniciados. La proyección en feed no acredita render y `Remote` mantiene el fallback. Backend/Seguridad: descarga real sujeta a hosts, límites y TTL autorizados (D4). |

**DEV y ronda final pendientes (D5).** Siguen vigentes el [reporte para Backend/Infra](#reporte-para-backendinfra--enrollment-503-en-dev) y los tres `POST rescuer-enrollment` **503** del Oppo tras GET de perfil 200: **14:34:29.692, 14:34:33.021 y 14:36:09.845 del 2026-12-04**, hora del dispositivo, zona sin confirmar. Sin causa interna determinada ni nuevo HTTP atribuible al mensaje genérico. No se hizo una nueva solicitud ni prueba en DEV; Backend/Infra conserva el cotejo histórico y QA/propietario los prerrequisitos vivos para la única ronda Oppo/Samsung, sobre el futuro APK final.

**Preservación solo estática:** sin capturas, instrumentación (`.\gradlew.bat :app:connectedDebugAndroidTest`, pendiente de entorno autorizado) ni aceptación visual humana. Sin cambios de código, instalación ni commits en esta actualización. T7.1/T7.2 de FT-13 y Fase C siguen abiertas. La T7.2 de FT-12 (rúbrica) sigue pendiente por falta del texto oficial; CLABE por pedido continúa `E2E_PENDING` y fuera de alcance.

### 13.1. Alta de rescatista: bloqueo antes del POST

**Evidencia histórica (T2.4/T2.5).** En esa revisión de `RescuerFlowHost.kt`, al intentar aceptar las reglas sin fixture, el callback asignaba `ConsentimientoRequerido` y mostraba «La inscripción no está disponible sin reglas vigentes autorizadas.» antes de cualquier `POST /users/me/rescuer-enrollment`. Ese momento del aviso fue sustituido por la [finalización del Paso 2 (§13.2)](#132-alta-de-rescatista-finalizacion-del-paso-2). `AuthGraph.kt` construye `UsersApi(http)` normal, sin proveedor D2, y `AltaRescatista.kt` no admite consentimiento para ese cliente. [C2, líneas 1209–1264](../DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md#L1209-L1264) declara que no hay catálogo de reglas: `academic-v1` es un ejemplo, no la versión efectiva de DEV ni una autorización para enviar. Un `GET /users/me/rescuer-status` con `false` confirma que la cuenta no está habilitada en esa lectura; no revela si existe un grant ni si el flag está apagado.

**Cambios y pruebas.** El método heredado `UsersApi.inscribirRescatista`, sin consumidores productivos, ya no tiene el valor por defecto `academic-v1`: requiere versión explícita y comparte la validación ASCII. `AltaRescatista` retiene el problema normalizado de un POST ambiguo cuando el GET posterior confirma `false`; `RescuerFlowHost` muestra el mensaje seguro asociado y mantiene la elegibilidad en `false`. `AltaRescatistaTest` añade tres casos: cliente normal con el ejemplo (solo GET), POST 200 → GET `false`, y POST 503 → GET `false` sin otro POST. `UsersApiContractTest` cubre el 200 con versión explícita. Son pruebas locales, no evidencia de alta en DEV. Véanse [T2.4](../specs/FT-13-backend-20/tasks.md#evidencia-t24) y [T2.5](../specs/FT-13-backend-20/tasks.md#evidencia-t25).

**Gate aportado:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (4m4s)**; **535 pruebas / 59 suites / 0 fallos, errores u omisiones**, lint **0 errores**. SHA-256 del APK parcial: `599ADCB5FC1B698708B8B1F6750DF3B900DBD9EB458C1196FEB5F5DB77D4A753`. No se reejecutó el gate en esta edición documental ni se instaló el APK; no es el artefacto final.

**Límite en vivo.** Sin dispositivos ADB ni acceso autorizado a logs del backend. El `/health` público 200 solo acredita liveness. Los [tres 503 históricos del Oppo](#reporte-para-backendinfra--enrollment-503-en-dev) no tienen `code` de aplicación, trazas ni status posterior disponibles; no se determinó su origen o causa ni hubo un nuevo POST real. El aviso local no permite atribuirles una causa común.

**Pendientes.** PATCH T1.1/T1.2 no implementado (D1). No hay fuente contractual que entregue el par D2: Producto/Backend deben confirmar texto canónico, versión autorizada y mecanismo de entrega para DEV. Backend/Infra debe aportar flag y versión efectiva por instancia, origen y logs históricos redactados por canal autorizado, y acordar con QA un escenario de canario con fixture autorizado. D4 sigue abierta: correlación solo en loopback, no habilitada para DEV. Sin aceptación visual humana, verificación física ni cierre de Fase C o de FT-13.

### 13.2. Alta de rescatista: finalización del Paso 2

**Decisión del propietario en esta conversación (T2.5, R3/R4 → A2).** Finalizar el Paso 2 es la acción inequívoca de inscripción. Esto sustituye el cableado histórico del CTA separado «Enviar inscripción»; no se añade CTA ni pantalla de autorización. `RescuerFlowHost` conecta los callbacks existentes «Completar tu perfil de repartidor» (valida los campos si se elige esa opción) y «Omitir por ahora» (sin datos bancarios) a una sola finalización. `RescuerBankScreen`, los campos y las validaciones quedan intactos.

**Reglas y navegación.** `RescuerRulesScreen` recibe del host el estado del checkbox, en memoria y ligado a la sesión y al par texto/versión. Desmarcado no avanza; marcado llega al Paso 2 sin depender de D2. Tanto la flecha como el Back del Paso 2 conservan la marca al volver a reglas dentro del flujo; salir o rechazar la limpia. No se persiste el checkbox ni se conserva el borrador bancario entre pantallas.

**Límite de inscripción.** Sin reglas autorizadas, al finalizar se muestra el resultado local `InscripcionNoDisponible` («La inscripción aún no está disponible. Tu perfil no se activó.»), con **cero POST**. Con fixture sintético autorizado para el par, la finalización queda protegida por un guard de operación en curso: GET de elegibilidad previo, GET de perfil para verificar teléfono, un solo POST si se cumplen los prerrequisitos y GET posterior de estado para confirmar. Solo el `true` de ese GET para la sesión vigente confirma el alta; no se repite automáticamente el POST. `AltaRescatistaTest` revalida la transición y usa el preflight real contra el servidor loopback en el caso de confirmación. [Archivos y evidencia T2.5](../specs/FT-13-backend-20/tasks.md#finalizacion-del-paso-2-evidencia-t25).

**Contrato y pendientes.** [C2](../DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md#L1209-L1264) exige ambos campos: `acceptedRules` (solo `true`) y `rulesVersion` (la versión efectiva autorizada). No hay endpoint de reglas ni se añadió un mecanismo externo. **D2 sigue pendiente:** Producto y Backend deben pegar el texto y la versión canónicos y confirmar el mecanismo de entrega en DEV. El flag `RescuerEnrollment.Enabled` vigente no se probó. Los [tres 503 históricos](#reporte-para-backendinfra--enrollment-503-en-dev) fueron respuestas HTTP y no equivalen al aviso local de esta revisión ni quedan diagnosticados por él.

**Evidencia aportada y límites.** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (3m31s)**; XML **536 pruebas / 59 suites / 0 fallos, errores u omisiones**, lint **0 errores**, `git diff --check` limpio. Gradle no se reejecutó en esta edición documental. `visual-preservation` realizó una revisión estática y anotó la diferencia frente al registro histórico del CTA separado. El propietario la solicitó expresamente en esta conversación; eso no acredita equivalencia visual ni cierra la revisión visual. Sin DEV, instrumentación, instalación ni firma o cierre de Fase C o de FT-13.
