# Plan técnico — FT-07 Integración de APIs V1 en la app Android

> Se elabora DESPUÉS de un spec con Aprobación firmada y ANTES de tasks. Solo lectura de código y arquitectura: este documento propone, no implementa. Si el plan requiere tocar archivos protegidos no contemplados, se detiene y se pide revisión de spec.
> **Estado: Aprobado (Fase B)** — autoriza implementación por fases de tasks (Fase A previa aprobada).

## 0. Datos de control

| Campo | Valor |
|---|---|
| Especificación aprobada (v/ruta) | `specs/FT-07-integracion-api-v1/spec.md` — **Aprobada (Fase A)** 2026-11-25 |
| Estado del plan | **Aprobado (Fase B)** — decisión autorizada por el usuario de esta conversación, 2026-11-25 |
| Autor | Agente OpenCode |

## 1. Arquitectura actual relevante

- **Transporte/auth**: `data/remote/AuthApi.kt` (HttpURLConnection, solo POST, `Resultado.Ok/Http/Red`, diagnóstico sin secretos, `require https` en prod); `data/session/SessionManager.kt` (`authorizationBearer()`); `data/json/JsonLite.kt` (body pares string, `stringField`/`intField`); composición `data/AuthGraph.kt` (singleton, sin framework DI).
- **Modelos UI**: `OrderItem` en `ui/screens/home/HomeScreen.kt:39`; `CreateOrderUiState` en `CreateOrderFlowScreen.kt:78`; `PedidosLocalState` (demo en memoria); `SampleArticles` (demo feed/detalle); `ValoresPerfil`/`UsuarioUi` en `ui/screens/usuario/UsuarioUi.kt`.
- **Pantallas**: `HomeScreen` (feed demo), `ArticleDetailScreen` (byId demo), `CreateOrderStep4` (publicación local honesta), `PedidosScreen` (`PedidosLocalState`), `PerfilScreen` (modo estático `Surface`).
- **Navegación**: `MainScaffold` con secciones INICIO/NUEVO/PEDIDOS/PERFIL y `CreateOrderUiState` hoisted; sin rutas nuevas requeridas para el alcance implementable de la spec.
- **Convención a conservar**: pantallas con callbacks; tema centralizado; `EnverImage`; header/barra únicos; constitución §B.
- **Zona delicada**: `CreateOrderUiState`, `MainScaffold`, publicación del Paso 4, cero cambios de auth salvo reutilización aditiva.

## 2. Diseño mínimo propuesto

- **Sí cambia (tras aprobación)**:
  - `AuthApi` (o clase hermana `EnverApiV1` en el mismo paquete `data/remote`): verbos `get/put/patch/post` genéricos con Bearer reutilizando la misma máquina `Resultado` y diagnóstico. Preferencia: **extraer** lo compartido sin romper los 27 tests de auth existentes (métodos auth intactos).
  - `JsonLite`: añadir solo lo mínimo para #7/#17 si hace falta (p. ej. `boolField` **no** requerido aún; para rating `score` numérico → extensión puntual `numberField` o body con enteros documentados). **No** parser de arrays hasta que el envoltorio de listados esté confirmado.
  - Repositorios delgados (sin DI framework): `OrdersApi`/`RatingApi` o un único `EnverApiV1` con métodos por ruta del PDF; mapeo de errores al estilo `AuthRepositoryApi`.
  - Composición: ampliar `AuthGraph` **o** añadir `ApiV1Graph` aditivo (decisión en fase de implementación de la tarea T-transporte; misma filosofía singleton).
  - UI solo en puntos de la spec: Paso 4 publica real (`onPublicar` → repo → estados); rating únicamente si hay gancho de pedido Completado (hoy **no** hay → sin UI de rating activa en este slice salvo que se desbloquee listado).
- **Inserta sin reescribir**: se tocan callbacks existentes; no se mueven composables de sitio; no se duplica header/bottom bar.
- **NO cambia**: auth, manifest, build, tema, navegación de rutas, `SampleArticles` si Home no se conecta, `PedidosLocalState` si `GET /mine` sigue CAPEND, enrollment (deshabilitado), cancel (no existe), delivery UI (todo CAPEND), media upload.

## 3. Archivos que podrían cambiar

| Archivo | Tipo de cambio | Por qué | Riesgo |
|---|---|---|---|
| `app/src/main/java/com\uttt.enverdelivery\app\data\remote\AuthApi.kt` | modificar (aditivo) | verbos GET/PUT/PATCH + Bearer compartido | Medio (regresión auth) |
| `.../data/remote/EnverApiV1.kt` | crear (si se separa) | métodos #7/#17 y paths futuros | Bajo |
| `.../data/json/JsonLite.kt` | modificar mínimo | body/score numérico si aplica | Bajo |
| `.../data/AuthGraph.kt` | modificar aditivo | exponer instancia API V1 | Bajo |
| `.../data/orders/OrdersRepository.kt` (o equivalente) | crear | POST /orders + mapeo error | Bajo |
| `.../data/rating/RatingRepository.kt` (o en uno solo) | crear | POST rating | Bajo |
| `.../ui/screens/createorder/CreateOrderStep4Screen.kt` | modificar | publicación real + estados | **Alto** (UI baseline) |
| `.../ui/screens/home/HomeScreen.kt` | solo si #5 se desbloquea | feed real | Alto |
| `.../ui/screens/pedidos/PedidosScreen.kt` | solo si #8 | /mine | Alto |
| `app/src/test/java/.../EnverApiV1IntegrationTest.kt` | crear | tests contrato #7/#17 + status | Bajo |
| `docs/CHANGELOG.md`, `Memoria.md`, `docs/ENVER_UI_BASELINE.md` (si textos) | modificar | cierre documental | Bajo |
| `specs/FT-07-integracion-api-v1/*` | crear/modificar | SDD | Bajo |

