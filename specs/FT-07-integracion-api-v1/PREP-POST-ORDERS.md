# FT-07 — Preparación bloque `POST /api/v1/orders` (NO implementado)

> **Estado**: preparación documental. **No** hay cambios en código de producción.  
> **Gate**: Fase A (spec) + Fase B (plan/tasks) **sin firmar** → no se codifica (constitución §A.3).  
> **Contrato body (PDF v3, verificado)**:
> ```json
> {"selectedCategory":"Comida","orderTitle":"Necesito una torta","specialInstructions":"Sin cebolla","tarifa":"30","deliveryTime":"Ahora","mediaId":null}
> ```

---

## 1. Coincidencia contrato ↔ wizard (inspección 2026-11-25)

| Campo body | ¿Existe en UI? | Origen | ¿Listo para mapear? |
|---|---|---|---|
| `selectedCategory` | Sí | `CreateOrderUiState.selectedCategory` | Sí (mismos literales) |
| `orderTitle` | Sí | `orderTitle` | Sí |
| `specialInstructions` | Sí | `specialInstructions` | Sí |
| `tarifa` | Sí | `tarifa` string + `isValidTarifa` | Sí (enviar string) |
| `deliveryTime` | Sí | `deliveryTime` (`"Ahora"` es opción real) | Sí; validar vocabulario con server |
| `mediaId` | **No** | — | Enviar **siempre `null`** en este bloque (sin presign) |
| `photoPath` / `imageResId` | Locales | wizard / `OrderItem` | **Jamás** en el body |

**No se afirma** que el servidor aceptará el body hasta que un POST real devuelva 2xx (hoy **503**).

---

## 2. Archivos que se modificarían (lista de permiso del plan §3)

| Archivo | Cambio previsto | Riesgo |
|---|---|---|
| `data/remote/AuthApi.kt` **o** `data/remote/EnverApiV1.kt` (nuevo) | `post` con Bearer + `crearPedido(...)` con body literal | Medio (regresión auth si se toca AuthApi) |
| `data/json/JsonLite.kt` | Solo si hace falta body con `null` (`mediaId`) — extensión mínima | Bajo |
| `data/AuthGraph.kt` | Exponer instancia de la API V1 (aditivo) | Bajo |
| `data/orders/OrdersRepository.kt` (o equivalente delgado) | Validación previa + POST + mapeo 2xx/4xx/5xx/red | Bajo |
| `ui/screens/createorder/CreateOrderStep4Screen.kt` | Sustituir éxito local por tri-estado loading/ok/error; sin reset de UiState en fallo; anti-doble-tap | **Alto** (baseline) |
| `app/src/test/.../EnverApiV1IntegrationTest.kt` (nuevo) | Tests de contrato (§3) | Bajo |
| `docs/CHANGELOG.md`, `Memoria.md` | Cierre | Bajo |

**Protegidos (no se tocan)**: Manifest, `build.gradle.kts`, `libs.versions.toml`, tema, `NavRoutes`/`NavigationActions`, auth UI, `SampleArticles`/`PedidosLocalState` (siguen hasta #5/#8), cancel/delivery/enrollment/media.

---

## 3. Pruebas que se añadirían (mock `com.sun.net.httpserver`)

| # | Prueba | Aserción |
|---|---|---|
| T-a | Body literal create | Bytes del request == JSON del PDF (con `mediaId:null`, sin `photoPath`) |
| T-b | Path + verb | `POST /api/v1/orders`, `Content-Type: application/json` |
| T-c | Bearer | `Authorization: Bearer <token de sesión de prueba>` |
| T-d | 2xx | Solo entonces estado de éxito en repo; **sin** parsear campos de respuesta desconocidos |
| T-e | 401/403/404/409/422/429 | Mensaje honesto; no marcar publicado |
| T-f | 503 | Mensaje servidor no disponible (mismo criterio que auth) |
| T-g | Red caída / timeout | `Resultado.Red` → mensaje de conexión/timeout |
| T-h | Sin sesión | 0 peticiones (o 401 local) según diseño del repo |
| T-i | Diagnóstico | Log sin token, sin cuerpo, sin email |
| T-j | Regresión | Suite completa `testDebugUnitTest` (baseline 75 + nuevas) |
| T-k | UI | No se simula éxito; revisión diff Paso 4 vs baseline (captura si hay device) |

**Comandos de verificación (cuando haya aprobación + implementación):**
```text
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:lintDebug
```
E2E real (pendiente infra): POST real solo con credenciales de prueba del propietario; hoy se espera **503** → no declarar integración real.

---

## 4. Comportamiento de UI previsto (Paso 4) — sin alterar geometría

| Estado | Comportamiento |
|---|---|
| Idle | Texto/CTA actuales del baseline |
| Loading | Spinner/deshabilitar Publicar **una** vez (flag anti-doble envío) |
| Éxito 2xx | Mensaje de publicación confirmada **por el servidor**; limpiar o marcar solo lo que el flujo productivo apruebe (decisión al implementar; no inventar “pedido #id”) |
| Error HTTP/red/503 | Mensaje honesto; **conservar** `CreateOrderUiState` (no reset) |
| Recomposición/rotación | No reenviar si ya hay petición en vuelo |

Textos de error nuevos → cotizar en plan §9 si se aprueban (solo mensajes de resultado, no rediseño).

---

## 5. Bloqueos

| Tipo | Detalle |
|---|---|
| **SDD** | Fase A y B sin revisor/fecha → **no implementar** |
| **Infra** | `POST /api/v1/orders` → **503** (sondeo 2026-11-25); GET listados → 401 sin token |
| **Contrato response** | No se lee body de éxito (OK con PDF: éxito=2xx) |
| **UI futura** | Rating y listados CAPEND → no conectar Home/Pedidos aún |
| **Diseños** | Sin mockups de seguimiento → no crear pantallas |

---

## 6. Siguiente tarea concreta (cuando se firmen A+B)

**T1.1** transporte + `crearPedido` + tests §3 (sin UI) → **T1.2** cablear Paso 4 con estados honestos → **T7.1** batería de cierre.  
Criterios de aceptación de T1.1: body literal, Bearer, 0 métodos CAPEND, suite verde, sin secretos en logs.
