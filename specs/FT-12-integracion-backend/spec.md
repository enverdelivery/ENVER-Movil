# FT-12 — Integración real del backend (flujos, mapa, notificaciones, auditoría)

> Spec SDD · plantilla `specs/_template.md` · rector: constitución §A.
> **Autorización de producto**: mensaje del propietario «ENVER — Integración real del backend, flujos funcionales, mapa, notificaciones y auditoría DevSecOps» (2026-12-03). Ese texto, incluida la guía de contrato que cita, es la fuente de contrato vigente.

## 1. Problema y contexto

ENVER tiene login/logout/registro reales y un cliente `POST /orders` probado, pero **los flujos funcionales de pedidos (paso 4, feed, detalle, mis pedidos, cancelación, transiciones, calificación), perfil/roles/elegibilidad, medios y notificaciones dependen de datos DEMO/locales o de stubs `SinContrato`** (evidencia: `docs/INTEGRACION_BACKEND_AUDIT.md` §2). El backend está **mayoritariamente 503** (sonda 2026-12-03 §0 del audit: solo `/health` 200 y `POST /orders` 401 vivo), lo que bloquea E2E pero no la escritura de integración verificable por contrato con dobles.

## 2. Objetivo

Convertir progresivamente esos flujos a las APIs de la guía **sin reconstruir la app, sin rediseñar pantallas y sin respuestas DEMO ante fallos reales**. Cada fase se verifica antes de avanzar (misión §16). Fuera de alcance: commits/push/PR; secretos; inventar endpoints/claves; FCM con credenciales de servidor; rediseños; eliminar el modo DEMO etiquetado mientras sea la única fuente ejecutable de un flujo; reemplazar login/logout que ya cumplen contrato.

## 3. Estado actual (resumen de la auditoría Fase 0)

- **Real**: register/login/logout + token Keystore (`AuthApi.kt`, `SessionManager.kt`), `EnverApiV1.crearPedido` (probar, sin consumidor UI), mapa paso 2 (Google Maps + Geocoder + permisos en contexto).
- **Mock/local**: paso 4 publica en `DemoPedidoRepository` (`MainScaffold.kt:156-171`); feed repartidor con fixtures; mis pedidos en store memoria; transiciones/calificación/cancelación locales; rol/navegación en memoria (`MainScaffold.kt:43`); elegibilidad en Keystore local; `mediaId` siempre null; notificación local DEMO.
- **No existe**: `GET/PATCH /users/me`, `active-role`, `rescuer-status`, `rescuer-enrollment`, feed `GET /orders`, `GET /orders/{id}`, `/mine`, `/assigned-to-me`, transiciones HTTP, `/cancel`, `/rating`, `/media/presign`, `Idempotency-Key`, WorkManager/FCM.
- **Discrepancias** registradas en audit §5 (D1–D6): prevalece la guía.

## 4. Requisitos

