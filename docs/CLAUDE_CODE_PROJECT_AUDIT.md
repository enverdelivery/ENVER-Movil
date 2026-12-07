# ENVER — Fase 0: análisis integral del proyecto, seguridad, APIs y bloqueo de inscripción

> **Fecha de la auditoría:** 2026-12-05 · **Rama:** `feat/rescuer-profile-flow` · **HEAD:** `6767222` (2026-11-27) más cambios locales sin commit.
> **Naturaleza:** inspección en solo lectura. Este informe es el **único archivo creado**. No se compiló, no se ejecutaron pruebas, no se instaló nada, no se llamó a DEV, no se crearon cuentas ni pedidos, no hubo commits ni push.
> **`Memoria.md` no se actualizó** (lo pide `AGENTS.md` §6, pero el encargo de esta fase prohíbe modificar otros archivos). Queda como pendiente de la siguiente fase.
> **No es** un pentest, un escaneo de vulnerabilidades de dependencias ni una aprobación de seguridad.

## Cómo leer la evidencia

| Marca | Significado |
|---|---|
| **[COD]** | Código o configuración existente, verificado por inspección estática hoy. |
| **[LOCAL]** | Probado en JVM local; resultado tomado de reportes **ya existentes** (no re-ejecutados). |
| **[DEV-H]** | Observación histórica en DEV o en dispositivo registrada en documentos del repo; no re-verificada. |
| **[DESC]** | Desconocido / requiere dispositivo, backend o decisión humana. |

`SRC/` abrevia `app/src/main/java/com/uttt.enverdelivery/app/` (la carpeta se llama literalmente `uttt.enverdelivery`). `TEST/` abrevia `app/src/test/java/com/uttt.enverdelivery/app/`. Los números de línea corresponden al árbol de trabajo de hoy.

---

## 1. Resumen ejecutivo

1. **La inscripción de repartidor no puede completarse con este código, responda lo que responda el backend.** El mensaje «La inscripción aún no está disponible. Tu perfil no se activó.» se genera **localmente y sin enviar ningún POST**: no existe en producción ningún proveedor de reglas ni una ruta que envíe el alta (§6). [COD]
2. **Hay un segundo bloqueo detrás:** el alta exige teléfono E.164; el registro lo deja opcional y ninguna pantalla permite añadirlo después (`PATCH /users/me` está codificado pero sin consumidor). [COD]
3. **Los tres 503 del 4-dic son un asunto distinto y siguen sin causa demostrada.** Se enviaron desde un APK diferente al código local. [DEV-H]
4. **Defecto nuevo probable y grave:** `PerfilScreen` hace `GET /users/me` y `DELETE /users/me` en el hilo principal; en Android eso lanza `NetworkOnMainThreadException`, que el transporte convierte en «error de red». «Eliminar cuenta» y la lectura de perfil en esa pantalla fallarían siempre. Deducido del código; **falta reproducirlo en dispositivo**. [COD]
5. **Varias pantallas de pedido aparentan éxito o no hacen nada:** el reporte se marca como enviado aunque falle; cancelar vuelve a la lista aunque falle; «Pedir» en el detalle de artículo no produce ningún efecto visible; cancelar como repartidor nunca puede funcionar. [COD]
6. **Pruebas:** 536 pruebas unitarias en 59 suites, 0 fallos (reportes de hoy 12:37–12:38 hora local). Cero pruebas de interfaz; la única instrumentada es la de plantilla. [LOCAL]
7. **Seguridad:** no se halló vulnerabilidad crítica por inspección estática (esto no demuestra que no existan). Faltan R8, SCA real, CD, moderación de contenido y pruebas en dispositivo. El **workflow de CI tiene una clave YAML duplicada** (probablemente inválido) y un **paso SCA que no analiza nada**. [COD]
8. **Las 26 preguntas no están en el repositorio**; el propietario las pegó en la conversación. No llegaron criterios de puntuación. El 69,4 % documentado es una fórmula interna, fechada el 29-nov y desactualizada.
9. **Riesgo operativo:** casi todo el trabajo desde el 27-nov está sin commit (39 archivos modificados, +3 761/−731 líneas, y 195 archivos sin seguimiento). [COD]

---

## 2. Arquitectura y mapa de carpetas

### 2.1 Identidad y propósito

ENVER es una app Android (un solo módulo, `:app`) de encargos entre estudiantes del campus UTTT: un **solicitante** publica un pedido con tarifa y punto de entrega; un **repartidor** (compañero habilitado) lo acepta y lo lleva. El pago es fuera de la app (el contrato declara que no hay transferencias ni wallet).

| Usuario | Cómo se determina | Permisos reales |
|---|---|---|
| Cuenta activa (solicitante) | JWT de login; registro con correo `@uttt.edu.mx` | Publicar, consultar, cancelar mientras esté Publicado, aumentar recompensa, confirmar, calificar, reportar |
| Repartidor habilitado | `rescuerEnabled=true` según `GET /users/me/rescuer-status` (lo concede el servidor) | Aceptar y avanzar la entrega |
| `activeRole` | Preferencia, **no** permiso (contrato, reglas transversales) | — |

**Responsabilidades:** el backend autoriza (propiedad, asignación, elegibilidad, estados, idempotencia). El cliente valida formato, guarda sesión, evita doble toque y reconcilia. El cliente no es una barrera de seguridad.

### 2.2 Estado de las funciones

| Función | Estado | Evidencia |
|---|---|---|
| Registro / login / logout | Completa en código; [LOCAL]; login y publicación observados por el propietario [DEV-H] (`Memoria.md:218-220`) | `SRC/data/AuthRepository.kt`, `SRC/data/remote/AuthApi.kt` |
| Sesión persistente (≤ 900 s) | Completa en código; dispositivo [DESC] | `SRC/data/session/` |
| Crear pedido (4 pasos, mapa, foto) | Completa en código; [LOCAL] | `SRC/ui/screens/createorder/`, `SRC/data/OrdersRepository.kt` |
| Feed, mis pedidos, detalle | Completa en código; [LOCAL] | `SRC/data/pedido/ApiPedidoSolicitanteRepository.kt` |
| Aceptar y avanzar entrega | Completa en código; E2E con cuenta habilitada [DESC] | `SRC/ui/screens/rescuer/RescuerPedidoFlowHost.kt` |
| Aumentar recompensa | Completa en código; [LOCAL] | `SRC/ui/screens/pedido/PedidoFlowHost.kt:244-266` |
| Confirmar y calificar | Parcial: los errores se tragan sin mensaje | `PedidoFlowHost.kt:372-420` |
| Reportar | **Defectuosa:** marca enviado aunque falle; la evidencia elegida no se envía | `PedidoFlowHost.kt:321-331`, `ReporteScreen.kt:76` |
| Cancelar (solicitante) | **Defectuosa:** ignora el resultado y navega | `PedidoFlowHost.kt:270-278, 340-347` |
| Cancelar (repartidor) | **Sin contrato:** UI visible que siempre termina en «no disponible» | `ApiPedidoSolicitanteRepository.kt:665-666` |
| Alta de repartidor | **Bloqueada** | §6 |
| Datos bancarios | Solo almacenamiento local cifrado; nunca se envían. El solicitante no ve CLABE real (`datosBancariosRepartidor` devuelve `null`) | `ApiPedidoSolicitanteRepository.kt:668`, `PedidoFlowHost.kt:300-310` |
| Eliminar cuenta | Implementada; **defecto de hilo probable** | `SRC/ui/screens/perfil/` |
| Editar perfil | No existe en UI | `UsersApi.actualizarPerfil` sin consumidor |
| «Olvidé mi contraseña» | Botón sin acción | `SRC/navigation/AppNavHost.kt:69-71` |
| «Pedir» en detalle de artículo | **Sin efecto:** escribe en `PedidosLocalState`, que ninguna pantalla lee | `ArticleDetailScreen.kt:250`; únicas otras referencias: `limpiar()` en `PerfilScreen.kt:252,1063` |
| Imágenes remotas de pedidos | No se muestran (marcador de posición) | `SRC/ui/components/media/EnverImage.kt:31` |
| Push real | Cliente preparado; sin `google-services.json`, sin registro de token ni emisor | `docs/CONTRATO_FCM.md`, contrato: NOT_IMPLEMENTED |
| Avisos locales de solicitudes | Implementados (sondeo y tras publicar) | `RescuerHomeScreen.kt:195-245`, `MainScaffold.kt:212-213` |
| Datos DEMO | `SampleArticles` y repos demo siguen en `main`; la vista real no los usa de relleno | `HomeScreen.kt:111-135`, `PedidoFlowHost.kt:43` |

### 2.3 Mapa de carpetas

