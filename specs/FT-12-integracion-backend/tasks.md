# Tasks — FT-12 Integración real del backend

> `[x]` solo con `verif:` ejecutado. Fases = misión §16.

## Fase 0 — Auditoría
- [x] T0.1 Sonda backend + inspección repo → `docs/INTEGRACION_BACKEND_AUDIT.md` (tabla maestra + auth + discrepancias D1–D6). verif: curl 2026-12-03 + agente explore; doc creado 2026-12-03
- [x] T0.2 SDD `specs/FT-12-integracion-backend/{spec,plan,tasks}.md` (autorización = misión). verif: archivos creados 2026-12-03

## Fase 1 — Infraestructura
- [x] T1.1 `EnverHttp` (transporte compartido GET/POST/PATCH/PUT, Bearer, HTTPS, diagnóstico) reutilizando `AuthApi.Resultado`. verif: `compileDebugKotlin` OK + `EnverHttpWireTest` 11/11 (2026-12-03)
- [x] T1.2 `ProblemasHttp` central: clasificación 400/401/403/404/409/429+Retry-After/500/503 sin exponer trazas. verif: `ProblemasHttpTest` 11/11 (2026-12-03)
- [x] T1.3 `UsersApi`: `me`, `actualizarPerfil` (solo campos enviados), `activarRol`, `rescuerStatus`, `inscribirRescatista` + DTO nullable. verif: `UsersApiContractTest` 16/16 (2026-12-03)
- [x] T1.4 `Idempotency-Key` en `EnverApiV1.crearPedido` (misma clave por intención; inyectable). verif: `EnverApiV1IntegrationTest` +3 tests (uuid/reutilización/clave por intención) (2026-12-03)
- [x] T1.5 `SecurityCapendTest` → whitelist de rutas de la guía. verif: `SecurityCapendTest` 2/2 (2026-12-03; whitelist ampliada con `/api/v1/media` en Fase 5)
- [x] T1.6 `AuthGraph.usersApi()` + diagnóstico `EnverUsers`. verif: `compileDebugKotlin` OK (2026-12-03)
- [x] T1.7 (adscrito a D1) Registro con `phone` opcional E.164; omitir si vacío; rechazar inválido sin red. verif: `AuthRegistroTelefonoTest` 5/5 (2026-12-03)

## Fase 2 — Solicitante y pedidos
- [x] T2.1 `OrdersApi` (feed paginado, detalle, mine, cancel sin body). verif: `OrdersApiContractTest` (2026-12-03)
- [x] T2.2 `EstadosBackend` mapeo central 7 oficiales → `EtapaPedido`. verif: `EstadosBackendTest` 6/6 (2026-12-03)
- [x] T2.3 Cablear paso 4 → repo REAL con Idempotency-Key + ID real (conservar diseño; sin éxito sin 2xx). verif: tests + compile (2026-12-03)
- [x] T2.4 `ApiPedidoSolicitanteRepository`: listarDisponibles/mine/consultarEstado/cancelar reales con errores honestos (503 ≠ vacío). verif: tests + compile (2026-12-03)
- [x] T2.5 UI feed/mis pedidos consumiendo lo real con estados vacío/error. verif: compile + diff (2026-12-03)

## Fase 3 — Repartidor
- [x] T3.1 `DeliveryApi`: assignedToMe + accept/startDelivery/arrive/requestCompletion sin cuerpo. verif: `DeliveryApiContractTest` (2026-12-03)
- [x] T3.2 `rescuer-status`/enrollment cableados (503 → desconocido, no deshabilitado). verif: `RescuerFlowHost` + `RescuerHomeScreen` + compile (2026-12-03)
- [x] T3.3 Feed repartidor REAL por defecto con sesión; DEMO conservado etiquetado. verif: `RescuerHomeScreen` default REAL con token + compile (2026-12-03)