| # | Requisito | Fuente | Prioridad |
|---|---|---|---|
| R1 | Transporte/errores centralizados: clasificación Problem Details 400/401/403/404/409/429(+Retry-After)/500/503 con las reglas de la misión §10; sin tokens/trazas en mensajes ni logs | §10 | Alta |
| R2 | `GET /users/me` como fuente de verdad de perfil (id, fullName, email, phone?, activeRole, rescuerEnabled, rescuerLevel?, rating?); UI pinta lo que el servidor devuelva, nullable = sin dato | §3 | Alta |
| R3 | `PATCH /users/me` solo `fullName`/`phone` (enviar solo campos modificados; `phone:null` para limpiar); `PUT /active-role` con `Rescatista|Solicitante` (cambia modo de navegación, no concede elegibilidad) | §3 | Alta |
| R4 | `GET /users/me/rescuer-status`: distinguir habilitado/desahabilitado/**desconocido** (503 ≠ deshabilitado); `POST /rescuer-enrollment` con `acceptedRules:true` + `rulesVersion` exacta, sin datos bancarios inventados | §3 | Media |
| R5 | Crear pedido **real** desde el paso 4: mismo `EnverApiV1.crearPedido`, ahora con `Idempotency-Key` UUID por intención (reutilizar en reintento); éxito solo con 2xx; no mostrar publicado antes; conservar ID real | §4 | Alta |
| R6 | Feed `GET /orders?limit=20&cursor=` paginado `{items,nextCursor}` para repartidor; estado vacío propio; sin datos inventados; distinguir de míos | §4 | Alta |
| R7 | `GET /orders/{id}` detalle con nullable honesto; `GET /orders/mine` para Pedidos (sin filtrar cancelados/completados) | §4 | Alta |
| R8 | Cancelar vía `POST /orders/{id}/cancel` **sin motivo** en modo REAL; no marcar local antes de 2xx; 409 → reconsultar | §4 | Alta |
| R9 | Estados: mapeo **centralizado** JSON→`EtapaPedido` con los 7 estados oficiales; estados internos (CONSIGUIENDO…) jamás se envían al backend | §2/§5 | Alta |
| R10 | Transiciones del repartidor (`accept`, `start-delivery`, `arrive`, `request-completion`) **sin cuerpo**, esperando respuesta; `confirm-completion` solo del solicitante; anti doble toque ya existente conservado | §5 | Alta |
| R11 | `GET /orders/assigned-to-me` para pedidos asignados del repartidor; elegibilidad solo del servidor | §5 | Alta |
| R12 | Calificación `POST /orders/{id}/rating {score,comment?}` solo sobre Completado y por el solicitante; éxito solo 200/201; 409 → información verificada | §7 | Media |
| R13 | Medios: `POST /media/presign` → validación MIME (jpeg/png) y 1B–5MiB → upload multipart **sin Bearer** → conservar `mediaId` → crear pedido con él; estados de carga/ error/ reintento honestos | §6 | Media |
| R14 | Coordenadas: enviar `selectedLat/selectedLng/selectedAddressLabel/locationDetail` según contrato; completas o ambas ausentes; jamás `0,0`; ya existen en payload `EnverApiV1.kt:45-52` → cablear desde paso 2 | §4/§8 | Media |
| R15 | Mapa: conservar la implementación real existente (paso 2); seguimiento sin inventar posición; permisos en contexto; sin dependencias nuevas (stack maps-compose ya presente) | §8 | Media |
| R16 | Notificaciones: (a) detección por consulta razonada de `GET /orders` con dedup y solo si sigue `Publicado`; (b) push real **no se declara** sin FCM/infra externa → documentar componente faltante; sin polling agresivo | §9 | Media |
| R17 | Pruebas: contratos de DTOs/headers/cuerpos/estados/errores/idempotencia/dedup con dobles; no debilitar tests existentes; actualizar `SecurityCapendTest` al nuevo contrato aprobado (whitelist de rutas de la guía) | §13 | Alta |
| R18 | Matriz 26 preguntas en `docs/MATRIZ_EVALUACION_PROFESOR.md` con evidencia real; sin porcentajes inventados | §14 | Alta |
| R19 | Docs: mantener `docs/INTEGRACION_BACKEND_AUDIT.md`, `Memoria.md`, specs/checklist coherentes; registrar bloqueos 503 por fase | §15 | Alta |

## 5. Criterios de aceptación

1. Cada fase de la misión §16 deja su verificación ejecutada (comando real) o su bloqueo documentado.
2. Los flujos integrados **no** usan respuestas DEMO ante fallo real (misión §0.7): error honesto + estado conservado.
3. Ninguna pantalla cambia de identidad visual fuera de lo declarado aquí (constitución §A.4/§E; baseline + revisión visual cuando haya UI).
4. `testDebugUnitTest` en verde al cierre de cada fase; sin secretos ni commits.
5. R18 completo antes del cierre de la misión.

## 6. Riesgos y preservación

- **503 del backend**: E2E bloqueado → contratos con dobles + re-sondeo por fase (audit §0). Nunca simular éxito.
- **UI en vivo**: paso 4/feed/Perfil pertenecen a flujos FT-08/10/11 → cambios mínimos de fuente de datos, revisión visual estática al cierre.
- **`SecurityCapendTest`**: se actualiza **junto con** la implementación citando la guía (no antes).
- **`MainScaffold`/`CreateOrderFlowScreen`**: zona delicada (constitución §4 AGENTS): toques mínimos.

## 7. Fuera de alcance explícito

Commits/push/PR; dependencias nuevas (incluido FCM); claves nuevas; endpoints no listados en la guía; moderación de contenido (no existe → no se afirma); eliminación de cuenta con efecto real (sin endpoint); rediseño de pantallas; borrar el modo DEMO.

## Aprobación

| Fase | Estado | Revisor | Fecha | Evidencia |
|---|---|---|---|---|
| A — Especificación | **Aprobada** (autorización de producto) | Mensaje del propietario (misión completa) | 2026-12-03 | Texto de la misión §0–§18 en la conversación; `docs/INTEGRACION_BACKEND_AUDIT.md` (Fase 0) |
| B — Planificación | **Aprobada** (autorización de producto) | Idem | 2026-12-03 | `plan.md` + `tasks.md` FT-12 |
| C — Implementación | Pendiente (se cierra por fase con evidencia) | — | — | — |