## 4. Archivos protegidos (prohibidos en este slice)

- `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `local.properties`
- `data/session/*` (Keystore, SessionManager) — solo uso de API pública
- `ui/theme/*`, `NavigationActions`/`NavRoutes` salvo aprobación expresa
- Pantallas auth (`LoginScreen`, `RegisterScreen`, `WelcomeSuccessScreen`)
- Cualquier archivo fuera de la lista §3 sin repetir revisión de plan

## 5. Flujo de datos y estados afectados

- **Estado**: no se introduce ViewModel (constitución §A.6). Estados de carga/éxito/error en `remember`/`mutableStateOf` locales al composable o en repositorio simple con callback/`Result` — decisión: patrón actual del wizard (sin nueva capa).
- **Paso 4**: `mensajePublicacion` local → sustituir por tri-estado (idle/loading/ok/error) al disparar `POST /orders`. **Conservar** campos del `CreateOrderUiState` sin reset al fallar.
- **Quién posee**: igual que hoy (`MainScaffold` hoist de `CreateOrderUiState`).
- **Rating**: sin flujo UI en este slice mientras no exista pedido Completado accesible (spec §4.1 #17).

## 6. Compatibilidad y migraciones

- Sin cambios de versión de stack (Kotlin 2.2.10, AGP 9.2.1, Compose BOM 2026.02.01, maps-compose 6.12.2 verificados en `gradle/libs.versions.toml`).
- Sin migración de datos locales.
- `OrderItem`: si más adelante se acepta `mediaId`, será campo **opcional** aditivo al modelo — **no** en este slice salvo que el plan de un bloque desbloqueado lo incluya con spec actualizada.

## 7. Riesgos y mitigaciones

| Riesgo | Afecta | Mitigación |
|---|---|---|
| Romper tests auth al tocar `AuthApi` | auth | Extraer sin cambiar firmas; correr suite completa |
| Éxito local residual en Paso 4 | honestidad | Reemplazar rama de éxito simulado; greps |
| UI baseline en Paso 4 | visual | Solo textos/estados de error nuevos; captura o diff declarado |
| Inventario de CAPEND erosionado | spec | Matriz §4.1 como gate de cada tarea |
| 503 al probar en dispositivo | E2E | Sondeo documentado; no bloquear mocks |

## 8. Estrategia de pruebas

- **Unitarias/mock**: extender patrón `AuthApiIntegrationTest` (HttpServer JDK): body literal #7/#17, Bearer, 401/409/422/429/503, sin token → 0 peticiones si aplica, diagnóstico sin secretos.
- **Regresión**: `:app:testDebugUnitTest` completo (baseline 75+).
- **Sin dispositivo obligatorio**: `compileDebugKotlin`, `assembleDebug`, `lintDebug`.
- **Instrumentadas**: opcionales en tasks; **prohibido** mutar pedidos reales en automatización.

## 9. Comprobaciones de preservación visual

- Pantalla principal afectada si hay implementación: **Paso 4** (`CreateOrderStep4Screen`) — congelar colores/textos de layout; solo cambia el resultado del botón Publicar (estados de red).
- Evidencia: diff + revisión 1:1 vs `docs/ENVER_UI_BASELINE.md`; capturas en `AUWK4HAMINSGKVS8` si el flujo es manualmente observable (o declaración de revisión estática).
- Home/Pedidos/Perfil: **sin cambios visibles** mientras sus endpoints estén CAPEND.

## 10. Plan de reversión

- Sin commits aún: reversión = descartar ediciones de los archivos §3 (copia de seguridad previa de esos N archivos al iniciar implementación).
- Criterio de rollback: fallo de suite auth, `lint` con errores nuevos, o desviación de baseline no aprobada.

## 11. Condiciones para iniciar la implementación (DoD del plan)

- [x] Spec con Aprobación Fase A (4 campos + CHECKLIST 1.1, 4.3-A, 5.2-A) — 2026-11-25.
- [x] Este plan revisado y APROBADO (fecha+revisor en §0) + Fase B CHECKLIST — 2026-11-25.
- [x] `tasks.md` aprobado con límites por tarea — 2026-11-25 (re-verificado; T1.1 acotado a crearPedido en esta ejecución según autorización).
- [x] D3 de spec: CAPEND se mantiene o se aportan contratos; **no** se implementa nada bloqueado.
- [x] 10.1 dependencias: **ninguna** (➖ justificado); 10.2 stack citado arriba.