## Fase 4 — Recepción y calificación
- [x] T4.1 `confirm-completion` (solicitante) desde RecepcionScreen. verif: `DeliveryApiContractTest` + `PedidoFlowHost` solo avanza con 2xx (2026-12-03)
- [x] T4.2 `POST rating` desde CalificacionScreen (solo Completado; éxito solo 2xx; 409 honesto). verif: `DeliveryApiContractTest` rating + `PedidoFlowHost` no marca enviado sin Ok (2026-12-03)

## Fase 5 — Medios y mapa
- [x] T5.1 `MediaApi.presign` + upload multipart sin Bearer + validación MIME/5MiB + mediaId al crear. verif: `MediaApiContractTest` (2026-12-03); **carga S3 real NO verificada** (infra pendiente). **Histórico, no conformidad vigente:** ambos catálogos requieren PUT raw autenticado; ver T-I3.
- [x] T5.2 Coordenadas paso 2 → payload (completas o ausentes; jamás 0,0). verif: `UbicacionPedidoTest` 6/6 + body con selectedLat/selectedLng en `EnverApiV1IntegrationTest` (2026-12-03)
- [x] T5.3 Documentar límites de mapa/geocoding (sin deps nuevas). verif: audit §mapa (2026-12-03)

## Fase 6 — Notificaciones
- [x] T6.1 Detección razonada del feed con dedup (solo `Publicado`); sin polling agresivo. verif: `NotificacionFeedDedupTest` + `SolicitudNotifier` dedup (2026-12-03); **polling REAL 5 s en RescuerHomeScreen** añadido en cierre (2026-12-03)
- [x] T6.2 Documentar push real = componente faltante (FCM server/infra) en audit + matriz. verif: audit §notificaciones (2026-12-03)

## Fase 7 — Pruebas, seguridad, evaluación
- [x] T7.1 Gates completos (compile/test/assemble/lint/sondeo). verif: `assembleDebug` OK · `testDebugUnitTest` **380/0** (51 suites; +51 vs baseline 329) · `lintDebug` BUILD SUCCESSFUL (2026-12-03); E2E sondeo: POST /orders 401 sin token, resto 503 (bloqueo infra documentado)
- [ ] T7.2 `docs/MATRIZ_EVALUACION_PROFESOR.md` (26 preguntas con evidencia). verif: **PENDIENTE** — texto de las 26 preguntas no reenviado por el propietario (decisión 2026-12-03: avanzar sin ella); no se inventan preguntas
- [x] T7.3 Docs de cierre (`Memoria.md`, audit, CHECKLIST) + informe por fase §18. verif: audit actualizado + Memoria.md entrada Fases 2–7 (2026-12-03)
- [x] T7.4 Cierre multi-dispositivo: (a) residuo DEMO en espera → timer solo `esDemo`, REAL solo polling; (b) polling razonado ESPERA/SEGUIMIENTO (solicitante) + SEGUIMIENTO (repartidor) + feed 5 s; (c) 409 → re-consultar sin aceptar en falso; (d) `listarAsignados` = assigned-to-me en feed REAL; (e) `UsersApi.me` en PerfilScreen; (f) UUID de registro persistido en `Identidad`. verif: `testDebugUnitTest` **382/0** · `assembleDebug` OK · `lintDebug` BUILD SUCCESSFUL (2026-12-03); E2E multi-dispositivo físico NO ejecutado (backend 503)