```
C:\AndroidProject\Enver
├─ app/
│  ├─ build.gradle.kts
│  ├─ src/main/AndroidManifest.xml
│  ├─ src/main/res/xml/            network_security_config, backup_rules, data_extraction_rules, file_paths
│  ├─ src/main/java/com/uttt.enverdelivery/app/
│  │  ├─ MainActivity.kt, EnverApp
│  │  ├─ navigation/               AppNavHost, rutas, AvisoPedidoEvento (deep link de aviso)
│  │  ├─ data/
│  │  │  ├─ AuthGraph.kt           contenedor manual de dependencias (object)
│  │  │  ├─ AuthRepository.kt      AuthRepositoryApi
│  │  │  ├─ OrdersRepository.kt    publicación idempotente (media + POST /orders)
│  │  │  ├─ remote/                EnverHttp, AuthApi, UsersApi, OrdersApi, DeliveryApi, MediaApi, EnverApiV1, ProblemasHttp
│  │  │  ├─ session/               SessionManager, Session, KeystoreTokenStorage
│  │  │  ├─ pedido/                repositorios API y DEMO, estados, lógica de recepción/reporte/recompensa
│  │  │  ├─ rescuer/               AltaRescatista, estado local cifrado, validación bancaria
│  │  │  ├─ push/ notificaciones/  FCM, FcmTokenStore, PushNotifier, SolicitudNotifier
│  │  │  └─ json/                  JsonLite (JSON a mano)
│  │  └─ ui/
│  │     ├─ components/            MainScaffold, barras, media
│  │     ├─ screens/{welcome,auth,onboarding,home,detail,createorder,pedido,pedidos,rescuer,perfil,usuario}
│  │     └─ theme/
│  ├─ src/test/                    45 archivos .kt, 536 @Test (security/ = 10 archivos, 64 @Test)
│  └─ src/androidTest/             solo ExampleInstrumentedTest
├─ specs/            FT-01…FT-13, CI-CD, APIs, ENVER-SISTEMA
├─ docs/             auditorías, baseline UI, contratos propuestos
├─ DocumentacionActualizada/ (+2.0/)  contratos de backend (sin seguimiento en Git)
├─ GuiaEnver/        guía de integración anterior
├─ .opencode/        10 agentes, 2 skills
├─ .github/          workflows/ci.yml, dependabot.yml
└─ AGENTS.md, Memoria.md, CHECKLIST_PR.md, tabla_respuesta.md (+ logs y carpetas sueltas en la raíz)
```

### 2.4 Capas, acoplamiento y estado

- Dependencia efectiva: `ui → AuthGraph (service locator) → repos/APIs → EnverHttp`. No hay framework de DI, ViewModels ni Retrofit.
- **Lógica de negocio en pantallas:** `PedidoFlowHost` (sondeo con retroceso, transiciones, recompensa), `RescuerPedidoFlowHost` (accept, sondeo), `RescuerHomeScreen` (sondeo y avisos), `PerfilScreen` (red directa), `MainScaffold` (publicación y apertura de avisos).
- **`runBlocking` en el hilo de UI:** 9 usos en `PedidoFlowHost` (76, 106, 254, 272, 302, 323, 342, 374, 405) y varios en `RescuerPedidoFlowHost` (124, 134). Las llamadas internas van a `Dispatchers.IO`, pero la interfaz queda congelada hasta que responden (timeouts de 10 s) → riesgo de ANR.
- **Estado duplicado:** `PedidoSolicitanteStore`, `pedido` local en cada host, `pedidosCompartidos` en el feed, `FeedParaDetalle` (singleton), `PedidosLocalState` (huérfano), estado local de repartidor (`KeystoreRescuerStore`) frente a `rescuerEnabled` del servidor.
- **Parsers JSON duplicados:** `JsonLite` más parsers acotados propios (alta, accept, avisos, creación, problemas, media).
- **Manejo de 401 inconsistente:** accept, recompensa, publicación y alta validan la generación de sesión e invalidan por HTTP; `consultarEstado`, `listar*`, transiciones de entrega, calificar, reportar y cancelar usan `tokenProvider()` sin ese control.

---

## 3. Tecnologías, dependencias y configuración

| Elemento | Valor [COD] |
|---|---|
| Kotlin / AGP / Gradle wrapper | 2.2.10 / 9.2.1 / 9.4.1 |
| Compose BOM / navigation-compose / activity / lifecycle / core-ktx | 2026.02.01 / 2.10.2 / 1.13.0 / 2.11.0 / 1.10.1 |
| compileSdk / targetSdk / minSdk | 37.1 / 37 / 24 |
| Mapa | MapLibre `android-sdk-opengl` 13.7.1 + OpenFreeMap (sin clave). `AGENTS.md` aún cita `maps-compose 6.12.2`, ya retirado |
| Ubicación | `play-services-location` 21.3.0 |
| Push | Firebase BOM 33.12.0 `firebase-messaging`; plugin `google-services` 4.4.2 solo si existe `app/google-services.json` (ausente) |
| Pruebas | JUnit 4.13.2; Espresso 3.7.0 y `ui-test-junit4` declarados sin pruebas de UI |
| Backend | `https://d3htt8nzgp6ksn.cloudfront.net`; JWT `expiresIn` 900 s; sin refresh |
| Release | `optimization { enable = false }` → sin R8/ofuscación; sin firma configurada en Gradle. Existe `app/release/app-release.aab` local (19-nov, ignorado por Git) |
| Archivos sensibles | `gradle.properties` versionado solo con ajustes de build; `local.properties` ignorado (solo `sdk.dir`) |

**Configuración externa necesaria:** JDK 21 (CI), Android SDK, dispositivo con depuración USB, `google-services.json` (solo para push), y del backend: flag de enrollment/accept, `rulesVersion` y texto de reglas.

---

## 4. Inventario de APIs y contratos

**Contrato de referencia:** `DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md` (sin seguimiento en Git), commit backend `65301218e49b76eab19f81884705bb3029a296e9`: 33 operaciones (31 de negocio + 2 técnicas).

**Recuento en la app:** **25 de 31** operaciones de negocio codificadas; **22 alcanzables desde la UI**; 3 codificadas sin consumidor de producción; 6 sin codificar; `/health` y `/openapi` no se usan.

**Común a todas las llamadas** (`SRC/data/remote/EnverHttp.kt`): cabeceras `Content-Type`, `Accept: application/json`, `Authorization: Bearer` cuando aplica; no sigue redirecciones; timeouts 10 s; errores mapeados en `ProblemasHttp.kt` (400 validación, 401 sesión, 403 denegado, 404, 409 conflicto, 429 límite, 503 no disponible, otros 5xx servidor).

**Estados:** I = implementada · L = probada en JVM con doble o servidor loopback · D = observación DEV histórica · P = pendiente.

