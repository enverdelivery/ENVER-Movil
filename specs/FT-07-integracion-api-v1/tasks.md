# Tareas — FT-07 Integración de APIs V1 en la app Android

> Se elabora DESPUÉS de un plan aprobado. Cada tarea es pequeña, ordenada y verificable. Una tarea NO autoriza cambios en archivos protegidos (si los requisitos la empujan ahí, se detiene y se repite la revisión del plan).
> **Estado: Aprobado (Fase B)** — Fase A (spec) y Fase B (plan+tasks) aprobadas 2026-11-25. Ejecutar UNA tarea a la vez con su evidencia.

## 0. Datos de control

| Campo | Valor |
|---|---|
| Plan aprobado (v/ruta) | `specs/FT-07-integracion-api-v1/plan.md` — **Aprobado (Fase B)** 2026-11-25 |
| Estado | **Aprobado (Fase B)** — decisión autorizada por el usuario de esta conversación |
| Nº de tareas | 10 (T0.1–T8.1: inspección · transporte/Paso4 · CAPEND · enrollment · sondeo · fixtures · bloqueados · verificación · docs) |
| Alcance de T1.1 en esta ejecución | **Solo transporte + `POST /orders` (#7)**; `POST …/rating` (#17) **preparado para fase posterior** — no se implementa método de rating hasta autorización explícita (instrucción del usuario 2026-11-25) |

## 1. Tareas

### T0.1 — (EJECUTADA) Inventario de contratos y matriz de 18 endpoints

| Campo | Contenido |
|---|---|
| Objetivo | Extraer PDF v3, contrastar xlsx/docx/backend/OpenAPI y producir matriz §4.1 del spec |
| Requisitos | R1 |
| Dependencias | — |
| Archivos permitidos | `specs/FT-07-integracion-api-v1/spec.md` (matriz) |
| Pasos | 1. Extraer PDF (Word COM). 2. Sondear API real. 3. Revisar repo backend y xlsx. 4. Clasificar 18 filas. |
| Criterios | Matriz con 4 estados; contratos faltantes enumerados |
| Verificación | Lectura de spec §4.1; `curl` health=200/orders=503 |
| Evidencia | Salidas de extracción/sondeo en sesión; spec escrito |
| Condición | Matriz presente y sin endpoints «integrados» sin contrato |

### T1.1 — Transporte autenticado V1 (POST #7; #17 preparado) + tests de cuerpo

| Campo | Contenido |
|---|---|
| Objetivo | Permitir `POST /api/v1/orders` con Bearer y tests de contrato; **sin** método de rating en esta ejecución |
| Requisitos | R2, R4, R5, R12, R14 (R3 queda para tarea de rating posterior) |
| Dependencias | Fase A+B aprobadas; T0.1 |
| Archivos permitidos | `data/remote/AuthApi.kt` **o** `data/remote/EnverApiV1.kt` (nuevo); `data/json/JsonLite.kt` (mínimo); `data/AuthGraph.kt`; `app/src/test/java/.../EnverApiV1IntegrationTest.kt` |
| Pasos | 1. Verbos HTTP con Bearer sin romper auth. 2. Método `crearPedido` con path/cuerpo PDF (#7). 3. Tests mock: igualdad de body, Bearer, 401/409/422/429/503, diagnóstico sin secretos. 4. No crear métodos para rutas CAPEND ni para #17 en esta ejecución. |
| Criterios | Suite verde; body literal #7; cero métodos para #1–#6, #8–#16, #17, #18 |
| Verificación | `.\gradlew.bat :app:testDebugUnitTest` + `:app:compileDebugKotlin` |
| Evidencia | XML de tests + salida gradle |
| Condición | [x] en §2 solo con esas salidas |

### T1.2 — Publicación real en Paso 4 (solo si T1.1 verde)

| Campo | Contenido |
|---|---|
| Objetivo | Sustituir éxito local del botón Publicar por llamada real + estados loading/error/ok |
| Requisitos | R2, R5, R6, R7, R11 (parcial) |
| Dependencias | T1.1 |
| Archivos permitidos | `CreateOrderStep4Screen.kt`; opcional delgado repo ya creado en T1.1; baseline si hay textos nuevos |
| Pasos | 1. Inyectar callback de publicación. 2. Mapear 2xx/errores con mensajes honestos. 3. No resetear `CreateOrderUiState` en fallo. 4. Evitar doble envío. 5. Quitar rama de éxito simulado local. |
| Criterios | Diff conserva geometría/hex/textos de layout del baseline; solo estados del resultado cambian |
| Verificación | `:app:assembleDebug` + revisión diff vs baseline + tests existentes |
| Evidencia | Diff + (captura dispositivo si procede o revisión estática declarada) |
| Condición | [x] con evidencia de preservación |

### T2.1 — Bloqueados por contrato: registro sin código de red (documentación)

| Campo | Contenido |
|---|---|
| Objetivo | Confirmar en greps que no existen llamadas a rutas CAPEND; mantener spec al día si cambia un contrato |
| Requisitos | R1, R8, R9 |
| Dependencias | T0.1 |
| Archivos permitidos | `specs/FT-07-integracion-api-v1/spec.md` (actualizaciones de matriz) |
| Pasos | 1. grep rutas `users/me`, `cancel`, `assigned-to-me`, `presign`, `rescuer-enrollment`, `start-delivery`, etc. en `src/main` == 0. 2. Si el propietario aporta contrato, **no** se implementa aquí: se abre tarea nueva tras revisión de plan. |
| Criterios | grep = 0; matriz refleja el estado real |
| Verificación | Salida de grep |
| Evidencia | Comando + resultado |
| Condición | [x] |

### T3.1 — Enrollment deshabilitado (UI honesta solo si se toca Perfil)

| Campo | Contenido |
|---|---|
| Objetivo | Si y solo si se decide mostrar el punto de enrollment, dejarlo **no accionable** (sin red) |
| Requisitos | R9 |
| Dependencias | Decisión D4 |
| Archivos permitidos | `PerfilScreen.kt` (solo si el plan de bloque lo aprueba) |
| Pasos | Preferible **no** tocar Perfil en FT-07 (evita riesgo visual). Si se aprueba añadir etiqueta «Próximamente», usar `ValoresPerfil.PROXIMAMENTE` existente sin nuevo endpoint. |
| Criterios | Ninguna invocación de `rescuer-enrollment` en producción |
| Verificación | grep `rescuer-enrollment` en `src/main` == 0 |
| Evidencia | grep |
| Condición | [x] |

### T4.1 — Sondeo real y evidencia de infra (sin mutaciones)

| Campo | Contenido |
|---|---|
| Objetivo | Dejar citado en el informe el estado 503/200 real de la API al cierre |
| Requisitos | R14 |
| Dependencias | — (puede correr con T0) |
| Archivos permitidos | solo informe/cierre (`Memoria.md` al cierre) |
| Pasos | `curl` GET `/health`, `/api/v1/orders`, `/api/v1/users/me` sin token. |
| Criterios | Códigos citados; no se afirma E2E |
| Verificación | Salida curl |
| Evidencia | Tabla en informe final |
| Condición | [x] |

### T5.1 — Preparación de fixtures de prueba (sin production)

| Campo | Contenido |
|---|---|
| Objetivo | Preparar en el test de T1.1 los payloads de error estándar (problem+json vs mensaje) sin inventar campos de éxito |
| Requisitos | R5 |
| Dependencias | T1.1 |
| Archivos permitidos | solo `app/src/test/...` |
| Pasos | Cubrir 401/403/404/409/422/429/503 con body genérico de error legible por el mapeador existente (`message`/`error`/`detail` ya usados en auth). |
| Criterios | Sin aserción de campos de éxito inexistentes |
| Verificación | `:app:testDebugUnitTest` |
| Evidencia | XML |
| Condición | [x] |

### T6.1 — (NO IMPLEMENTAR) Cancelación, delivery, feed, perfil, media, enrollment

| Campo | Contenido |
|---|---|
| Objetivo | Mantener bloqueado hasta D3/contratos |
| Requisitos | R1, R8, R9, R10 |
| Dependencias | Contratos faltantes spec §4.1 |
| Archivos permitidos | ninguno de producción |
| Pasos | Esperar; al recibir contrato → repetir spec/plan/tasks por bloque |
| Criterios | 0 métodos de red para esas rutas |
| Verificación | grep |
| Evidencia | grep en cierre |
| Condición | Se cierra solo cuando el endpoint sale de CAPEND con aprobación |

### T7.1 — Verificación global del slice

| Campo | Contenido |
|---|---|
| Objetivo | Batería completa de cierre |
| Requisitos | R14 |
| Dependencias | T1.x completas |
| Archivos permitidos | docs de cierre |
| Pasos | testDebugUnitTest, compileDebugKotlin, assembleDebug, lintDebug, git status, greps de seguridad |
| Criterios | 0 errores lint nuevos; suite verde; sin secretos |
| Verificación | comandos reales |
| Evidencia | Salidas |
| Condición | Informe 8 entregables del prompt |

### T8.1 — Documentación de cierre

| Campo | Contenido |
|---|---|
| Objetivo | CHANGELOG, Memoria, UI baseline si aplica, specs/APIs si crece el contrato |
| Requisitos | R1–R14 + constitución §A.12 |
| Dependencias | T7.1 |
| Archivos permitidos | `docs/CHANGELOG.md`, `Memoria.md`, `docs/ENVER_UI_BASELINE.md`, `specs/APIs/*` |
| Pasos | Registrar estado, decisiones, deuda, comandos ejecutados/no ejecutados |
| Criterios | Nada declarado «aprobado» sin ejecución |
| Verificación | lectura |
| Evidencia | diffs de docs |
| Condición | [x] |

## 2. Registro de ejecución (marcar [x] SOLO con evidencia enlazada)

| Tarea | Estado | Verificación ejecutada | Evidencia | Fecha |
|---|---|---|---|---|
| T0.1 | [x] | sí (extracción PDF + curl + greps repo) | spec §4.1; curl health=200/orders=503 | 2026-11-25 |
| T1.1 | [x] | sí (`compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`) | 88 tests / 0 fallos (13 nuevos `EnverApiV1IntegrationTest`); lint 0 errores / 28 warnings + 1 hint; body literal PDF; greps CAPEND=0; sin rating/#17 | 2026-11-25 |
| T1.2 | [ ] | no | | |
| T2.1 | [x] | sí (greps de cierre en T1.1) | `api/v1/(cancel|users|presign|rescuer|assigned|start-delivery|arrive|accept)` en `src/main` = 0; `EnverApiV1` solo expone `crearPedido` (test反射) | 2026-11-25 |
| T3.1 | [x] | sí (sin tocar Perfil; grep) | `rescuer-enrollment` en `src/main` = 0 | 2026-11-25 |
| T4.1 | [x] | sí (sondeo 2026-11-25) | health=200; GET protegidos=401; POST orders/rating=503 | 2026-11-25 |
| T5.1 | [x] | sí (incluido en tests T1.1) | 401/409/422/429/503 + red en `EnverApiV1IntegrationTest` | 2026-11-25 |
| T6.1 | [x] | sí (se mantiene bloqueada por diseño) | greps CAPEND=0 en producción | 2026-11-25 |
| T7.1 | [ ] | parcial (batería T1.1 verde; cierre completo al final del slice) | compile+test+assemble+lint OK 2026-11-25 | 2026-11-25 |
| T8.1 | [ ] | no | | |

## 3. Cuota de revisión humana

Cualquier cambio de alcance, de archivos autorizados o de un requisito → repetir la revisión del plan; no se reparametriza sobre la marcha. Desbloquear un endpoint CAPEND exige spec/plan/tasks actualizados (o slice nuevo) con aprobación.
