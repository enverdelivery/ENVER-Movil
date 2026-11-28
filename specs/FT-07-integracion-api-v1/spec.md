# Especificación — FT-07 Integración de APIs V1 en la app Android

> Reglas de uso (AGENTS.md §3): la spec se escribe ANTES del plan. Estado inicia en Borrador. Nadie la aprueba a sí mismo.
> Fuentes de contrato consultadas (solo lectura): PDF `ENVER_Modulos_Endpoints_Movil_Backend_Actualizado_v3_FINAL.pdf` (2026-11-25, autoritativo para rutas/cuerpos publicados); `ENVER_Endpoints_CRUD_NoSQL.xlsx` (2026-10-28, catálogo **Propuesto** — NO aprobado, solo se usa para detectar divergencias); `ENVER_Descripcion_Backend.docx` (reglas de negocio, sin DTO Android); repo `enverdelivery/ENVER-Backend` (solo auth en código); OpenAPI/Swagger en vivo (503).

---

## 0. Datos de control

| Campo | Valor |
|---|---|
| Identificador | FT-07 |
| Título | Integración de APIs V1 (18 endpoints) en la app actual |
| Estado | **Aprobada (Fase A)** — decisión autorizada por el usuario de esta conversación, 2026-11-25 |
| Autor de la redacción | Agente OpenCode (inspección + redacción) |
| Versión | 1 |

---

## 1. Problema y contexto

- **Problema real**: la app consume auth real (`specs/APIs/AUTH-INTEGRATION-PLAN.md`) pero Home/Detalle/Crear pedido/Pedidos/Perfil siguen con datos demo (`SampleArticles.kt`, publicación local en `CreateOrderStep4Screen.kt`, `PedidosLocalState`) y sin rol activo accionable (`PerfilScreen.kt` modo estático).
- **Situación actual**: rama `feat/auth-api-integration` @ `fbffb09` sin commits nuevos de esta FT; 75 tests JVM verdes (XML `testDebugUnitTest`, 0 fallos); **sin dispositivo conectado** (`adb devices -l` vacío, 2026-11-25).
- **Por qué ahora**: existe contrato móvil v3 (PDF) con 18 endpoints nuevos; el alcance es integrarlos **solo donde el contrato request/response esté confirmado**, sin inventar campos ni fingir éxito.

## 2. Objetivo y resultados esperados

- **Objetivo medible**: integrar en la app los endpoints cuyo contrato esté confirmado; registrar como CAPEND/infra/aprobación los demás; entregar matriz de trazabilidad de 18 filas con evidencia de pruebas y sondeos reales.
- **Resultados esperados**:
  1. Spec/plan/tasks de FT-07 con aprobación humana por fase.
  2. Implementación solo de endpoints `implementable` (ver §4 matriz) con tests de contrato vía servidor local.
  3. UI conectada solo donde haya contrato suficiente; estados loading/empty/error honestos; sin datos ficticios nuevos.
  4. Matriz final de 18 endpoints con estados separados: implementable / bloqueado por contrato / bloqueado por infraestructura / pendiente de aprobación.
  5. Informe de cierre con comandos reales, sondeos `curl` y lista de contratos faltantes.
- **Cómo se sabrá que terminó**: el informe §entregables del prompt de la tarea está completo y Fase C del CHECKLIST resuelta con evidencia; ningún endpoint aparece como «integrado» solo por existir el método HTTP o por pasar mocks.

## 3. Usuarios y escenarios

- **Usuario principal**: estudiante UTTT con sesión JWT válida.
- **Escenario A (pedido real)**: login → Nuevo → pasos 1–4 → «Publicar en el campus» → `POST /api/v1/orders` con el cuerpo exacto del contrato → éxito = 2xx del servidor (no confirmación local simulada) → fallo = mensaje honesto.
- **Escenario B (calificación)**: solo si existe pedido **Completado** accesible y `POST …/rating` con `{score, comment}` → 2xx. Sin pedido accesible, la UI de rating no se muestra como disponible.
- **Escenario C (perfil/rol)**: mientras `GET/PATCH /users/me`, `PUT …/active-role` y `GET …/rescuer-status` estén CAPEND, Perfil conserva identidad de sesión y el indicador de modo **sin acción fingida**.

## 4. Requisitos funcionales