| # | Método y ruta (`/api/v1`…) | Archivo / función | Auth | Request → respuesta (contrato) | Errores de contrato (además de 400/401/503/500) | Pantalla / flujo | Pruebas | Estado |
|---|---|---|---|---|---|---|---|---|
| 1 | POST `/auth/register` | `AuthApi` ← `AuthRepositoryApi.registrarCuenta` | No | `fullName,email,password,phone?` → 201 | 409, 413, 415, 429 | Registro | `AuthApiIntegrationTest`, `AuthRegistroTelefonoTest` | I·L |
| 2 | POST `/auth/login` | `AuthApi` ← `iniciarSesion` | No | `email,password` → 200 token | 413, 415, 429 | Login | `AuthApiIntegrationTest` | I·L·D (propietario, 4-dic) |
| 3 | POST `/auth/logout` | `AuthApi` ← `cerrarSesion` | Bearer | sin body → 204 | 413, 429 | Perfil | `AuthApiIntegrationTest`, `SecurityRedTest` | I·L |
| 4 | GET `/users/me` | `UsersApi.me`, `leerPerfilAlta` | Bearer | → 200 Profile | 403 | Perfil, hidratación tras login, alta | `UsersApiContractTest` | I·L·D (200 en logs 4-dic). **En Perfil: hilo principal** |
| 5 | PATCH `/users/me` | `UsersApi.actualizarPerfil` | Bearer | `fullName?,phone?` → 200 | 403, 413, 415 | **ninguna** | `UsersApiContractTest`, `EnverHttpWireTest` | Codificada, **inalcanzable**; PATCH por reflexión sin probar en Android (`EnverHttp.kt:314-335`) |
| 6 | PUT `/users/me/active-role` | `UsersApi.activarRol` | Bearer | `ActiveRoleRequest` → 200 | 403, 413, 415 | **ninguna** | `UsersApiContractTest` | Codificada, inalcanzable |
| 7 | GET `/users/me/rescuer-status` | `UsersApi.leerElegibilidadAlta` (`rescuerStatus` sin consumidor) | Bearer | → 200 `rescuerEnabled,rescuerLevel` | 403 | Ser repartidor, accept | `AltaRescatistaTest`, `AcceptConSesionTest`, `UsersApiContractTest` | I·L·D (200 el 4-dic) |
| 8 | POST `/users/me/rescuer-enrollment` | `UsersApi.enviarAltaFixture` / `inscribirRescatista` | Bearer | `acceptedRules:true,rulesVersion` → 200 | 403, 409 `rescuer_phone_required`, 409 `rescuer_rules_version_conflict`, 413, 415, 429; **flag apagado → 503** | **ninguna en producción** | `AltaRescatistaTest` (fixture), `UsersApiContractTest` | **Bloqueada**; D: tres 503 con otro APK |
| 9 | GET `/orders` | `OrdersApi` ← `listarDisponibles` | Bearer | cursor → 200 | 403 | Inicio, feed repartidor | `OrdersApiContractTest`, `FlujoCompletoCicloTest` | I·L |
| 10 | GET `/orders/mine` | `OrdersApi` ← `listarMisPedidos` | Bearer | → 200 | 403 | Mis pedidos | `OrdersApiContractTest` (nivel API) | I·L |
| 11 | GET `/orders/{id}` | `OrdersApi` ← `consultarEstado`, `refrescarDetalleRepartidor`, `resolverAviso` | Bearer | → 200 OrderDetail | 403, 404 | Seguimiento, aviso | `OrdersApiContractTest` | I·L |
| 12 | POST `/orders/{id}/cancel` | `OrdersApi.cancelar` | Bearer | sin body → 200 | 403, 404, 409 | Cancelación | `OrdersApiContractTest` | I·L; UI ignora el error |
| 13 | POST `/orders` | `EnverApiV1.crearPedido` ← `OrdersRepository` | Bearer + `Idempotency-Key` | `OrderCreateRequest` → 201/200 + `Location` | 403, 404, 409 ×2, 413, 415 | Wizard paso 4 | `EnverApiV1IntegrationTest`, `IntencionPublicacionTest` | I·L·D (publicar OK, 4-dic) |
| 14 | GET `/orders/assigned-to-me` | `DeliveryApi` ← `listarAsignados` | Bearer | → 200 | 403 | Feed repartidor | `DeliveryApiContractTest`, `FlujoCompletoCicloTest` | I·L |
| 15 | POST `/orders/{id}/accept` | `DeliveryApi.accept` ← `verificarParaAccept` | Bearer | sin body → 200 | 403, 404, 409 | Detalle repartidor | `AcceptConSesionTest`, `DeliveryApiContractTest` | I·L·D (403 el 4-dic) |
| 16 | POST `…/start-delivery` | `DeliveryApi` ← `marcarEnCamino` | Bearer | → 200 | 403, 404, 409 | Seguimiento repartidor | `DeliveryApiContractTest` | I·L |
| 17 | POST `…/arrive` | `marcarLlegada` | Bearer | → 200 | 403, 404, 409 | ídem | ídem | I·L |
| 18 | POST `…/request-completion` | `marcarEntregado` | Bearer | → 200 | 403, 404, 409 | ídem | ídem | I·L |
| 19 | POST `…/confirm-completion` | `confirmarRecepcion` | Bearer | → 200 | 403, 404, 409 | Recepción | ídem | I·L |
| 20 | POST `…/rating` | `calificar` | Bearer | `score,comment?` → 201/200 | 403, 404, 409 ×2, 413, 415 | Calificación | `DeliveryApiContractTest` | I·L |
| 21 | POST `…/reports` | `reportar` | Bearer | `category,description` → 201/200 | 403, 404, 409 ×3, 413, 415 | Reporte | `Aceptar403YRecompensaTest`, lógica | I·L; UI finge éxito |
| 22 | POST `…/increase-reward` | `aumentarRecompensa` | Bearer + `Idempotency-Key` | → 200 | 403, 404, 409 ×3, 413, 415 | Espera | `DeliveryApiContractTest`, `Aceptar403YRecompensaTest` | I·L; D: error el 4-dic, antes de correcciones |
| 23 | POST `/media/presign` | `MediaApi` ← publicación | Bearer | MIME/longitud → 201 | 403, 413, 415, 429 | Wizard (foto) | `MediaApiContractTest` | I·L |
| 24 | PUT `/media/{id}/upload` | `MediaApi` | Bearer | binario → 200 | 403, 404, 409, 413, 415 | ídem | `MediaApiContractTest`, `EnverHttpWireTest` | I·L |
| 25 | DELETE `/users/me` | `UsersApi.eliminarCuenta` ← `CuentaEliminacionApi` | Bearer | → 204 | 403 `reauthentication_required`, 409 `active_delivery_conflict` | Perfil | `UsersApiContractTest`, `SecurityEliminarCuentaTest` (máquina de estados; `CuentaEliminacionApi` sin prueba) | I·L; **hilo principal** |
| 26 | GET `/users/me/reports` | — | Bearer | → 200 | 403 | — | — | P |
| 27 | GET `/reports/{id}` | — | Bearer | → 200 | 403, 404 | — | — | P |
| 28 | GET `/users/me/rescuer-payment-details` | — | Bearer | → 200 enmascarado | 403, 404 | — | — | P |
| 29 | PUT `/users/me/rescuer-payment-details` | — | Bearer | par → 200 | 403, 413, 415 | — | — | P |
| 30 | DELETE `/users/me/rescuer-payment-details` | — | Bearer | → 204 | 403 | — | — | P |
| 31 | GET `/orders/{id}/rescuer-payment-details` | — | Bearer | → 200 | 403, 404 | — (Pago) | — | P (contrato: E2E_PENDING) |

El propio contrato marca la mayoría como `NO_E2E_DEV_VERIFICADO`: «READY» no implica probado en DEV.

**No existen en el contrato (no implementar sin confirmación):** registro de token push, historial de notificaciones, catálogo de reglas, evidencia adjunta en reportes, mediación, transferencias, refresh/recuperación de acceso. `docs/CONTRATO_FCM.md` propone `POST /api/v1/devices/fcm`: es una **propuesta**, no un endpoint.

---

## 5. Flujos y ciclo de vida de pedidos

### 5.1 Flujos principales

- **Acceso:** Welcome → Registro (checkbox de términos, enlace al aviso de privacidad) → éxito → Login → Home. Con sesión vigente la app abre en Home.
- **Solicitante:** Home / «+» → wizard 4 pasos (artículo y foto, ubicación, detalles y tarifa, resumen) → publicación idempotente (con reserva y subida de foto) → Espera (sondeo 3 s con retroceso hasta 60 s; aumento de recompensa) → Seguimiento → Llegada → Recepción → Calificación; ramas Pago, Reporte y Cancelación.
- **Repartidor:** modo Repartidor → verificación de elegibilidad → (alta, bloqueada) → feed (sondeo 5 s) → detalle → accept (GET perfil/elegibilidad → POST → reconciliación) → seguimiento (sondeo 4 s) → cierre.

### 5.2 Ciclo de vida

```
Publicado ──accept──► Aceptado ──start-delivery──► En camino ──arrive──► Llegué
    │                                                                      │
    └─cancel (solicitante)──► Cancelado          request-completion ◄──────┘
                                                       │
                                          Esperando confirmación ──confirm-completion──► Completado ──► rating
```

Fuente: `SRC/data/pedido/EstadosBackend.kt` y el contrato.

- **Aceptar:** solo desde Publicado, por un rescatista elegible distinto del solicitante; asignación atómica en el servidor. El cliente bloquea la auto-aceptación y no avanza sin 2xx.
- **Cancelar:** solo el solicitante y solo en Publicado (409 en otro estado). El motivo que pide la UI **no se envía**. El repartidor no tiene operación de cancelación.
- **Estados internos sin equivalente backend:** CONSIGUIENDO, PRODUCTO_CONSEGUIDO, ENTREGA_PENDIENTE. En modo real `marcarConsiguiendo`/`marcarProductoConseguido` devuelven `SinContrato` y la UI real salta de Aceptado a En camino; las llamadas restantes (`PedidoFlowHost.kt:104-111`) solo corren en modo DEMO (`esDemo = !tieneSesion && …`).
- **Idempotencia:** publicación con intención congelada, un reenvío explícito y reconciliación; aumento de recompensa conserva la misma clave.

---

## 6. Diagnóstico del bloqueo de inscripción («Ser repartidor»)

### 6.1 Recorrido real en el código

| Paso | Qué ocurre | Evidencia |
|---|---|---|
| Entrada | `LaunchedEffect` → `ejecutar()` → `GET rescuer-status` | `RescuerFlowHost.kt` (≈255-258); `AltaRescatista.kt:81,147` |
| Primera visita | Solo si el GET devuelve `false`; `abrirReglas()` exige `elegibilidad == false` | `RescuerFlowHost.kt` (≈228-236) |
| Reglas (paso 1) | Tres tarjetas fijas en la app; «Comenzar» habilitado solo con el checkbox | `RescuerRulesScreen.kt:175-250` |
| Checkbox | `reglasMarcadas` vive en memoria en el host; no se persiste | `RescuerFlowHost.kt` (≈126, 265-280) |
| «Comenzar» | `pasoTrasAceptarReglas(marcado)` → paso 2. **No llama a la red** | `RescuerFlowHost.kt:52-53` |
| Paso 2 | «Omitir por ahora» → `completar(null)`; «Completar tu perfil» → `completar(bancos)`. **Misma función** | `RescuerFlowHost.kt` (≈287-301); `RescuerBankScreen.kt` (≈276, 295) |
| Decisión | `autorizar = fixture?.let { … }` → `fixture == null` → `autorizar == null` → `InscripcionNoDisponible` | `RescuerFlowHost.kt:55-60` |
| Mensaje | «La inscripción aún no está disponible. Tu perfil no se activó.» | `RescuerFlowHost.kt:80` |
| Red | **Ningún POST.** `ejecutar(true, …)` no se alcanza | — |

### 6.2 Por qué `fixture` es siempre nulo en producción

1. `MainScaffold.kt:286-297` invoca `RescuerFlowHost(...)` **sin** el argumento `fixture`.
2. `AuthGraph.kt:143-147` construye `AltaRescatista` con el `UsersApi` normal, con el comentario «D2 pendiente: deliberadamente usa el cliente normal, sin par de reglas ni POST de alta».
3. `AltaRescatista.mostrarReglas` (`:61-68`) solo acepta texto y versión si `usuarios.admiteAltaFixture`.
4. `UsersApi.enviarAltaFixture` (≈114-118) hace `require(admiteAltaFixture && versionAltaValida(version))`.
5. La única fábrica que activa esa bandera, `paraAltaFixture` (≈253-258), solo admite `http://127.0.0.1`.
6. `UsersApi.inscribirRescatista` (≈166-184) **no tiene consumidores de producción**.