## Fase push/mapa/sync (misión 2026-12-04 — FCM + Maps + multidispositivo)
- [x] T-P1 Diagnóstico: 0 deps Firebase antes; `MAPS_API_KEY` no se leía de `local.properties` (Gradle no la auto-carga); guía sin endpoint de push. verif: grep + lectura `app/build.gradle.kts`/`local.properties` (solo claves, sin valores) (2026-12-04)
- [x] T-P2 FCM Android: `firebase-bom` 33.12.0 + `firebase-messaging`; plugin `google-services` **solo si** `app/google-services.json` existe; `EnverFirebaseMessagingService` (token→`FcmTokenStore`, data→`PushPedido`, notif→`PushNotifier` canal `solicitudes_fcm`); deep-link `EXTRA_ORDER_ID`/`EXTRA_PUSH_ROLE` en MainActivity→AppNavHost (requester→Pedidos; rescuer→modo repartidor). verif: `compileDebugKotlin` OK + `PushPedidoTest` + `assembleDebug` OK (2026-12-04)
- [x] T-P3 Contrato FCM mínimo documentado **sin llamar rutas inventadas**: `docs/CONTRATO_FCM.md` (register/revoke token, payload data, emisor, config Firebase, límites). verif: archivo creado (2026-12-04)
- [x] T-P4 Maps: `leerMapsApiKey()` en `app/build.gradle.kts` — prioridad `findProperty` → `local.properties` (sin imprimir valor); comentario Manifest actualizado. verif: `assembleDebug` OK; **clave no proveída → runtime pendiente del propietario** (2026-12-04)
- [x] T-P5 Sync multidispositivo (auditoría, sin cambio de diseño): polling solo con pantalla visible (`LaunchedEffect`+`delay`), 3/4/5 s razonados; sin WebSocket/SSE (grep 0); 409 re-query; backend fuente de verdad; DEMO/REAL por `esDemo`. verif: grep `PedidoFlowHost`/`RescuerHomeScreen` + tests existentes en verde (2026-12-04)
- [x] T-P6 Gates + docs: `assembleDebug` OK · `testDebugUnitTest` **389/0** (52 suites; +PushPedidoTest) · `lintDebug` BUILD SUCCESSFUL · sin secretos en diff · `Memoria.md`+audit+tasks actualizados. verif: 2026-12-04
- [ ] T-P7 E2E push real + mapa en dispositivo: **PENDIENTE** — requiere `google-services.json`, `MAPS_API_KEY`, backend emisor FCM y 2+ dispositivos; backend 503. No se declara operativo.

## Fase diagnóstico E2E físico (misión 2026-12-04 — 403 / recompensa / mapa)
- [x] T-D1 Diagnóstico 403 accept: wire Android correcto (§23); causa = autorización backend (`rescuerEnabled` §12); fix mensaje+pista re-enrollment sin simular aceptación. verif: `Aceptar403YRecompensaTest` 1/1 + `DeliveryApiContractTest` (2026-12-04)
- [x] T-D2 Recompensa +$10: sin endpoint en guía → `SinContrato` + copy honesto «No disponible: el backend no ofrece actualización…». verif: `Aceptar403YRecompensaTest` 1/1 (2026-12-04)
- [x] T-D3 Mapa lejano: eliminar `DefaultCampusCenter` Monterrey; cámara selección→dispositivo→manual; Geocoder sin bounds falsos. verif: grep 0 de `DefaultCampusCenter`/`25.6517` + `assembleDebug` OK (2026-12-04)
- [x] T-D4 Gates post-fix + docs (Memoria, audit §11, tasks). verif: `assembleDebug`+`testDebugUnitTest` **391/0**+`lintDebug` OK (2026-12-04)
- [ ] T-D5 E2E re-aceptar con cuenta `rescuerEnabled=true` + centrado mapa en dispositivo: **PENDIENTE** (backend/enrollment + capturas del propietario)
- [ ] T7.2 `docs/MATRIZ_EVALUACION_PROFESOR.md` (26 preguntas): sigue **PENDIENTE** — sin texto del propietario; no se inventan preguntas

## Fase auditoría correctiva (misión 2026-12-04 — DEMO / recompensa / 503 / notif / mensajes)
- [x] T-A1 DEMO fuera de producción: `pedidoSolicitanteRepo` siempre API; feed `esBuildDemo=false`; notificador/reputación sin copys DEMO visibles. verif: grep DEMO en UI + `assembleDebug` OK (2026-12-04)
- [x] T-A2 Recompensa +$10: botón/dialogo fuera de `EsperaPublicacionScreen` y `PedidoFlowHost`; repo `SinContrato` documentado en test. verif: `Aceptar403YRecompensaTest` (2026-12-04)
- [x] T-A3 Espera 503: polling en bucle + backoff 3→60 s; conserva último estado; copy sin HTTP. verif: `PedidoFlowHost` + gates (2026-12-04)
- [x] T-A4 Notificaciones: sin DEMO en título/canal; dedup persistente; `sembrarIds` en primera carga; tap `singleTop`/`onNewIntent` + HOME si hay sesión. verif: `SolicitudNotifier`/`PushNotifier`/`MainActivity`/`AppNavHost` + gates (2026-12-04)
- [x] T-A5 Mensajes: 403 funcional sin jerga; `mensajeDeProblema`/`MediaApi` sin HTTP en UI. verif: `Aceptar403YRecompensaTest` + grep (2026-12-04)
- [x] T-A6 Gates + docs (Memoria, audit §11A, tasks). verif: `assembleDebug`+`testDebugUnitTest` **391/0**+`lintDebug` 0 errors (2026-12-04)
- [ ] T-A7 Pruebas físicas Oppo/Samsung (lista en Memoria): **PENDIENTE** del propietario