| ID | Requisito | Prioridad | Verificable por |
|---|---|---|---|
| R1 | Solo se implementan endpoints con contrato request (y response cuando la UI lo exija) suficientemente confirmado según la matriz de §4.1 | Alta | Matriz + diff + tests |
| R2 | `POST /api/v1/orders` usa **exactamente** `selectedCategory, orderTitle, specialInstructions, tarifa, deliveryTime, mediaId` (PDF v3); jamás `imageResId`/`photoPath` | Alta | Test de igualdad de cuerpo (patrón `AuthApiIntegrationTest`) |
| R3 | `POST /api/v1/orders/{id}/rating` usa **exactamente** `{"score":<int>,"comment":<str>}` | Alta | Test de igualdad de cuerpo |
| R4 | Petición autenticada = `Authorization: Bearer` vía `SessionManager.authorizationBearer()`; base HTTPS única `https://d3htt8nzgp6ksn.cloudfront.net` | Alta | Tests existentes + nuevos |
| R5 | Manejo de `401/403/404/409/422/429/5xx` con mensajes honestos; nunca convertir error de servidor en estado vacío | Alta | Tests mock de código HTTP |
| R6 | Estados UI: loading / success / empty / error en pantallas conectadas; sin éxito simulado | Alta | Tests + revisión de diff UI |
| R7 | Sin llamadas duplicadas por recomposición; sin actualizar UI destruida; sin perder estado del wizard por rotación/recomposición | Media | Tests de lógica + revisión |
| R8 | Cancelación **no** se implementa hasta contrato exacto del cuerpo (decisión humana: campo de motivo sin confirmar) | Alta | grep de `cancel` en prod == 0 rutas nuevas |
| R9 | `POST /users/me/rescuer-enrollment` permanece **deshabilitado** en UI (contrato: «Implementación en revisión») | Alta | UI + spec |
| R10 | Media: sin envío de bytes a API, sin `imageUrl` inventado, sin credenciales AWS en el cliente; `mediaId` solo si la respuesta de presign es válida y verificable | Alta | Tests + revisión |
| R11 | Quitar datos demo **solo** de pantallas realmente conectadas; fixtures de test se conservan | Media | grep + tests |
| R12 | Cero dependencias nuevas; cero cambios de Gradle/Kotlin/AGP/Compose | Alta | diff `build.gradle.kts` / `libs.versions.toml` vacío |
| R13 | Sin commit/push/pull/merge ni git destructivo en esta FT | Alta | `git status` sin commits nuevos |
| R14 | Tras cada bloque: `:app:testDebugUnitTest` + `:app:compileDebugKotlin`; al cierre `assembleDebug` + `lintDebug` | Alta | Salidas de gradle |

### 4.1 Matriz de trazabilidad de los 18 endpoints (estado de contrato al cierre de la inspección)

Leyenda de **estado de contrato** (columna primaria):
- **implementable** — request (y response si la UI lo exige) confirmados en PDF v3; listo para codificar **tras aprobación de fases**.
- **bloqueado por contrato** — `[CAPEND]`: falta o es ambiguo un campo/ruta/envoltorio; **no se codifica**.
- **bloqueado por infraestructura** — contrato usable pero la red/S3/AWS impide completar (aquí: 503 de confianza CloudFront y S3 sin desplegar).
- **pendiente de aprobación** — requiere decisión humana adicional (revisión del módulo u otro gate) además de la Fase A de este spec.