**Conclusión (demostrada estáticamente):** el bloqueo es **local, previo a la red e independiente** del backend, del checkbox, de los datos bancarios, del teléfono y de la sesión. Es consecuencia deliberada de la decisión pendiente D2 de FT-13. Aunque Backend/Producto entregaran hoy texto y versión, **haría falta cambiar código**: proveedor de reglas en runtime, método POST de producción, la compuerta de `AltaRescatista` y el cableado del host.

### 6.3 Puntos solicitados

| Punto | Hallazgo |
|---|---|
| Origen de `rulesVersion` | No hay origen en producción. `RescuerReglas.VERSION = 1` (`SRC/data/rescuer/RescuerModels.kt:17-21`) es una constante local mostrada en solo lectura; **no** es la versión del backend |
| Validación de versión | Regex `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`; versiones rechazadas con 409 se bloquean y exigen nuevo consentimiento (`AltaRescatista.kt:97,128`) |
| `academic-v1` | El contrato dice que es **ejemplo del checkout, no un valor DEV garantizado** (línea ≈1212). Aparece en pruebas |
| Cuerpo del POST (si se enviara) | `{"acceptedRules":true,"rulesVersion":"<versión>"}` |
| Cabeceras | `Content-Type`, `Accept: application/json`, `Authorization: Bearer <jwt>` (valores no inspeccionados) |
| Base URL | `https://d3htt8nzgp6ksn.cloudfront.net`; no hay configuración separada para DEV |
| Precondiciones tras desbloquear | GET previo `false` + consentimiento → GET perfil → vínculo de identidad → teléfono E.164 → POST (`AltaRescatista.kt:92-134`) |
| Errores 400/401/403/409/429/503 | 401 cierra sesión vigente; 403 «Tu cuenta no está habilitada…»; 409 distingue teléfono y versión; 429/503 imponen espera (5 s por defecto); 503 «El servicio no está disponible en este momento.»; 400 validación |
| Reconciliación | Si el estado es nulo, 2xx, 5xx o la lectura falla → GET `rescuer-status`; solo `rescuerEnabled:true` habilita (`AltaRescatista.kt:124-160`) |
| Persistencia local | Ni consentimiento ni elegibilidad se persisten en el alta. `KeystoreRescuerStore` guarda estado por cuenta (incluida cuenta bancaria) |
| Error local vs backend | «Aún no está disponible» = local. Los mensajes de `ProblemasHttp` = respuesta o fallo de red |
| Pruebas | `AltaRescatistaTest` (19, [LOCAL]) cubre el flujo **con fixture** y confirma que sin autorización el resultado es `InscripcionNoDisponible` (`:34`) |

### 6.4 Historia de los 503 (hechos separados de hipótesis)

**Hechos [DEV-H]** (`docs/INTEGRACION_BACKEND_AUDIT.md:489`): Oppo CPH2205, app 1.0/1, APK instalado `351ce365` (no corresponde al build local de entonces), tag `EnverUsers`; GET status 200 a las 14:34:25.611; tres pares GET perfil 200 → POST enrollment **503** a las 14:34:29.692, 14:34:33.021 y 14:36:09.845 del 4-dic (hora del dispositivo, zona sin confirmar). `/health` 200 solo acredita liveness. Sin cuerpo, cabeceras ni logs del servidor. **Causa no determinada.**

**Hipótesis (ninguna demostrada):** (a) flag de enrollment apagado — el contrato lo documenta como causa posible de 503; (b) fallo de una dependencia o instancia; (c) error en el edge/gateway. No hay base para atribuirlo a la versión de reglas (el contrato prevé 409) ni al frontend.

**Observación sobre diagnósticos:** el código actual registra `op=$metodo` (el verbo HTTP) e ignora el nombre de operación (`EnverHttp.kt:196,277`). Con este código un log no permite saber qué endpoint falló; conviene corregirlo **antes** de la próxima ronda física.

### 6.5 Qué debería ocurrir antes y después

Antes del POST: `GET rescuer-status` = `false`. Después: `GET rescuer-status`; el perfil se muestra activo **solo** si responde `rescuerEnabled:true`. El código ya respeta esta regla.

---

## 7. Matriz de las 26 preguntas

**Fuente:** texto pegado por el propietario en la conversación (no está en el repositorio). 25 viñetas bajo «Analiza a detalle el proyecto y responde a las siguientes preguntas en formato de tabla» más el punto 3 de automatización (control 26). Se transcriben literalmente; el «2» suelto tras la pregunta 5 parece un número de página. No se recibieron criterios de puntuación ni la sección anterior al punto 3: **los criterios de aprobación de cada fila son propuestos por este informe**.

### 7.1 Tabla resumen

| # | Pregunta (literal) | Respuesta corta | Resultado |
|---|---|---|---|
| 1 | ¿Qué porcentaje de seguridad tiene el proyecto de acuerdo con las mejores prácticas de DevSecOps? | Sin cifra vigente; histórico interno 69,4 % (29-nov) | No verificable |
| 2 | ¿Cumple el proyecto con el estándar OWASP Top 10 / OWASP Mobile Top 10? | Parcialmente | Parcial |
| 3 | ¿Existen vulnerabilidades críticas en la aplicación según las mejores prácticas de DevSecOps? ¿Cuáles son? | Ninguna hallada por inspección; sin pentest ni SCA | Parcial |
| 4 | ¿La seguridad del proyecto está al nivel de aplicaciones bancarias o fintech? | No | No cumple |
| 5 | ¿Qué herramientas de mejores prácticas de DevSecOps se usan en CI? | Grep de secretos, build, tests, suite seguridad, lint; SCA ficticio | Parcial |
| 6 | ¿Qué herramientas de mejores prácticas de DevSecOps se usan en CD? | Ninguna; no hay CD | No cumple |
| 7 | ¿Cuántos endpoints se consumen en la app? | 25 codificados, 22 alcanzables, de 31 | Cumple (inventario) |
| 8 | ¿Cuál es el número de agentes de IA usados en el proyecto? | 10 definidos en `.opencode/agents` | Parcial |
| 9 | ¿Cuál es el número de Skills usados en el proyecto? | 2 definidas | Parcial |
| 10 | ¿Se utilizó un archivo Memoria.md o similar para almacenar el aprendizaje durante el desarrollo? | Sí (605 líneas) | Cumple |
| 11 | ¿Se implementaron pruebas unitarias? ¿Cuántas resultaron? | Sí: 536, 0 fallos | Cumple |
| 12 | ¿Se implementaron pruebas de seguridad? ¿Cuántas resultaron? | Sí: 64, 0 fallos | Parcial |
| 13 | ¿Se implementaron pruebas de integración? ¿Cuántas resultaron? | Solo loopback local; 164 `@Test` en archivos con servidor local | Parcial |
| 14 | ¿En qué pantallas con consumo de endpoints no se implementaron pruebas unitarias, de seguridad o de integración? Enlista los flujos de pantallas y especifica qué prueba faltó. | Ninguna pantalla tiene prueba de UI | No cumple |
| 15 | ¿Qué otras pruebas, además de las unitarias, de seguridad e integración, se realizaron? | Lint, rondas manuales del propietario, 1 instrumentada de plantilla | Parcial |
| 16 | ¿Qué MCP se ocupan en el proyecto? | Ninguno configurado en el repo | No cumple |
| 17 | ¿Se valida la carga de imágenes para evitar subir contenido inapropiado? | Solo formato y tamaño | No cumple |
| 18 | ¿Se valida que no se suba texto inapropiado a la app? | No | No cumple |
| 19 | ¿Se cuenta con un módulo para eliminar la cuenta del usuario? | Sí, con defecto probable | Parcial |
| 20 | ¿Cuáles son los permisos solicitados para el uso de la app? | INTERNET, CAMERA, ubicación gruesa y fina, notificaciones | Cumple |
| 21 | ¿Persiste la sesión del usuario al cerrar y volver a abrir la app sin hacer logout? | Sí, mientras no venza (≤ 15 min) | Parcial |
| 22 | ¿Qué funciones de Machine Learning se ocupan en la app? | Ninguna | No cumple |
| 23 | ¿Qué funciones de IA Generativa se ocupan en la app? | Ninguna | No cumple |
| 24 | ¿Se implementa el logout consumiendo un endpoint? | Sí | Cumple |
| 25 | ¿Se implementan notificaciones Push en la app? ¿En qué flujo se utilizan? | Push real no; avisos locales sí | No cumple |
| 26 | Pruebas de automatización para apps Móviles — «Con un dispositivo físico conectado a la computadora, se ejecutará la suite de pruebas automatizadas mediante comandos en PowerShell o en la terminal del IDE.» | No ejecutada; no existe suite de UI | No cumple |

**Distribución:** 5 cumple · 10 parcial · 10 no cumple · 1 no verificable. **No es una calificación**: no hay rúbrica y varias preguntas son descriptivas (en 16, 22 y 23, «No cumple» significa que la capacidad no existe; si la rúbrica solo pide declararlo, la respuesta «ninguno» ya es verificable).

### 7.2 Detalle por control

Capas: **Pol** política documentada · **Imp** implementación · **Aut** comprobación automática · **Ej** prueba ejecutada y aprobada · **Rem** requiere dispositivo o validación remota.

