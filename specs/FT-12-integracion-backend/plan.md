# FT-12 plan — Integración real del backend

> Plan por fases de la misión §16. Archivos = permiso de cambio. Los protegidos (tema, navbar, `NavRoutes`, auth screens, `gradle/libs.versions.toml`, secretos) no se tocan salvo lo declarado.

## Fase 0 — Auditoría (HECHA)
- `docs/INTEGRACION_BACKEND_AUDIT.md` (creado). Sondas curl solo-lectura. Sin cambios de código.

## Fase 1 — Infraestructura mínima
- **Nuevo** `data/remote/EnverHttp.kt`: transporte compartido (GET/POST/PATCH/PUT con/sin cuerpo, Bearer, HTTPS guard, timeouts, sin redirects, diagnóstico op/etapa/http/duración) reutilizando `AuthApi.Resultado`/`TipoRed` (sin duplicar semántica).
- **Nuevo** `data/remote/ProblemasHttp.kt`: clasificación central por código (VALIDACION/SESION/DENEGADO/NO_ENCONTRADO/CONFLICTO/LIMITE/SERVIDOR/INDISPONIBLE) + extracción segura de `code/detail/traceId/Retry-After` (sin exponer trazas al usuario).
- **Nuevo** `data/remote/UsersApi.kt`: `me()` GET, `actualizarPerfil(fullName?,phone?)` PATCH (solo campos enviados), `activarRol(rol)` PUT, `rescuerStatus()` GET, `inscribirRescatista(rulesVersion)` POST — todos Bearer.
- **Nuevo** `data/users/PerfilRemoto.kt` (o en UsersApi): DTO con nullable defensivo.
- `EnverApiV1.crearPedido`: + header `Idempotency-Key` (parámetro inyectable para tests).
- Tests: `UsersApiIntegrationTest` (servidor JDK local: rutas, headers, bodies, nullables, 401/409/429/503), `IdempotencyKeyTest`.
- `SecurityCapendTest`: migrar a **whitelist** de rutas aprobadas por la guía (los rutas nuevas dejan de estar prohibidas; cualquier `/api/v1/` fuera de la lista falla).
- `AuthGraph`: fábrica `usersApi()` con diagnóstico Logcat `EnverUsers`.

## Fase 2 — Solicitante y pedidos
- `data/remote/OrdersApi.kt`: `feed(limit,cursor)`, `detalle(id)`, `mine()`, `cancelar(id)` (sin body), transiciones confirm (`confirm-completion`)… (delivery se agrupa en Fase 3).
- `data/pedido/EstadosBackend.kt`: mapeo central `String → EtapaPedido` (7 oficiales) + inverso; error ante estado desconocido (no inventar).
- Cablear **paso 4 → REAL**: `MainScaffold` publica vía repo REAL cuando hay sesión (mantener fallback DEMO solo si `esBuildDemo`; discutido en tasks) con `Idempotency-Key` por intención + ID real en store.
- `ApiPedidoSolicitanteRepository`: implementar `listarDisponibles` (GET feed), `listarMisPedidos` (mine), `consultarEstado` (detalle), `cancelar` (sin motivo REAL) con manejo honesto de 503.
- UI: conservar diseños; estados vacío/error existentes.

## Fase 3 — Repartidor
- `DeliveryApi.kt`: `assignedToMe()`, `accept`, `startDelivery`, `arrive`, `requestCompletion` (sin cuerpo).
- `UsersApi.rescuerStatus/inscribirRescatista` cableados a `RescuerFlowHost`/`PerfilScreen` (estado desconocido honesto).
- Feed repartidor REAL → `RescuerFeedSource.porDefecto` deja de estar hardcodeado a DEMO cuando haya token (fase decide: pestaña REAL activa por defecto con sesión; DEMO conservado como opción etiquetada).

## Fase 4 — Recepción y calificación
- `confirm-completion` desde `RecepcionScreen` (solicitante) y `rating` desde `CalificacionScreen` vía `RatingsApi`/repo; 409 → reconsultar.

## Fase 5 — Medios y mapa
- `MediaApi.presign` + uploader multipart a `uploadUrl` **sin Bearer**; validación MIME/5MiB; `mediaId` → paso 4.
- Coordenadas del paso 2 → payload `EnverApiV1` (campos ya existentes).
- Mapa: sin cambios (real en paso 2); documentar límites (Geocoder offline).

## Fase 6 — Notificaciones
- Detección: refresco razonado del feed con dedup (`SolicitudNotifier.debeAvisar` ya existe) — sin WorkManager nuevo (dependencia nueva prohibida): refresco ligero en `LaunchedEffect` del home repartidor con intervalo conservador + cancelación al salir.
- Push entre dispositivos: **documentar componente faltante** (FCM server + suscripción) en audit/matrix; no implementar.

## Fase 7 — Pruebas, seguridad, evaluación
- Suites por fase (arriba), matriz `docs/MATRIZ_EVALUACION_PROFESOR.md` (26), gates completos, docs (`Memoria.md`, audit actualizado, CHECKLIST).

## Protegidos
`ui/theme/*`, `MainScaffold` (layout), `NavRoutes`/`NavigationActions`, `AndroidManifest` (permisos: no añadir), `gradle/*`, `local.properties`, `KeystoreTokenStorage`, pantallas auth (salvo lo mínimo de registro phone), `gradle.properties`.

## Gates por fase
`.\gradlew.bat :app:compileDebugKotlin` · `:app:testDebugUnitTest` · (cierre) `:app:assembleDebug` · `:app:lintDebug` · re-sondeo curl antes de declarar E2E.