Nota global de infra (sondeo **2026-11-25 actualizado**): `GET /health` → 200; GET de rutas protegidas → **401** `authentication_failed` (el gateway enruta y exige auth); **POST** `/api/v1/orders`, `…/rating`, `…/cancel`, `…/accept` y `auth/login`/`auth/register` → **503** `temporarily_unavailable`. Eso bloquea la verificación E2E de mutaciones (incluidas #7/#17), no la escritura de código+mocks de los `implementable`. Los GET ya **no** devuelven 503 global (dato anterior obsoleto).

| # | Método | Ruta (PDF v3) | Módulo | Estado de contrato | Detalle / gap | UI afectada si se implementa |
|---|---|---|---|---|---|---|
| 1 | GET | `/api/v1/users/me` | Users | **bloqueado por contrato** | `[CAPEND]` campos de respuesta desconocidos (xlsx propone modelo `accounts` distinto; no es DTO Android) | Perfil |
| 2 | PATCH | `/api/v1/users/me` | Users | **bloqueado por contrato** | `[CAPEND]` cuerpo request desconocido (xlsx propuesta `name,phone,avatarId` **no aprobada**) | Perfil |
| 3 | PUT | `/api/v1/users/me/active-role` | Users | **bloqueado por contrato** | Narrativo: `activeRole` = modo UI Solicitante/Rescatista; **sin JSON exacto** (clave/valores tipados) | Perfil (modificador de modo) |
| 4 | GET | `/api/v1/users/me/rescuer-status` | Users | **bloqueado por contrato** | `[CAPEND]` campos de respuesta | Perfil / badge Rescatista |
| 5 | GET | `/api/v1/orders` | Orders | **bloqueado por contrato** | `OrderItem` **sí** documentado; **envoltorio** (array crudo vs paginado) sin confirmar (xlsx: paginado, propuesta) | Home feed |
| 6 | GET | `/api/v1/orders/{id}` | Orders | **bloqueado por contrato** | Mismo gap de envoltorio/shape de detalle | Detalle |
| 7 | POST | `/api/v1/orders` | Orders | **implementable** | Cuerpo exacto en PDF v3; éxito = 2xx (response body no requerido para mapeo) | Paso 4 Crear pedido |
| 8 | GET | `/api/v1/orders/mine` | Orders | **bloqueado por contrato** | `[CAPEND]` envoltorio | Pedidos (HISTORIAL) |
| 9 | POST | `/api/v1/orders/{id}/cancel` | Orders | **bloqueado por contrato** | Ruta sí; **cuerpo (motivo) sin confirmar** — decisión humana explícita de no especular | Pedidos/Detalle |
| 10 | GET | `/api/v1/orders/assigned-to-me` | Delivery | **bloqueado por contrato** | `[CAPEND]` envoltorio | UI Repartidor (Etapa 3) |
| 11 | POST | `/api/v1/orders/{id}/accept` | Delivery | **bloqueado por contrato** | Ruta sí; ¿body vacío? sin confirmar; elegibilidad condición del servidor | UI Repartidor |
| 12 | POST | `/api/v1/orders/{id}/start-delivery` | Delivery | **bloqueado por contrato** | Igual que #11 | UI Repartidor |
| 13 | POST | `/api/v1/orders/{id}/arrive` | Delivery | **bloqueado por contrato** | Igual que #11 | UI Repartidor |
| 14 | POST | `/api/v1/orders/{id}/request-completion` | Delivery | **bloqueado por contrato** | Igual que #11 | UI Repartidor |
| 15 | POST | `/api/v1/orders/{id}/confirm-completion` | Delivery | **bloqueado por contrato** | Igual que #11 | UI Repartidor |
| 16 | POST | `/api/v1/media/presign` | Media | **bloqueado por contrato** (+ **bloqueado por infraestructura** para upload real) | `[CAPEND]` response (mediaId/URL/campos); S3 privado sin desplegar (PDF etapas 1–5) | foto del wizard |
| 17 | POST | `/api/v1/orders/{id}/rating` | Ratings | **implementable** | Cuerpo exacto `{score,comment}` en PDF v3; éxito = 2xx | UI rating **solo** si hay pedido Completado accesible (hoy no lo hay → sin gancho UI hasta #5/#8) |
| 18 | POST | `/api/v1/users/me/rescuer-enrollment` | Enrollment | **pendiente de aprobación** | PDF: «Implementación en revisión»; incorporación **deshabilitada** hasta cerrar revisión; body/response `[CAPEND]` | Perfil (acción deshabilitada honesta) |

**Resumen (partición primaria exclusiva, suma 18)**: `implementable` = **2** (#7, #17) · `bloqueado por contrato` = **15** (#1–#6, #8–#16; #16 además tiene dimensión infra para upload) · `pendiente de aprobación` = **1** (#18). Dimensión transversal: verificación real de los 18 bloqueada hoy por 503 en POST (GET ya responde 401).

**Contratos faltantes exactos** (para exigir al propietario/back):
1. Envoltorio de `GET /orders`, `/orders/{id}`, `/orders/mine`, `/orders/assigned-to-me` (¿`OrderItem[]` crudo? ¿ `{items|data|orders|page…}` ?).
2. Cuerpo JSON de `PATCH /users/me` y `GET /users/me` / `rescuer-status` / `active-role` (claves y valores).
3. Cuerpo de `POST /orders/{id}/cancel` (nombre del campo de motivo y si es obligatorio).
4. ¿Body vacío o requerido en las 5 transiciones de delivery + códigos de éxito esperados.
5. Response de `POST /media/presign` (campos de autorización de carga).
6. Response de `POST /orders` y `POST …/rating` si la UI necesita leer el recurso creado (hoy no es obligatorio).
7. Cierre de revisión del módulo 010 (`rescuer-enrollment`).

**Divergencias xlsx (propuesta, NO usar para implementar)**: rating `stars`/ruta `ratings` vs PDF `score`/`rating`; cancel `reasonCode,note` vs PDF sin campo; media `upload-intents` vs `presign`; create `description,category,…` vs PDF `selectedCategory,…`; couriers vs active-role/rescuer-status.

### Reglas de negocio especiales (texto de contrato)

- `activeRole` ≠ elegibilidad Rescatista (PDF).
- Flujo delivery: Publicado → Aceptado → En camino → Llegué → Esperando confirmación → Completado.
- Token `expiresIn=900`; sin refresh inventado (auth ya implementado).
- Prohibido enviar `imageResId`/`photoPath` al backend.

## 5. Requisitos no funcionales

- **Rendimiento**: una petición por acción de usuario; sin polling agresivo en este slice.
- **Seguridad/privacidad**: sin tokens/PII en logs (extender diagnóstico estilo `AuthApi`: solo op/etapa/http/duración); sin secretos AWS en el cliente; sin `local.properties` leído para claves nuevas.
- **Compatibilidad**: Kotlin 2.2.10 / AGP 9.2.1 / Compose BOM 2026.02.01 / maps-compose 6.12.2 — **sin actualizar**.
- **Textos visibles nuevos**: solo mensajes de error/loading/empty exigidos por R6; cotizados en plan §9 si hay UI.

## 6. Criterios de aceptación observables

1. Dado un diff de FT-07, cuando se revise la matriz, entonces cada uno de los 18 endpoints tiene **un** estado de §4.1 y ningún `implementable` aparece sin test de cuerpo/estados.
2. Dado `POST /orders` en tests, cuando se capture el body, entonces es literalmente el del PDF (incluye `mediaId`, sin `photoPath`).
3. Dado `POST …/rating` en tests, entonces body = `{"score":…,"comment":…}` exacto.
4. Dado que un endpoint está `bloqueado por contrato`, cuando se haga grep en producción, entonces **no** existe método de red nuevo para esa ruta (o existe solo como TODO sin UI — preferible: no existe).
5. Dado `rescuer-enrollment`, cuando se revise UI, entonces no hay botón activo que lo invoque.
6. Dado el cierre, cuando se ejecute la batería de gradle, entonces hay salida real archivada en el informe (o bloqueo declarado con comando pendiente).
7. Dado el backend real, cuando se sondee, entonces el informe cita códigos `503`/`200` reales sin afirmar E2E OK.

## 7. Comportamiento actual que debe conservarse (preservación)

- Baseline: `docs/ENVER_UI_BASELINE.md` — hex, dp/sp, textos, navegación, back, `MainScaffold` único, wizard de 4 pasos, colores del tema.
- Auth: no tocar lógica de registro/login/logout salvo reutilizar `SessionManager`/`AuthGraph` de forma aditiva.
- `CreateOrderUiState` y flujo de pasos: conservar campos locales; la publicación real **sustituye** solo el «éxito local» del Paso 4 cuando R2 aplique.
- `PedidosLocalState.limpiar()` en logout: conservar.
- Sin cambio de `startDestination` (WELCOME) en este slice.

## 8. Casos límite y errores

| Caso | Comportamiento esperado | Estado actual hoy |
|---|---|---|
| 503 / red caída | Mensaje de servidor no disponible / conexión; no vaciar listas como si fueran 0 pedidos | Auth ya lo maneja; Orders nuevos deben igualar |
| 401 token | Sesión inválida → comportamiento coherente con `SessionManager` (sin inventar refresh) | Auth: limpia si expiró |
| 404/409/422 en rate/cancel | Mensaje del servidor o genérico honesto | N/A (cancel CAPEND) |
| Sin conexión al publicar | Error visible; no marcar pedido como publicado | Paso 4 hoy es local |
| Respuesta 2xx con body inesperado | Éxito HTTP; si la UI necesitaba campos y faltan → estado de datos incompleto honesto, no inventar | N/A |
| Rotación / recomposición | No reenviar la misma mutación dos veces (flag/idempotencia en UI) | Por implementar con cuidado en T-orders |

## 9. Seguridad y privacidad

- Datos sensibles: JWT (ya cifrado), datos de pedido, eventual `mediaId`.
- Permisos Android: **ninguno nuevo** (INTERNET ya existe).
- Logs: extender patrón sin cuerpos ni tokens; prueba de ausencia de secretos como en `diagnostico_no_contiene_datos_sensibles`.

## 10. Exclusiones explícitas (fuera de alcance)

- Implementar los 14 endpoints `bloqueado por contrato` con campos supuestos.
- Cancelación especulativa; enrollment activo; subida real a S3; `imageUrl` remota.
- Refresco de token, recuperación de contraseña, eliminación de cuenta.
- Cambios de Gradle/permisos/manifest/Google Maps/nueva navegación de rutas.
- Commits/push/PR; cambios en backend o AWS.
- Rediseño visual; nuevas capas DI/ViewModel/Repositorio «por arquitectura» más allá de lo necesario para R1–R7.
- Borrado de `SampleArticles` si Home **no** queda conectado (queda como deuda hasta contrato de feed).

**Protegidos (NO tocar en este slice)**: `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, tema `ui/theme/*` salvo reutilización, `KeystoreTokenStorage`/`SessionManager` (solo lectura de API pública), pantallas de auth, `NavRoutes`/`NavigationActions` salvo necesidad demostrada en plan aprobado, recursos drawable/strings salvo textos de error nuevos listados en plan.

## 11. Riesgos y dependencias

| Riesgo / dependencia | Impacto | Mitigación / condición |
|---|---|---|
| 503 CloudFront en todo salvo health | Sin E2E real | Sondeos documentados; no afirmar integración real |
| Contrato incompleto | Mapeo inventado (prohibido) | Matriz CAPEND; no codificar |
| Sustituir demo en Home sin feed | UI vacía confusa | Solo conectar cuando #5 sea implementable |
| Tocar `CreateOrderUiState` | Regresión wizard | Cambios aditivos mínimos; tests existentes |
| Flakiness FS en rutas deep | Edición difícil | Copia temp (workaround ya probado) |

## 12. Decisiones pendientes

| # | Decisión | Quién la aprueba | Condición |
|---|---|---|---|
| D1 | Aprobar esta spec (Fase A) con alcance «solo contract-confirmed» | Humano | CHECKLIST Fase A |
| D2 | Aprobar plan y tasks (Fases B) | Humano | Tras D1 |
| D3 | Confirmar contratos faltantes §4.1 (o mantener CAPEND) | Humano/proprietario backend | Antes de cada bloque bloqueado |
| D4 | Mantener enrollment deshabilitado hasta cierre de revisión 010 | Humano | Ya reflejado en R9 |
| D5 | Si #5/#8 se desbloquean, orden de sustitución de `SampleArticles`/`PedidosLocalState` | Humano | En plan de ese bloque |

## 13. Plan de pruebas (alto nivel)

- Unitarias/mock-server JVM: patrón `AuthApiIntegrationTest` (`com.sun.net.httpserver`), aserciones de **bytes de request**, códigos de status, ausencia de secretos en diagnóstico.
- Compilación: `.\gradlew.bat :app:compileDebugKotlin`, `:app:testDebugUnitTest`, al cierre `:app:assembleDebug` y `:app:lintDebug`.
- Real (solo sondeo sin mutaciones): `curl` GET `/health` y rutas sin token → códigos citados en informe.
- Instrumentadas: solo si se decide en tasks y hay dispositivo; **sin** crear/cancelar/accept reales automatizados.

## 14. Aprobación humana (OBLIGATORIO; no editar sin revisor)

| Campo | Valor |
|---|---|
| Estado de Aprobación | **Aprobada (Fase A)** |
| Revisor humano | Decisión autorizada por el usuario de esta conversación (sin nombre inventado ni firma manuscrita) |
| Fecha de aceptación expresa | 2026-11-25 |
| CHECKLIST_PR **Fase A resuelta** (1.1, 4.3-A y 5.2-A marcados ✅ con evidencia; B/C ◻ Reservado) | 1.1 ✅ · 4.3-A ✅ · 5.2-A ✅ · B/C ◻ Reservado |
| Sin conflicto con la constitución | Sí — alcance solo contract-confirmed; preservación visual declarada; sin permisos nuevos; sin dependencias; SDD por fases |