#### 1 · Porcentaje de seguridad
- **Requisito:** cifra calculada con método declarado. **Archivo:** `docs/DEVSECOPS_AUDIT.md` §0.1 y §9.
- **Evidencia:** 25/36 = 69,4 % al 29-nov. El §0 punto 2 del mismo documento dice que no se calcula un % global: contradicción interna.
- **Control:** fórmula interna. **Prueba:** ninguna automática. **Capas:** Pol sí · Aut no.
- **Riesgo:** presentar una cifra obsoleta. **Corrección:** acordar rúbrica con el profesor y re-evaluar fila por fila. **Para aprobar:** rúbrica + matriz re-evaluada con evidencia fechada y firmada.

#### 2 · OWASP Top 10 / Mobile Top 10
- **Requisito:** cobertura por categoría. **Archivos:** manifest, `network_security_config.xml`, `session/`, `app/build.gradle.kts`.
- **Evidencia:** a favor: HTTPS obligatorio, cleartext denegado, token AES-256/GCM en Keystore, sin WebView ni TrustManager propio, FileProvider no exportado. En contra: sin R8, sin pinning, sin SCA, `allowBackup=true`, sin detección de manipulación.
- **Control:** parcial. **Prueba:** suite `security/` [LOCAL]. **Capas:** Pol · Imp parcial · Ej parcial · Rem pendiente.
- **Riesgo:** incumplimiento en M7/M8/M2. **Corrección:** tabla M1–M10 actualizada + R8 + SCA. **Para aprobar:** tabla por categoría con prueba y revisión humana.

#### 3 · Vulnerabilidades críticas
- **Requisito:** identificar críticas. **Evidencia:** búsqueda por patrones (claves Google/AWS/GitHub, claves privadas, JWT) sin coincidencias; sin críticas en la inspección.
- **Control:** revisión estática. **Prueba:** grep de CI (no verificado en GitHub). **Capas:** Imp · Aut parcial · Rem pendiente (backend, SCA, dinámico).
- **Riesgo:** «cero críticas» no está demostrado. **Corrección:** SCA real, SAST, revisión dinámica en dispositivo. **Para aprobar:** reportes sin hallazgos críticos abiertos.

#### 4 · Nivel bancario/fintech
- **Requisito:** controles reforzados. **Evidencia:** no hay MFA/biometría, pinning, root/tamper, R8, `FLAG_SECURE` (grep sin resultados), refresh token ni pentest. El contrato advierte no usar datos bancarios reales sin confirmar TLS interno.
- **Control:** ninguno específico. **Capas:** no implementado. **Riesgo:** exposición de datos bancarios. **Corrección:** declarar que no aplica a este nivel o planificar controles. **Para aprobar:** estándar objetivo acordado y evidencia por control.

#### 5 · Herramientas DevSecOps en CI
- **Archivos:** `.github/workflows/ci.yml` (modificado sin commit), `.github/dependabot.yml` (sin seguimiento).
- **Evidencia:** secret scan por `grep`, `assembleDebug`, `testDebugUnitTest`, paso de suite de seguridad, `lintDebug`, subida de reportes. Problemas: **`permissions:` repite `contents: read`** (YAML con clave duplicada; GitHub normalmente lo rechaza); paso **SCA** que invoca `dependencyCheckGenerateReports` **sin plugin configurado** y termina en `|| true` (gate falso, prohibido por `AGENTS.md` §2); acciones fijadas por tag, no por SHA; comentarios con codificación rota. Dependabot inactivo hasta subirse.
- **Capas:** Pol · Imp parcial · Ej no (nunca verificado en GitHub). **Riesgo:** pipeline que no corre o aparenta SCA. **Corrección:** arreglar YAML, SCA real o retirar el paso, fijar SHA. **Para aprobar:** enlace a una ejecución verde con SCA que falle ante un hallazgo.

#### 6 · Herramientas DevSecOps en CD
- **Evidencia:** solo existe `ci.yml`; sin firma, publicación ni entornos. **Capas:** no implementado. **Riesgo:** releases manuales sin controles. **Corrección:** workflow de release con firma desde secretos y artefacto con hash. **Para aprobar:** ejecución con artefacto firmado.

#### 7 · Endpoints consumidos
- **Evidencia:** §4. **Prueba:** contratos [LOCAL]. **Capas:** Imp · Ej local · Rem DEV pendiente. **Riesgo:** confundir codificado con operativo. **Corrección:** mantener la tabla. **Para aprobar:** tabla §4 contrastada con trazas DEV.

#### 8 · Agentes de IA
- **Evidencia:** `.opencode/agents/`: docs-keeper, layer-guardian, plan-architect, security-reviewer, slice-scaffolder, spec-drafter, task-decomposer, test-writer, traceability, visual-preservation. Su ejecución efectiva solo consta por declaración; no hay `opencode.json`. Otros asistentes usados fuera de esas definiciones no se cuentan.
- **Capas:** Pol · Imp (definiciones) · Ej no verificable. **Riesgo:** sobredeclarar. **Corrección:** registro de uso por tarea. **Para aprobar:** lista + evidencia de invocación.

#### 9 · Skills
- **Evidencia:** `.opencode/skills/enver-maps-camera-permissions/SKILL.md`, `enver-ui-preservation/SKILL.md`. **Capas/riesgo/corrección/aprobación:** igual que la 8. La primera es anterior al cambio a MapLibre y conviene revisarla.

#### 10 · Memoria.md
- **Evidencia:** `Memoria.md`, 605 líneas (~145 KB), entradas hasta el 5-dic. **Capas:** Pol (`AGENTS.md` §6) · Imp. **Riesgo:** cambios sin commit. **Corrección:** consolidar y versionar. **Para aprobar:** archivo en el repo remoto.

#### 11 · Pruebas unitarias
- **Evidencia:** 59 XML en `app/build/test-results/testDebugUnitTest`: **536 pruebas, 0 fallos, 0 errores, 0 omitidas**, 2026-12-05T18:37:40Z–18:38:03Z. [LOCAL, no re-ejecutadas aquí]
- **Control:** JUnit; CI lo declara. **Riesgo:** sin cobertura medida; UI sin cubrir. **Corrección:** medir cobertura. **Para aprobar:** `.\gradlew.bat :app:testDebugUnitTest` ejecutado ante el evaluador.

#### 12 · Pruebas de seguridad
- **Evidencia:** `TEST/security/`: Aislamiento 6, Almacenamiento 5, Backup 4, Capend 2, DemoReal 5, EliminarCuenta 12, Entradas 8, Logs 6, Red 8, Sesion 8 = **64**, 0 fallos. Varias inspeccionan texto fuente o XML; no prueban el comportamiento en dispositivo. No hay SAST/DAST.
- **Capas:** Imp · Aut · Ej local · Rem pendiente. **Riesgo:** falsa confianza (p. ej., no detectan el defecto de hilo ni la falta de exclusión del token FCM). **Corrección:** pruebas de comportamiento e instrumentadas. **Para aprobar:** suite verde + casos en dispositivo.

#### 13 · Pruebas de integración
- **Evidencia:** archivos con `HttpServer` loopback: AuthApiIntegrationTest 28, AuthRegistroTelefonoTest 5, AltaRescatistaTest 19, DeliveryApiContractTest 16, EnverApiV1IntegrationTest 16, EnverHttpWireTest 28, MediaApiContractTest 10, OrdersApiContractTest 28, AcceptConSesionTest 14 = **164 `@Test`**, 0 fallos (no todos los casos de esos archivos usan necesariamente el servidor; ya están incluidos en las 536). **Ninguna contra DEV.**
- **Capas:** Imp · Ej local · Rem pendiente. **Riesgo:** divergencia con el backend real. **Corrección:** suite E2E en DEV con cuentas de prueba autorizadas. **Para aprobar:** reporte E2E fechado.

#### 14 · Pantallas con endpoints sin pruebas

| Flujo / pantalla | Unitaria de lógica/API | Seguridad | Integración loopback | Falta |
|---|---|---|---|---|
| Registro | Sí | Validación, logs | Sí | UI; E2E DEV |
| Login | Sí | Sesión, red | Sí | UI; E2E DEV |
| Home (feed) | API | — | Sí (API) | UI; prueba de pantalla y seguridad específica |
| Detalle de artículo | No (no llama red; usa caché del feed) | — | — | UI; el botón «Pedir» sin prueba |
| Wizard / publicar | Sí | Parcial | Sí | UI; prueba del cableado en `MainScaffold`; permisos |
| Mis pedidos | API (`listarMisPedidos` del repositorio sin prueba) | — | Parcial | UI; repositorio |
| Espera / recompensa | Sí | — | Sí | UI, sondeo |
| Seguimiento / llegada / recepción | Lógica | — | API | UI; manejo de error en pantalla |
| Pago | Lógica | — | No hay endpoint | UI |
| Reporte | Lógica + repositorio | — | API | UI; **no se prueba que un fallo no marque «enviado»** |
| Cancelación | API + lógica | — | Sí | UI; error visible |
| Calificación | Sí | — | Sí | UI |
| Ser repartidor | Sí (con fixture) | Sesión | Sí | UI; camino de producción (no existe) |
| Feed y detalle repartidor / accept | Sí | Parcial | Sí | UI, avisos |
| Seguimiento repartidor | Lógica + API | — | API | UI |
| Perfil (leer, logout, eliminar) | API y máquina de estados | Sí | API | UI; `CuentaEliminacionApi` y hilo de ejecución |
| Apertura desde aviso | Sí (`AvisoPedidoEventoTest`, `resolverAviso`) | — | Sí | Instrumentada con Intent real |

