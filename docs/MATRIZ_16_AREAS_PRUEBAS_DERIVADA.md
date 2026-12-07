# Matriz de 16 áreas de prueba — DERIVADA del contrato móvil

> **ESTADO: DERIVADA (no oficial).** El texto fuente de la matriz T7.2 de 16 áreas **no existe** en el repo, `specs/` ni `DocumentacionActualizada` (mismo caso que T7.2 / 26 preguntas: no se inventa una lista ajena). Esta matriz se **deriva** de la sección *Inventario* + *Detalle por operación* de `DocumentacionActualizada/backend-api-contract.md` (commit `95ee6f1…`). Si el propietario reenvía la lista oficial, **prevalece esa** y esta queda como histórico.
>
> Fuente primaria: `DocumentacionActualizada/backend-api-contract.md` · Gates de cierre: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **408 tests / 0 failures / 53 suites · lint 0 errors** (2026-12-04).

## Criterio de cobertura

| Estado | Significado |
|---|---|
| **JVM** | Contrato/lógica cubierto por tests unitarios/contrato con doble de red (no = E2E físico) |
| **Código** | Implementación presente; sin test dedicado de esa área o solo parcial |
| **Bloqueado** | Infra/contrato móvil ausente o backend 503; no se declara operativo |
| **N/A móvil** | Operación del contrato no destinada a consumo móvil en esta entrega |

## Las 16 áreas (derivadas)

| # | Área | Operaciones contrato | Evidencia Android | Estado |
|---|---|---|---|---|
| 1 | Registro | `POST /auth/register` (+ `phone?` E.164) | `AuthApiIntegrationTest`, `AuthRegistroTelefonoTest` | **JVM** |
| 2 | Login / logout / sesión | `POST /auth/login`, `POST /auth/logout`; sin refresh (`expiresIn` 900 s) | `AuthApiIntegrationTest`, `SessionManagerTest`, `SecuritySesionTest` | **JVM** (E2E backend 503) |
| 3 | Perfil | `GET/PATCH /users/me` | `UsersApiContractTest`, `PerfilScreen` + `UsersApi.me` | **JVM** |
| 4 | Crear pedido | `POST /orders` (Idempotency-Key, coords completas/ausentes) | `EnverApiV1IntegrationTest`, `UbicacionPedidoTest` | **JVM** |
| 5 | Feed de pedidos | `GET /orders` (cursor, `nextCursor`, `MAX_PAGINAS`) | `OrdersApiContractTest`, `ApiPedidoSolicitanteRepository` | **JVM** |
| 6 | Mis pedidos | `GET /orders/mine` | `OrdersApiContractTest` | **JVM** |
| 7 | Detalle de pedido | `GET /orders/{id}` | `OrdersApiContractTest` | **JVM** |
| 8 | Cancelación | `POST /orders/{id}/cancel` (sin body) | `OrdersApiContractTest` (409/503/401/red), `LogicaCancelacionTest`, `FlujoCompletoCicloTest` | **JVM** |
| 9 | Aceptación + transiciones delivery | `accept`, `start-delivery`, `arrive`, `request-completion`, `assigned-to-me` | `DeliveryApiContractTest`, `FlujoRepartidorLogicaTest` | **JVM** (accept Ready=No en contrato) |
| 10 | Confirmación de recepción | `POST /orders/{id}/confirm-completion` | `DeliveryApiContractTest`, `PedidoFlowHost` solo avanza con 2xx | **JVM** |
| 11 | Calificación | `POST /orders/{id}/rating` | `DeliveryApiContractTest` | **JVM** |
| 12 | Recompensa | `POST /orders/{id}/increase-reward` | `Aceptar403YRecompensaTest` (ruta/cuerpo/Idempotency-Key/límite) | **JVM** |
| 13 | Reportes | `POST /orders/{id}/reports` (literales `ReportCategory`) | `Aceptar403YRecompensaTest`, `CategoriasReporte.aLiteralContrato` | **JVM** |
| 14 | Elegibilidad / inscripción rescuer | `GET /users/me/rescuer-status`, `POST /users/me/rescuer-enrollment` | `RescuerFlowHost`, `RescuerEstadoTest`, copy 403 sin jerga | **JVM** (enrollment Ready=No) |
| 15 | Medios | `POST /media/presign` + `PUT /media/{id}/upload` | `MediaApiContractTest` | **JVM** (S3 real **bloqueado**) |
| 16 | Errores transversales + cuenta | `application/problem+json`, 503/`Retry-After`, `DELETE /users/me` | `ProblemasHttpTest`, `EnverHttpWireTest`, `SecurityEliminarCuentaTest`, `UsersApiContractTest` DELETE | **JVM** |

## Fuentes externas al cliente (no se declaran operativas)

| Capacidad | Estado contrato | Android |
|---|---|---|
| Refresh de token | **NOT IMPLEMENTED** | sesión limitada a `expiresIn` 900 s |
| Registro/rotación token push | **NOT IMPLEMENTED** | código FCM listo; sin `google-services.json` ni emisor |
| Adjuntar evidencia a reporte (proveedor normal) | **NOT IMPLEMENTED** | URI local no se sube |
| Transferencias / wallet | **NOT IMPLEMENTED** | N/A |

## Límites honestos de esta matriz

1. **No es la lista oficial T7.2** (derivada del inventario del contrato; si llega el texto del propietario, se sustituye).
2. Cubre **contrato/lógica JVM**, no E2E físico Oppo/Samsung ni backend vivo (503 intermitente documentado).
3. Áreas 9/14/15 tienen operaciones con `Ready: No` o infra pendiente; el estado no se pinta en verde de producto.
4. Gates de la matriz: **408/0/53 + lint 0 errors** (mismo comando que el resto del cierre).