## Fase contrato nuevo + cierre P5–P8 (DocumentacionActualizada, 2026-12-04)
- [x] T-B1 P4 alineación endpoints: `increase-reward`, `reports`, `DELETE /users/me` en API+repo+tests (`Aceptar403YRecompensaTest`, `UsersApiContractTest`, `SecurityEliminarCuentaTest`). verif: gates 408/0 (2026-12-04)
- [x] T-B2 P5 503/backoff: verificado en código+tests (sin cambio nuevo). verif: `PedidoFlowHost` + `ProblemasHttpTest`/`OrdersApiContractTest` (2026-12-04)
- [x] T-B3 P6 permisos contextuales: verificados (ubicación/cámara/POST_NOTIFICATIONS). verif: grep launchers (2026-12-04)
- [x] T-B4 P7: botón «Aumentar recompensa» restaurado (contrato §Rewards); CAPEND en `src/main` = 0. verif: gates 408/0 + grep CAPEND (2026-12-04)
- [x] T-B5 P8 cancelación: tests de regresión presentes y en verde. verif: `LogicaCancelacionTest`+`OrdersApiContractTest`+`FlujoCompletoCicloTest`+`CancelacionRepartidorTest` (2026-12-04)
- [x] T-B6 P9 matriz 16 áreas: **derivada** del inventario del contrato → `docs/MATRIZ_16_AREAS_PRUEBAS_DERIVADA.md` (etiqueta DERIVADA, no oficial T7.2; si llega texto del propietario prevalece). verif: archivo creado + gates 408/0 (2026-12-04)
- [x] T-B7 P10 docs: `Memoria.md` entrada cierre P5–P8; audit §11B; `CHANGELOG.md`; tasks; matriz §P9. verif: lectura + gates (2026-12-04)

## Fase P0 aceptación + P1 latencia (misión 2026-12-04)
- [x] T-C1 P0 traza accept/elegibilidad → causa raíz: doble render del mensaje + accept no invocado con `null`/`false` + status congelado. verif: lectura `RescuerDetallePedidoScreen`/`RescuerPedidoFlowHost`/`RescuerFlowHost`/`UsersApi`/`DeliveryApi` + contrato §23/§14 (2026-12-04)
- [x] T-C2 P0 fix: `ElegibilidadAceptar` (mensaje único, `false`→botón off, `null`→reconsulta status y accept solo si `true`); callback de elegibilidad al padre; Home «Revisar elegibilidad»/«Reintentar inscripción». verif: `ElegibilidadAceptarTest` 6/6 + gates 414/0 (2026-12-04)
- [x] T-C3 P0 condición Samsung vs contrato documentada (teléfono+enrollment+`rescuerEnabled=true`; flag apagado → 503/false/403). verif: audit §11C.3 (2026-12-04)
- [x] T-C4 P1 traza latencia: sin FCM/emisor; aviso local solo con pantalla visible; ciclo = 5 s + T1+T2. verif: `RescuerHomeScreen` polling + `CONTRATO_FCM.md` (2026-12-04)
- [x] T-C5 P1 optimización en arquitectura real: feed en paralelo (`async`); intervalo 5 s intacto (sin baseline en dispositivo). verif: `RescuerHomeScreen` + gates 414/0 (2026-12-04)
- [x] T-C6 P2 regresión: suite completa + lint en verde (sin tocar cancelación/recompensa/403). verif: `testDebugUnitTest` **414/0** (54 suites) + `lintDebug` 0 errors (2026-12-04)
- [x] T-C7 P3 tests: `ElegibilidadAceptarTest` (true/false/null/DEMO/sin-duplicado). verif: incluido en 414/0 (2026-12-04)
- [x] T-C8 P4 docs: `Memoria.md`, audit §11C, `CHANGELOG.md`, tasks. verif: escritura + gates (2026-12-04)
- [ ] T-C9 E2E físico Oppo→Samsung accept corregido + cuenta con `rescuerEnabled=true` + medición latencia antes/después paralelo: **PENDIENTE** (dispositivos + backend)