- **Resultado:** no cumple. **Riesgo:** defectos de UI como los de §10 pasan con 536 verdes. **Corrección:** Compose UI tests por flujo. **Para aprobar:** al menos un caso de éxito y uno de error por pantalla, ejecutados en dispositivo.

#### 15 · Otras pruebas
- **Evidencia:** lint `app/build/reports/lint-results-debug.txt` (5-dic 12:40): 0 errores, 52 avisos, 2 sugerencias. Rondas manuales del propietario en Oppo/Samsung (`Memoria.md:218-220`) [DEV-H]. `docs/PRUEBA_PILOTO_UI.md` (solo plantilla). No hay rendimiento, accesibilidad ni usabilidad documentadas con resultados.
- **Riesgo:** evidencia manual sin APK identificado. **Corrección:** guion de pruebas con hash del APK. **Para aprobar:** actas fechadas.

#### 16 · MCP
- **Evidencia:** no hay `.mcp.json`, `opencode.json` ni `.claude/` en el repositorio. Los conectores disponibles en la sesión del asistente no son parte del proyecto. **Corrección:** declarar «ninguno» o configurar uno con justificación. **Para aprobar:** archivo de configuración o declaración.

#### 17 · Imágenes inapropiadas
- **Archivos:** `SRC/data/pedido/IntencionPublicacion.kt` (`FotoPublicacion`), `MediaApi.kt`.
- **Evidencia:** firma JPEG/PNG y ≤ 5 MiB; sin moderación de contenido en cliente; en backend [DESC].
- **Prueba:** `IntencionPublicacionTest`, `MediaApiContractTest` (formato). **Riesgo:** contenido ofensivo o ilegal publicado. **Corrección:** moderación en servidor (decisión de producto/backend). **Para aprobar:** imagen de prueba rechazada en DEV con código documentado.

#### 18 · Texto inapropiado
- **Archivos:** `SRC/ui/screens/auth/ValidacionEntrada.kt:43-61`.
- **Evidencia:** `esTituloPedidoValido` y `esInstruccionesPedidoValidas` **no tienen ningún llamador** (ni producción ni pruebas); además son validación de formato, no moderación.
- **Riesgo:** texto ofensivo publicado; control que aparenta existir. **Corrección:** cablear validación y moderación autoritativa en backend. **Para aprobar:** pruebas de rechazo en UI y DEV.

#### 19 · Eliminar cuenta
- **Archivos:** `PerfilScreen.kt` (≈235-250, 854-880, 1008-1070), `CuentaEliminacionApi.kt`, `EliminarCuentaLogic.kt`.
- **Evidencia:** confirma solo con 204; distingue reautenticación, entrega activa y 401. **Defecto:** `LaunchedEffect` (hilo principal) llama a `repositorio.eliminar()`, que no cambia de dispatcher, y `UsersApi`/`EnverHttp` son bloqueantes → `NetworkOnMainThreadException` capturada por `catch (e: Exception)` (`EnverHttp.kt:281`). No se borran el estado bancario local ni el almacén de repartidor.
- **Prueba:** `SecurityEliminarCuentaTest` (máquina de estados, no el hilo). **Capas:** Imp · Ej parcial · Rem pendiente. **Riesgo:** el usuario no puede borrar su cuenta. **Corrección:** `withContext(Dispatchers.IO)` + limpieza de datos locales tras 204. **Para aprobar:** en dispositivo, con cuenta desechable autorizada, 204 y datos locales eliminados.

#### 20 · Permisos
- **Evidencia:** `AndroidManifest.xml`: `INTERNET`, `CAMERA` (hardware opcional), `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`. Se piden en contexto: cámara (`CreateOrderFlowScreen.kt` ≈465-515), ubicación (`CreateOrderStep2Screen.kt` ≈110-195), notificaciones (`RescuerHomeScreen.kt` ≈145-386). Las dependencias pueden añadir permisos en el manifest fusionado, **no inspeccionado aquí**.
- **Corrección:** listar el manifest fusionado. **Para aprobar:** `aapt dump permissions` y prueba de denegación en dispositivo.

#### 21 · Persistencia de sesión
- **Evidencia:** `KeystoreTokenStorage` cifra token e identidad; `MainActivity` pasa `haySesionInicial` y `AppNavHost` arranca en Home. El token dura 900 s y no hay refresh: pasado ese tiempo hay que volver a entrar.
- **Prueba:** `SessionManagerTest` (23), `SecuritySesionTest` (8). **Rem:** cerrar y reabrir en dispositivo [DESC]. **Riesgo:** expectativa de sesión larga. **Corrección:** decisión de producto/refresh en backend. **Para aprobar:** demostración antes y después de 15 min.

#### 22 · Machine Learning
- **Evidencia:** ninguna dependencia ni referencia (ML Kit, TensorFlow). El mapa y el geocodificador del sistema no se cuentan como ML propio. **Riesgo:** ninguno técnico. **Corrección:** solo si la rúbrica lo exige. **Para aprobar:** función demostrable con pruebas.

#### 23 · IA Generativa
- **Evidencia:** ningún SDK ni llamada a modelos. Los agentes de las preguntas 8–9 son herramientas de desarrollo, no funciones de la app. Igual criterio que la 22.

#### 24 · Logout por endpoint
- **Evidencia:** `POST /api/v1/auth/logout` con Bearer y sin cuerpo (`AuthRepository.kt:203-215`); limpia lo local aunque falle la red. `AuthApiIntegrationTest`, `SecurityRedTest.logout_envia_bearer_y_no_cuerpo`. **Capas:** Imp · Ej local · Rem DEV [DESC]. **Riesgo:** si falla la red, el token puede seguir válido en servidor hasta caducar. **Para aprobar:** 204 en DEV y reutilización del token rechazada.

#### 25 · Notificaciones push
- **Evidencia:** `data/push/` (servicio FCM, almacén de token, `PushNotifier`) sin `google-services.json`, sin endpoint de registro (contrato: NOT_IMPLEMENTED) ni emisor. **Avisos locales** (`SolicitudNotifier`): repartidor en guardia al detectar pedidos nuevos en el feed abierto y tras publicar en el mismo dispositivo. `Memoria.md:220` registra «notificación push observada 1×» en una ronda física: con la configuración actual no puede acreditarse que fuera push remoto.
- **Prueba:** `PushPedidoTest` (7), `NotificacionFeedDedupTest` (2). **Riesgo:** sin aviso con la app cerrada. **Corrección:** proyecto Firebase + endpoints backend + emisor. **Para aprobar:** push recibido con la app cerrada, con traza del emisor.

#### 26 · Automatización en dispositivo físico
- **Evidencia:** no se ejecutó en esta fase (instala APK). Reporte existente: 1 prueba, 0 fallos, SM-S926B, 2026-12-03T03:04:32 (`ExampleInstrumentedTest`, plantilla). Hoy `adb devices` muestra un SM-A576B; no hay Oppo conectado.
- **Comandos (pendientes):**
  ```powershell
  adb devices -l
  .\gradlew.bat :app:assembleDebug
  .\gradlew.bat :app:connectedDebugAndroidTest
  # reporte: app\build\reports\androidTests\connected\
  ```
- **Prerrequisitos:** dispositivo autorizado, aceptar la instalación (puede requerir desinstalar una app con otra firma, perdiendo datos) y, sobre todo, **escribir la suite**. **Para aprobar:** ejecución ante el evaluador con casos reales de flujos y reporte HTML.

---

## 8. Estado de seguridad y distancia al 95 %

### 8.1 Qué se puede afirmar

- **No se calcula un porcentaje nuevo.** La única metodología es la interna (`docs/DEVSECOPS_AUDIT.md` §0.1), y su tabla de 38 filas es del 29-nov. Desde entonces cambiaron subida de imágenes, borrado de cuenta, push, mapa, permisos y arranque con sesión; re-evaluarla requiere revisar las 38 filas con evidencia ejecutada.
- **Aritmética sobre la tabla histórica (referencia):** con 36 aplicables, ≥ 95 % exige **≥ 35** verificados; había 25. Faltarían al menos 10 filas y solo se admitiría 1 incumplida.
- **Críticas:** ninguna hallada por inspección estática. La meta «cero críticas» **no está demostrada** sin SCA, análisis dinámico y revisión del backend.

### 8.2 Hallazgos por superficie

| Superficie | Estado | Riesgo / acción | Severidad estimada |
|---|---|---|---|
| Secretos y claves | Sin coincidencias de claves/JWT. Hay coincidencias del patrón «password literal» en 2 pruebas y 9 documentos (presumibles ejemplos; **revisar a mano**, valores no impresos) | Revisión humana | Info |
| JWT / sesión | Cifrado Keystore; validación por generación en parte de las operaciones | Unificar manejo de 401 | Media |
| Claves de cuenta | `RescuerAccountKey` usa `sub` del JWT sin verificar o el correo; solo para aislar almacenamiento local | No usar como autorización | Info |
| Datos bancarios | Cifrados en local; **no se borran** al cerrar sesión (decisión) **ni tras eliminar la cuenta** | Borrar al eliminar cuenta; `FLAG_SECURE` | Media-alta |
| Backup / exportación | `allowBackup=true`; se excluyen sesión y repartidor, **no** `enver_fcm_token` (texto plano) | Excluirlo o `allowBackup=false` | Media |
| Componentes exportados | Solo `MainActivity` (launcher); acepta extras de pedido, revalidados contra servidor | Mantener validación | Baja |
| Permisos | Mínimos declarados | Verificar fusionado y denegaciones | Baja |
| Validación de entrada | Auth y bancos sí; texto de pedido sin cablear | P2 de preguntas 17–18 | Media |
| Logs / errores | Un solo `Log.d` redactado (`AuthGraph.kt:177-180`); sin `println`/`printStackTrace` | Registrar nombre de operación sin PII | Baja |
| HTTPS / red | Cleartext denegado, CAs del sistema, sin redirecciones; sin pinning | Decidir pinning con rotación | Media |
| WebView / deep links | Sin WebView; enlace de privacidad abre navegador externo | — | Info |
| Imágenes / archivos | FileProvider restringido a caché `order_photos`; MIME y tamaño | Moderación; limpieza de temporales [DESC] | Media |
| Autorización de pedidos/roles | Delegada al backend; cliente no concede permisos | Pruebas negativas en DEV (IDOR) | [DESC] |
| Dependencias | Sin SCA ejecutado; lint señala versiones antiguas | SCA real | [DESC] |
| Release | Sin R8 ni ofuscación; sin firma en pipeline | Habilitar con autorización de `gradle.properties` | Media |
| Duplicados / replay | Idempotencia en publicar y recompensa; guardas de doble toque | Verificar en DEV | Baja |
| CI | YAML probablemente inválido; SCA ficticio; tags sin SHA | Corregir | Alta (proceso) |

---

## 9. Pruebas y evidencia existente

| Tipo | Resultado | Fecha / artefacto | Nivel |
|---|---|---|---|
| Unitarias JVM | 536 / 59 suites / 0 fallos | XML 5-dic 12:37–12:38 local | [LOCAL] |
| Seguridad (subconjunto) | 64 / 10 suites / 0 | ídem | [LOCAL] |
| Integración loopback (subconjunto) | 164 `@Test` en 9 archivos / 0 | ídem | [LOCAL] |
| Lint | 0 errores, 52 avisos, 2 sugerencias (UseKtx 12, UnusedResources 7, GradleDependency 7, ApplySharedPref 6, NewerVersionAvailable 2, …) | 5-dic 12:40 | [LOCAL] |
| APK debug | 65 788 850 bytes, SHA-256 `b9a778a696f3ff15af75f684b355c1fbfbe38b7657d790af57632ab3b574f30d` (**difiere** de los hashes anotados en Memoria/auditorías) | 5-dic 12:37 | [COD] |
| Instrumentadas | 1 / 0 (plantilla) en SM-S926B | 3-dic | [LOCAL, dispositivo] |
| UI Compose / Espresso | **Ninguna** | — | — |
| Cobertura de código | **No medida** (sin herramienta) | — | [DESC] |
| DEV | Observaciones sueltas: login y publicar OK, accept 403, enrollment 503, GET perfil/status 200, `/health` 200 | 3–4 dic | [DEV-H] |
| Físico Oppo / Samsung | Rondas manuales parciales; ninguna sobre el APK actual acreditada. Hoy solo hay un SM-A576B conectado | — | [DESC] |
| Servidor local propio de backend | No consta | — | [DESC] |

En esta fase **no se re-ejecutó** ninguna prueba ni compilación; `adb devices -l` fue el único comando contra el dispositivo.

---

## 10. Problemas confirmados, hipótesis y sin resolver

### 10.1 Confirmados por inspección [COD]

| ID | Problema | Evidencia |
|---|---|---|
| C1 | Alta de repartidor imposible en producción | §6 |
| C2 | Sin forma de añadir teléfono tras el registro | `UsersApi.actualizarPerfil` sin consumidor |
| C3 | Red en hilo principal en Perfil (lectura y borrado). Efecto en dispositivo pendiente de reproducir | `PerfilScreen.kt:191-206`, ≈1042-1066; `CuentaEliminacionApi.kt` |
| C4 | Reporte marcado como enviado aunque falle; evidencia descartada | `PedidoFlowHost.kt:321-331`; `ApiPedidoSolicitanteRepository.kt:623-646` |
| C5 | Cancelación del solicitante ignora el error y navega | `PedidoFlowHost.kt:270-278, 340-347` |
| C6 | Recepción y calificación fallan en silencio | `PedidoFlowHost.kt:372-420` |
| C7 | Cancelación del repartidor siempre «no disponible» | `ApiPedidoSolicitanteRepository.kt:665`; `RescuerPedidoFlowHost.kt:213-216` |
| C8 | «Pedir» en detalle no hace nada visible | `ArticleDetailScreen.kt:250` |
| C9 | El solicitante no puede obtener datos de pago reales | `ApiPedidoSolicitanteRepository.kt:668` |
| C10 | `runBlocking` en UI | §2.4 |
| C11 | CI con clave duplicada y SCA sin plugin | `.github/workflows/ci.yml` |
| C12 | Validadores de texto sin uso | `ValidacionEntrada.kt:43-61` |
| C13 | Diagnóstico HTTP sin nombre de operación | `EnverHttp.kt:196,277` |
| C14 | Token FCM en claro y fuera de exclusiones de backup | `FcmTokenStore.kt`, `backup_rules.xml` |
| C15 | Datos bancarios locales sobreviven al borrado de cuenta | `RescuerStateStore` solo tiene `load`/`save` |
| C16 | «Olvidé mi contraseña» sin acción | `AppNavHost.kt:69-71` |

### 10.2 Hipótesis (no demostradas)
- H1: los 503 de enrollment se deben al flag apagado.
- H2: el workflow es rechazado por GitHub por la clave duplicada.
- H3: la UI con `runBlocking` produce ANR con red lenta.
- H4: el PATCH por reflexión falla en alguna versión de Android.
- H5: la «push observada» fue una notificación local.

### 10.3 Sin resolver / requiere terceros
Estado actual del backend y de sus flags; texto y versión de reglas; códigos reales de los 503; E2E aceptar→completar con dos cuentas; comportamiento en Oppo; moderación en servidor; TLS interno; rúbrica del profesor.

---

## 11. Diferencias entre código, documentación y backend; estado SDD

### 11.1 Diferencias

| Documento | Dice | Realidad |
|---|---|---|
| `tabla_respuesta.md` | 470 tests con 4 fallos; 4 endpoints; sin push ni borrado de cuenta; sin NSC; permisos sin notificaciones | **Obsoleto en casi todo; no entregar** |
| `docs/DEVSECOPS_AUDIT.md` | Arranque siempre en Welcome; sin NSC (§1); borrado de cuenta sin efectos | Arranca en Home con sesión; NSC existe; borrado llama a DELETE |
| `docs/DEVSECOPS_AUDIT.md` §0 vs §0.1 | No se calcula % / fórmula de % | Contradicción |
| `docs/ENVER_CURRENT_STATE_AUDIT.md` | Google Maps, Pedidos/Perfil como placeholder | MapLibre; pantallas implementadas |
| `AGENTS.md` | `maps-compose 6.12.2` | Retirado |
| `specs/README.md` | `APIs/` pendiente de contratos; FT-10 B1–B11 implementados | Contratos presentes; `FT-10/tasks.md` tiene 5 marcadas y 28 abiertas |
| `ci.yml` | SCA con OWASP Dependency-Check atribuido a FT-09 T-E1 | T-E1 es solo Dependabot; no hay plugin |
| Contrato 2.0 vs guía anterior | 33 operaciones; capacidades de pago CLABE READY | La app no implementa 6; varios docs hablan de 18 o 21 |
| Contrato: reportes | Sin evidencia adjunta | La UI permite elegirla sin avisar que no se envía |
| Contrato: `Accept` | Recomienda incluir `application/problem+json` | La app envía solo `application/json` (preferencia, no requisito) |

### 11.2 Estado SDD

- **Método:** constitución → `AGENTS.md` → spec → plan → tareas → implementación → verificación; firmas humanas por fase (`CHECKLIST_PR.md` §12).
- **Constitución 1.0.0:** sigue en **borrador sin ratificar**.
- **Reglas duras relevantes:** no ampliar alcance, no tocar UI/manifest/Gradle sin spec, no inventar verificaciones, no commits sin autorización.

| Slice | Fases A/B | Fase C | Tareas `[x]` / abiertas |
|---|---|---|---|
| FT-07 | Aprobadas 25-nov | Sin cierre | otro formato |
| FT-08 | Aprobadas | **Sin firmar** | 30 / 0 |
| FT-09 | Aprobadas | **Sin firmar** | 22 / 0 |
| FT-10 | Aprobadas | **Sin firmar** | 5 / 28 |
| FT-11 | Aprobadas | **Sin firmar** | 24 / 1 (matriz 26 preguntas) |
| FT-12 | Aprobadas | **Sin firmar** | 66 / 15 (físicas, 503, matriz) |
| FT-13 v1 | Spec, plan y tareas aprobados 4-dic | **Reservada** | otro formato; pendientes D1, D2, D4, D5; T6.1–T6.3 bloqueadas por alcance; T7.1–T7.2 abiertas |