## Slice P0–P4 — Alta, aviso local y nombre del solicitante (2026-12-04)

> Evidencia técnica en [auditoría §11D](../../docs/INTEGRACION_BACKEND_AUDIT.md#11d-ft-12-slice-p0p4-alta-aviso-local-y-nombre-del-solicitante). Las marcas siguientes no equivalen a aprobación humana ni a validación en dispositivo.

- [x] P0 Alta de repartidor: antes el CTA de bienvenida enviaba el enrollment y un fallo de perfil podía devolver a primera visita. Distinguir teléfono ausente de no verificado, enviar el `POST` antes de bienvenida, persistir por cuenta y mostrar bienvenida solo con `Ok` y `rescuerEnabled=true`; CTA solo navega. `GET /users/me/rescuer-status` recupera el alta al reabrir; la marca local no concede `accept`. verif: inspección de `RescuerFlowHost` y gate P3; `UsersApiContractTest` existente.
- [x] P1 Aviso local: `PendingIntent` con URI única por pedido, `orderId` y rol `rescuer`; `MainScaffold` no consume antes de tiempo. Mantener el ID pendiente durante onboarding; en Home consultar `GET /orders/{id}` sin depender del feed, validar ID y asignación para pedidos no publicados que se puedan abrir, y separar el error del aviso del error del feed. verif: inspección de `SolicitudNotifier`, `MainScaffold`, `RescuerFlowHost` y `RescuerHomeScreen`, dedup existente y gate P3; tap en dispositivo pendiente.
- [x] P2 Propagar `OrderDetail.requesterName` al modelo y al repartidor; en refresh conservar el previo solo para el mismo ID y si el detalle no trae nombre. verif: nuevos casos en `OrdersApiContractTest` y `PedidoDetalleSolicitanteMapperTest` (+8 pruebas netas), incluidos en P3.
- [x] P3 Gate ejecutado y verificado: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --max-workers=2` → **BUILD SUCCESSFUL (3m55s)**. Intentos con límites de 300/360 s expirados; corrida final exitosa. XML: **422 pruebas, 55 suites, 0 fallos/errores/saltos**; lint: **0 errores**.
- [x] P4 Revisión visual estática y registro documental (Memoria, auditoría, changelog y tasks). verif: revisión estática de paso bancario, bienvenida, Home y detalle de repartidor; el baseline no inventaría los frames de repartidor y no se tomaron capturas. Sin instrumentadas ni E2E en este slice.
- [ ] Prueba física Oppo→Samsung: un solo dispositivo en ADB. Confirmar cuenta y flag del backend, `200` con `rescuerEnabled=true`, recuperación del alta al reabrir, tap en frío/caliente y nombre real del solicitante tras abrir y refrescar el detalle.
- [ ] Pendiente separado: edición de teléfono. `PerfilScreen` no ofrece editarlo.
- [ ] Deuda preexistente fuera del slice: polling del feed activo al abrir detalle interno; error de push `requester` con selección previa. No corregidos; ver auditoría §11D.
- [ ] Aceptación humana pendiente, sin firma. Sin commits, push ni PR.

## Seguimiento de auditoría integral P0–P10 (2026-12-04)

> [Auditoría §12](../../docs/INTEGRACION_BACKEND_AUDIT.md#12-auditoría-integral-ft-12-p0p10): fuentes, matriz, evidencias E1–E4 y reporte. Las tareas abiertas precisan alcance y verificación futura; no son autorización para implementar ni reabren las marcas históricas como si fueran evidencia actual.

- [x] T-I0 Consolidación documental P0–P10. verif: comparación de los cuatro pares de fuentes y lectura de handoffs; matriz §12 y resultados E1–E4 del agente principal. Gate **12s**, unitario **UP-TO-DATE** (XML previos **422/55/0**), lint **0 errores**; sin nuevas pruebas.
- [x] T-I0a Reejecución de la suite JVM existente: `:app:testDebugUnitTest --rerun --max-workers=2` → BUILD SUCCESSFUL (16 s). Ver [auditoría §12 E5](../../docs/INTEGRACION_BACKEND_AUDIT.md#evidencia-física-y-del-gate).
- [x] T-I0b Revisión humana de [FT-13 Backend 2.0](../FT-13-backend-20/spec.md) v1. Fase A aprobada el 2026-12-04; verif: firma del propietario en spec §14 y `CHECKLIST_PR.md` §12. [Plan v1](../FT-13-backend-20/plan.md) redactado; falta su aprobación explícita antes de descomponer las tareas.
  - Seguimiento: referencias de Fase A preparadas en FT-13 §14. La línea base volvió a pasar build, JVM (422 pruebas, 55 suites, 0 fallos) y lint (0 errores); la ronda física se hará una vez sobre el APK final. Ver auditoría §12, «Seguimiento FT-13».
- [ ] T-I1 Backend/Infra: enviar y correlacionar los tres 503 según el reporte §12. Verif. pendiente: origen/ProblemDetails si existen, flag, versión y dependencia en api-a/api-b; alta válida 200 y status posterior `true` con fixture autorizado.
- [ ] T-I2 Android/Producto: proponer y aprobar reconciliación de enrollment tras éxito/resultado ambiguo, mensajes y cooldown, edición de teléfono y conservación del gate `accept`. Verif. pendiente: tests de `true`/`false`/desconocido y sin bypass, 409, 429 con `Retry-After`, 503/red y CTA sin doble envío.
- [ ] T-I3 Android/Seguridad: revisar R13 y plan de media/render. Verif. pendiente: contrato reserva 201 → PUT raw mismo origen con Bearer, MIME y longitud exactos → 200 → asociación; cubrir rechazos, caducidad, URI y placeholder. No aplicar el protocolo multipart histórico.
- [ ] T-I4 QA/Android: con autorización y artefacto identificado, verificar en Oppo/Samsung alta y reapertura, gate de accept, aviso local/dedup en frío y caliente, nombre real tras apertura y refresh, captura/preview y render, recompensa y cancelación. No instalar en esta pasada; Samsung no estuvo en ADB. FCM requiere contrato/infra y prueba separada (criterio histórico de Maps de T-P7 no aplica a MapLibre).
- [ ] T-I5 Revisor humano/Producto: revisar y aprobar las revisiones necesarias de spec → plan → tasks conforme a AGENTS §3; antes del cierre, revisión de arquitectura, seguridad, baseline visual y fases aplicables del checklist. Ejecutar `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` y pruebas del slice una vez implementado. Sin firma ni estado de producción completa; T7.2 sigue pendiente.

**Seguimiento posterior (2026-12-05):** [auditoría §13](../../docs/INTEGRACION_BACKEND_AUDIT.md#13-ft-13-verificacion-parcial) y [registro FT-13](../FT-13-backend-20/tasks.md#evidencia-t73) conservan las firmas A/B y distinguen el gate parcial de la futura ronda Oppo/Samsung. El reporte histórico de los 503 sigue vigente, sin causa interna ni nueva solicitud DEV. No se cambian las marcas históricas de FT-12: su **T7.2 (rúbrica de 26 preguntas no aportada)** sigue pendiente y no es la T7.2 (ronda física) de FT-13. CLABE por pedido permanece `E2E_PENDING` y fuera de alcance.