- **Marcadas sin evidencia suficiente:** FT-09 (22/22) da por hecho un control SCA/CI que no se ha ejecutado en GitHub y deja un borrado de cuenta que ya no es el «sin efectos» auditado; 0 tareas abiertas en FT-08/FT-09 no equivale a cierre (Fase C sin firma). No se auditó tarea por tarea el resto.
- **Criterios pendientes:** matriz de 26 preguntas (ahora con texto), pruebas físicas, revisión humana de diff, E2E.

### 11.3 Cambios locales que hay que preservar

39 archivos modificados (+3 761/−731) y 195 sin seguimiento, entre ellos gran parte de la app, specs FT-08…13, pruebas, documentos, contratos y `dependabot.yml`. **No ejecutar `git reset`, `clean`, `checkout --` ni `stash` sin respaldo.** La raíz contiene además logs, `parse_xml.py`, clases sueltas bajo `org/maplibre/` y carpetas `NewFrames*/`: revisar antes de versionar (no borrar sin autorización).

---

## 12. Plan de corrección priorizado

Cada corrección funcional requiere spec/plan/tareas aprobados (`AGENTS.md` §3).

| Orden | Acción | Depende de |
|---|---|---|
| 0 | Respaldar y versionar el trabajo local (commit en la rama, con autorización; escaneo de secretos antes) | Autorización del propietario |
| 1 | Reproducir y corregir la red en hilo principal de Perfil | — |
| 2 | Decidir D2 (texto y versión de reglas, quién los entrega) y confirmar flag/503 con Backend | Backend + Producto |
| 3 | Edición de teléfono (PATCH verificado en dispositivo; decidir D1) | D1 |
| 4 | Ruta de producción del alta: proveedor de reglas, POST, compuerta y host; diagnóstico con nombre de operación | 2, 3 |
| 5 | Errores visibles: reporte, cancelación, recepción, calificación; retirar o corregir «Pedir», cancelar-repartidor y recuperación de contraseña | — |
| 6 | CI: YAML, SCA real, SHA; verificar una ejecución | 0 y autorización de dependencia |
| 7 | Pruebas de UI Compose y suite instrumentada | 1, 4, 5 |
| 8 | Endurecimiento: backup, limpieza bancaria, `FLAG_SECURE`, R8, 401 unificado | Autorización de `gradle.properties` |
| 9 | Moderación de texto/imágenes; push real | Backend, Firebase |
| 10 | Ronda E2E y física Oppo→Samsung con APK identificado por hash | 2–7 |
| 11 | Re-evaluar la matriz de seguridad y las 26 preguntas | Rúbrica |

---

## 13. Archivos a modificar en la siguiente fase (propuesta, sujeta a aprobación)

| Corrección | Archivos |
|---|---|
| Perfil en IO y limpieza tras borrado | `SRC/ui/screens/perfil/PerfilScreen.kt`, `CuentaEliminacionApi.kt`, `SRC/data/rescuer/RescuerStateStore.kt` y su implementación Keystore |
| Alta de repartidor | `SRC/data/AuthGraph.kt`, `data/rescuer/AltaRescatista.kt`, `data/remote/UsersApi.kt`, `ui/screens/rescuer/RescuerFlowHost.kt`, `RescuerRulesScreen.kt`, `ui/components/navigation/MainScaffold.kt`, `TEST/AltaRescatistaTest.kt` |
| Teléfono | `PerfilScreen.kt`, `UsersApi.kt`, `EnverHttp.kt` (PATCH) |
| Errores de pedido | `ui/screens/pedido/{PedidoFlowHost,ReporteScreen,CancelacionScreen,RecepcionScreen,CalificacionScreen}.kt`, `ui/screens/rescuer/RescuerPedidoFlowHost.kt`, `ui/screens/detail/ArticleDetailScreen.kt`, `navigation/AppNavHost.kt` |
| Diagnóstico | `data/remote/EnverHttp.kt`, `TEST/security/SecurityLogsTest.kt` |
| CI | `.github/workflows/ci.yml`; si se autoriza SCA, `build.gradle.kts` y `gradle/libs.versions.toml` |
| Pruebas UI | `app/src/androidTest/…` |
| Endurecimiento | `res/xml/backup_rules.xml`, `data_extraction_rules.xml`, `AndroidManifest.xml`, `app/build.gradle.kts` |
| Documentación | `Memoria.md`, `docs/DEVSECOPS_AUDIT.md`, `specs/…`, `CHECKLIST_PR.md`, `tabla_respuesta.md` |

---

## 14. Criterios de aceptación verificables

| Corrección | Se acepta cuando… |
|---|---|
| Respaldo | `git status` limpio en la rama y sin secretos en el diff |
| Perfil / borrado | En dispositivo: Perfil muestra datos del servidor; con cuenta desechable autorizada, 204 → sin sesión ni datos bancarios locales; 403 y 409 muestran su mensaje; sin `NetworkOnMainThreadException` |
| Teléfono | PATCH visible en traza, GET posterior devuelve el teléfono, en al menos un dispositivo físico |
| Alta | GET `false` → consentimiento sobre texto/versión entregados → un solo POST → GET `true` → perfil activo; 409/429/503 con mensaje y sin activación falsa; pruebas loopback verdes |
| Errores de pedido | Con respuesta 409/503 simulada, ninguna pantalla marca éxito ni abandona; prueba de UI por caso |
| Controles muertos | «Pedir», cancelar-repartidor y recuperación hacen algo real o no se muestran |
| CI | Ejecución enlazada en GitHub, verde, con SCA que produce reporte y falla ante severidad acordada |
| UI/instrumentadas | `connectedDebugAndroidTest` con casos de cada flujo, 0 fallos, reporte guardado |
| Endurecimiento | `assembleRelease` con R8 probado en dispositivo; backup sin prefs sensibles |
| Seguridad | Matriz re-evaluada con la rúbrica acordada, cero críticas abiertas en SCA/SAST y revisión humana firmada |
| Gate común | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` con salida registrada y hash del APK |

---

## Tabla final de prioridades

| Prioridad | ID | Hallazgo | Impacto | Corrección |
|---|---|---|---|---|
| **P0** | P0-1 | Alta de repartidor imposible + sin edición de teléfono (C1, C2) | Nadie nuevo puede repartir | Órdenes 2–4 |
| **P0** | P0-2 | Red en hilo principal en Perfil (C3; reproducir) | No se puede eliminar la cuenta ni leer el perfil allí | Orden 1 |
| **P0** | P0-3 | Trabajo sin versionar (§11.3) | Riesgo de pérdida total desde el 27-nov | Orden 0 |
| **P1** | P1-1 | CI probablemente inválido y SCA ficticio (C11) | Ningún control automático acreditable | Orden 6 |
| **P1** | P1-2 | Sin pruebas de UI ni suite instrumentada (preguntas 14, 26) | Control 26 incumplido | Orden 7 |
| **P1** | P1-3 | Sin moderación de texto ni imágenes (17, 18; C12) | Contenido inapropiado | Orden 9 |
| **P1** | P1-4 | Sin R8, backup incompleto, datos bancarios residuales (C14, C15) | Exposición de datos | Orden 8 |
| **P1** | P1-5 | Sin CD ni push real (6, 25) | Preguntas incumplidas | Órdenes 9 y posteriores |
| **P1** | P1-6 | Manejo de 401 inconsistente | Sesión revocada no se cierra en varias operaciones | Orden 8 |
| **P2** | P2-1 | Éxito falso en reporte; errores ocultos en cancelación, recepción y calificación (C4–C6) | El usuario cree algo que no ocurrió | Orden 5 |
| **P2** | P2-2 | Controles sin efecto: «Pedir», cancelar-repartidor, recuperación (C7, C8, C16) | Callejones sin salida | Orden 5 |
| **P2** | P2-3 | Sin datos de pago reales ni 6 operaciones del contrato (C9) | Pago incompleto | Spec nueva |
| **P2** | P2-4 | `runBlocking` en UI (C10); imágenes remotas no visibles | Congelamientos; función incompleta | Spec de refactor / FT-13 T6 |
| **P2** | P2-5 | Diagnóstico sin operación (C13) | No se pueden atribuir fallos DEV | Orden 4 |
| **P3** | P3-1 | Documentación obsoleta y contradictoria (§11.1) | Entregas erróneas | Orden 11 |
| **P3** | P3-2 | Parsers duplicados, estado duplicado, singletons huérfanos | Mantenimiento | Deuda |
| **P3** | P3-3 | Raíz desordenada, carpeta de paquete con punto, plantillas de prueba | Higiene | Deuda |
| **P3** | P3-4 | Constitución sin ratificar; versiones señaladas por lint | Gobierno / vigencia | Decisión humana |

---

## Anexo — Información y accesos que faltan

1. Backend/Infra: estado de los flags de enrollment y accept por instancia; `rulesVersion` vigente; logs y `traceId` de los tres 503 (con zona horaria del Oppo).
2. Producto: texto oficial de las reglas y quién entrega texto+versión a la app (D2); decisiones D1, D4, D5.
3. Profesor: rúbrica de puntuación, definición de «95 %» y el resto del documento (secciones anteriores al punto 3).
4. Cuentas de prueba autorizadas (solicitante y repartidor habilitado) y permiso explícito para E2E.
5. Oppo y Samsung disponibles; confirmación de qué APK tiene cada uno.
6. Proyecto Firebase y decisión sobre emisor push.
7. Acceso a GitHub Actions para comprobar el workflow.
