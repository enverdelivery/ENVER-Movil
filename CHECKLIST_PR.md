# CHECKLIST_PR — Gate de revisión por fases para cambios en ENVER

> Obligatorio por constitución (§A.3, §A.14): cada fase (especificación, planificación, implementación) entra en Aprobación cuando los ítems **obligatorios de esa fase** están resueltos según el mapa de §0. Los ítems de fases futuras NO bloquean la fase actual.
> Marca por ítem:
> - ✅ **Aprobado** — resuelto con evidencia (requiere revisión; nadie se autoaprueba).
> - ➖ **No aplica** — con justificación breve escrita junto al ítem.
> - ⏳ **Pendiente** — bloquea la firma de la fase a la que pertenece el ítem.
> - ◻ **Reservado** — ítem de una fase futura; todavía no debe evaluarse. No bloquea la fase en curso y NO es pendiente.
>
> Reglas del marcaje:
> 1. Un ítem solo bloquea la aprobación de la fase a la que pertenece (mapa §0).
> 2. Los ítems de fases futuras quedan ◻ Reservado y no impiden aprobar la fase actual.
> 3. Un ítem no aplicable se marca ➖ con su porqué (no se borra ni se deja en blanco).
> 4. Al firmar una fase, sus ítems obligatorios no pueden quedar ⏳.
> 5. Prohibido convertir un ⏳ en ✅ sin evidencia nueva y revisión humana (no existe auto-aprobación).
> 6. Las verificaciones de fases futuras se conservan: no se eliminan para "limpiar" una fase.
> 7. Cada comprobación conserva su columna de evidencia; sin evidencia no hay ✅.

## 0. Mapa de fases: qué apartados aplican a cada aprobación

| Fase | Qué aprueba | Ítems obligatorios de esta fase (todos los demás quedan ◻ Reservado o ➖ según corresponda) |
|---|---|---|
| **A — Especificación** | `specs/<slug>/spec.md` pasa de Borrador a Aprobada (verificable leyendo la spec; no exige build ni diff) | 1.1 · 4.3-(A) · 5.2-(A) |
| **B — Planificación** | plan.md (y, re-verificado, tasks.md) aprobados | 1.2 · 2.1 · 3.2 · 10.1 · 10.2 |
| **C — Implementación y revisión** | Slice implementado y revisado; cierre con evidencia | 1.3 · 2.2 · 2.3 · 3.1 · 3.3 · 4.1 · 4.2 · 4.3-(C) · 5.1 · 5.3 · 6.1 · 6.2 · 7.1 · 7.2 · 7.3 · 8.1 · 8.2 · 9.1 · 9.2 · 11.1 · 11.2 |

Notas de aplicación:
- 4.3 es **doble**: en A se comprueba que la spec DECLARA los cambios de comportamiento visible; en C, que lo implementado COINCIDE con lo aprobado y nada visible cambió sin spec.
- 5.2 es **doble**: en A, la spec declara los permisos (si los hay); en C, el diff y el manifest confirman que los permisos coinciden (el ítem 5.2 se evalúa en A y de nuevo en C).
- 2.1 en B define/espera la lista de archivos afectados del plan; su verificación contra el diff real pertenece a 2.2 (fase C).
- Flujo ejecutable en orden: A (solo lectura de la spec) → B (plan+tareas, solo lectura de los artefactos) → implementación → C (captura run de build/diff/evidencia). Ninguna fase exige completar ítems de la fase siguiente.

## 1. Correspondencia con la especificación

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 1.1 Ⓐ | La propia spec contiene problema, alcance y fuera de alcance, requisitos, criterios de aceptación, exclusiones y comportamientos a preservar — documentados y revisables (constitución §A.3) | ✅ | `spec.md` §1 problema/ctx · §2 objetivo/alcance · §4 R1–R14 · §6 CA · §7 preservación · §10 exclusiones+protegidos (leído 2026-11-25) |
| 1.2 Ⓑ | Cada requisito del spec mapea a tarea(s) y a archivos concretos (trazabilidad) | ✅ | R1→T0.1/T2.1 · R2→T1.1/T1.2 · R3→T1.1 · R4→T1.1 · R5→T1.1/T1.2/T5.1 · R6→T1.2 · R7→T1.2 · R8→T2.1/T6.1 · R9→T3.1 · R10→T6.1 · R11→T1.2 · R12→T1.1 · R13→R13 global · R14→T7.1; archivos en `plan.md` §3 y `tasks.md` por tarea (2026-11-25) |
| 1.3 Ⓒ | Lo entregado no implementa requisitos "extra" fuera del spec | ◻ | Reservado Fase C |

## 2. Alcance autorizado

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 2.1 Ⓑ | El plan lista los archivos afectados (permiso de cambio) y los protegidos; la tarea/slice se atiene a esa lista | ✅ | `plan.md` §3 (afectados: AuthApi/EnverApiV1, JsonLite, AuthGraph, repos, test) y §4 (protegidos: Manifest, build, toml, session, theme, auth screens, Nav); `tasks.md` por-tarea «Archivos permitidos» (2026-11-25) |
| 2.2 Ⓒ | Ningún archivo protegido (UI, navegación, manifest, build, recursos) cambió fuera de lo autorizado | ◻ | Reservado Fase C |
| 2.3 Ⓒ | Nada se renombró, movió o eliminó sin estar en el plan | ◻ | Reservado Fase C |

## 3. Calidad y coherencia arquitectónica

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 3.1 Ⓒ | Convenciones del repo respetadas (callbacks en pantallas, tema centralizado, NavRoutes/NavigationActions, `EnverImage`, header global/barra única) | ◻ | Reservado Fase C |
| 3.2 Ⓑ | El plan no introduce capas ceremoniales, DI, persistencia ni dependencias sin spec | ✅ | `plan.md` §2/§5: sin ViewModel, sin framework DI, singleton `AuthGraph` ampliable, repos delgados, estados en `remember`/`mutableStateOf`; §6 sin migración; §10 DoD (2026-11-25) |
| 3.3 Ⓒ | Cambios mínimos y localizados (no reescrituras tangenciales) | ◻ | Reservado Fase C |

## 4. Preservación visual (solo si se afecta UI; ➖ si no aplica)

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 4.1 Ⓒ | Alteraciones comparadas 1:1 contra `docs/ENVER_UI_BASELINE.md` (colores hex, textos, dimensiones, navegación, back behavior) | ◻ | Reservado Fase C |
| 4.2 Ⓒ | Capturas antes/después cuando existe dispositivo/emulador; en su defecto, revisión estática declarada explícitamente como tal | ◻ | Reservado Fase C |
| 4.3 Ⓐ/Ⓒ | A: el spec DECLARA los cambios de comportamiento visible que propone. C: lo implementado coincide con lo aprobado y nada visible cambió sin spec (no es efecto colateral) | ✅ (A) | `spec.md` §7 + §5: único cambio visible = resultado de publicación del Paso 4 (éxito local → estados de red); Home/Pedidos/Perfil sin cambios mientras CAPEND; textos nuevos limitados a R6 (2026-11-25) |

## 5. Seguridad y privacidad

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 5.1 Ⓒ | Ningún secreto/token/clave en el diff ni en archivos versionables (`local.properties`, `gradle.properties`, keystores intactos) | ◻ | Reservado Fase C |
| 5.2 Ⓐ/Ⓒ | A: el spec declara los permisos que necesita (si hay). C: el diff confirma que no hay permisos extra (mínimo privilegio) | ✅ (A) | `spec.md` §9: «Permisos Android: **ninguno nuevo** (INTERNET ya existe)»; §10 excluye cambios de manifest/permisos (2026-11-25) |
| 5.3 Ⓒ | Sin logs con PII, tokens, ubicación ni contenido de credenciales | ◻ | Reservado Fase C |

## 6. Manejo de errores

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 6.1 Ⓒ | Los errores nuevos se manejan explícitamente (mensajes existentes conservados; sin excepciones tragadas en silencio) | ◻ | Reservado Fase C |
| 6.2 Ⓒ | Los errores preexistentes descubiertos quedaron documentados por separado (distinguidos de los introducidos) | ◻ | Reservado Fase C |

## 7. Pruebas ejecutadas y evidencia

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 7.1 Ⓒ | Comando base ejecutado con resultado real: `.\gradlew.bat :app:assembleDebug` (o declarado no-ejecutable con el bloqueo documentado) | ◻ | Reservado Fase C |
| 7.2 Ⓒ | Tests del slice ejecutados si existen (comando + salida) | ◻ | Reservado Fase C |
| 7.3 Ⓒ | Ninguna verificación declarada "aprobada" sin ejecución; pendientes listadas con su comando | ◻ | Reservado Fase C |

## 8. Documentación y memoria

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 8.1 Ⓒ | `Memoria.md` actualizado (estado, decisiones con porqué, deuda) | ◻ | Reservado Fase C |
| 8.2 Ⓒ | Docs técnicos afectados actualizados o anotados como drift | ◻ | Reservado Fase C |

## 9. Revisión del diff

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 9.1 Ⓒ | `git diff`/`git status` revisados por humano; archivos creados/modificados listados 1:1 | ◻ | Reservado Fase C |
| 9.2 Ⓒ | Sin cambios no explicados (whitespace/imports sueltos contados y justificados) | ◻ | Reservado Fase C |

## 10. Dependencias

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 10.1 Ⓑ | El plan aprueba explícitamente cualquier dependencia nueva/eliminada/actualizada (porqué + spec); en su defecto ➖ | ➖ | Sin dependencias nuevas: `plan.md` §6 «sin cambios de versión de stack» + spec R12 (cero deps); DoD §11 10.1 = ninguna (2026-11-25) |
| 10.2 Ⓑ | Restricciones de compatibilidad del stack verificadas en el plan (Kotlin 2.2.10 / AGP 9.2.1 / Compose BOM 2026.02.01 / maps-compose 6.12.2) | ✅ | `plan.md` §6 cita las 4 versiones verificadas en `gradle/libs.versions.toml`; sin actualizar (2026-11-25) |

## 11. Limitaciones y deuda

| # | Comprobación | Marca | Evidencia |
|---|---|---|---|
| 11.1 Ⓒ | Limitaciones declaradas (qué NO se verificó y por qué) | ◻ | Reservado Fase C |
| 11.2 Ⓒ | Deuda nueva registrada en `Memoria.md` con ubicación y condición de resolución | ◻ | Reservado Fase C |

## 12. Registro de aprobación por fase

| Fase | Ítems obligatorios sin resolver (debe ser cero) | Acción al firmar | Revisor humano | Fecha | Versión del artefacto aprobado |
|---|---|---|---|---|---|
| A — Especificación | 0 (1.1 ✅ · 4.3-A ✅ · 5.2-A ✅) | ✅ Aprobada / ➖ Rechazada con motivo | Decisión autorizada por el usuario de esta conversación | 2026-11-25 | `specs/FT-07-integracion-api-v1/spec.md` v1 |
| B — Planificación (plan y, re-verificado, tasks) | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ · 10.2 ✅) | ✅ Aprobados / ➖ Rechazados con motivo | Decisión autorizada por el usuario de esta conversación | 2026-11-25 | `plan.md` + `tasks.md` (tasks re-verificadas) |
| C — Implementación y revisión | | ✅ Cerrado con evidencia / ➖ Devuelto con motivo | | | |
| **FT-08 A — Especificación** | 0 (1.1 ✅ · 4.3-A ✅ · 5.2-A ✅) | ✅ Aprobada (Fase A) | Autorización de producto del usuario (encargo 2026-11-28; **no** es revisión externa de seguridad) | 2026-11-28 | `specs/FT-08-flujo-repartidor/spec.md` v1 |
| **FT-08 B — Planificación** | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ · 10.2 ✅) | ✅ Aprobados (Fase B) | Autorización de producto del usuario (encargo 2026-11-28) | 2026-11-28 | `plan.md` + `tasks.md` FT-08 |
| **FT-08 C — Implementación** | ◻ Reservado (todavía sin evidencia de cierre) | ✅/➖ solo con evidencia de build/tests/diff | — | — | — |
| **FT-09 A — Especificación** | 0 (1.1 ✅ · 4.3-A ✅ · 5.2-A ✅) | ✅ Aprobada (Fase A) | Autorización de producto del usuario (encargo 2026-11-29; **no** es revisión externa de seguridad) | 2026-11-29 | `specs/FT-09-seguridad-devsecops/spec.md` v1 |
| **FT-09 B — Planificación** | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ · 10.2 ✅) | ✅ Aprobados (Fase B) | Autorización de producto del usuario (encargo 2026-11-29) | 2026-11-29 | `plan.md` + `tasks.md` FT-09 |
| **FT-09 C — Implementación** | ◻ Reservado (gates locales 190/0 + lint 0 err ejecutados, pero sin revisión humana de diff ni firma) | ✅/➖ solo con evidencia de build/tests/diff + revisión | — | — | — |
| **FT-10 A — Especificación** | 0 (1.1 ✅ · 4.3-A ✅ · 5.2-A ✅) | ✅ Aprobada (Fase A) | Autorización de producto del usuario (encargo 2026-11-30) | 2026-11-30 | `specs/FT-10-flujo-pedido-solicitante/spec.md` v1 |
| **FT-10 B — Planificación** | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ · 10.2 ✅) | ✅ Aprobados (Fase B) | Autorización de producto del usuario (encargo 2026-11-30) | 2026-11-30 | `plan.md` + `tasks.md` FT-10 |
| **FT-10 C — Implementación** | ◻ Reservado (Bloques B1–B11 implementados; gates 2026-12-01: 238/0 + lint 0 err/38 warn; pantallas fidedignas a frames 80/58/57/84/85/55/56; Fase C pendiente revisión humana) | ✅/➖ solo con evidencia de build/tests/diff + revisión | — | — | — |
| **FT-11 A — Especificación** | 0 (1.1 ✅ · 4.3-A ✅ · 5.2-A ✅) | ✅ Aprobada (Fase A) | Autorización de producto del usuario (encargo FT-11) | 2026-12-02 | `specs/FT-11-flujo-repartidor-sync-devsecops/spec.md` v1 |
| **FT-11 B — Planificación** | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ · 10.2 ✅) | ✅ Aprobados (Fase B) | Autorización de producto del usuario (encargo FT-11) | 2026-12-02 | `plan.md` + `tasks.md` FT-11 |
| **FT-11 C — Implementación** | ◻ Reservado (Bloques B–G implementados; gates 2026-12-03: 284/0 + lint 0 err/38 warn + instrumentadas 1/0 en SM-S926B; matriz 26 preguntas pendiente de texto; Fase C pendiente revisión humana) | ✅/➖ solo con evidencia de build/tests/diff + revisión | — | — | — |
| **FT-12 A — Especificación** | 0 (autorización de misión = encargo del propietario 2026-12-03) | ✅ Aprobada (Fase A) | Autorización de producto del usuario (misión FT-12) | 2026-12-03 | `specs/FT-12-integracion-backend/spec.md` v1 |
| **FT-12 B — Planificación** | 0 (plan + tasks aprobados por misión) | ✅ Aprobados (Fase B) | Autorización de producto del usuario (misión FT-12) | 2026-12-03 | `plan.md` + `tasks.md` FT-12 |
| **FT-12 C — Implementación** | ◻ Reservado (Fases 0–7 + T7.4 implementadas; gates 2026-12-03: **382/0** + assemble OK + lint BUILD SUCCESSFUL; T7.2 matriz 26 preguntas sin texto; E2E multi-dispositivo bloqueado por 503 backend; Fase C pendiente revisión humana) | ✅/➖ solo con evidencia de build/tests/diff + revisión | — | — | — |
| **FT-13 A — Especificación** | 0 (1.1 ✅ §§1–6 y 10 · 4.3-A ✅ §§4, 7 y 8 · 5.2-A ✅ §9) | ✅ Aprobada (Fase A) | Propietario: «Apruebo la Fase A de FT-13 v1» | 2026-12-04 | [`specs/FT-13-backend-20/spec.md` v1](specs/FT-13-backend-20/spec.md) |
| **FT-13 B — Planificación** | 0 (1.2 ✅ · 2.1 ✅ · 3.2 ✅ · 10.1 ➖ sin dependencia autorizada · 10.2 ✅; plan §§3–6 y tareas §9) | ✅ Plan y tareas/límites firmados por separado | Propietario: «Apruebo el plan v1» y «Apruebo tareas y límites» | 2026-12-04 | FT-13 `plan.md` y `tasks.md` v1; secuencia parcial y D3 aprobadas |
| **FT-13 C — Implementación** | ◻ Reservada | Pendiente | — | — | — |
| FT-07 C — Implementación (cierre completo) | sigue ◻/pendiente parcial según evidencia previa | no se firma al iniciar FT-08 | — | — | — |

Reglas del registro:
- Cada fase se firma por separado; una firma NO aprueba de paso las fases siguientes.
- Un ⏳ de la fase en curso impide firmarla (regla 4 del encabezado).
- Los ◻ Reservado pasan a evaluarse cuando llega su fase; un ◻ NUNCA se convierte en ✅ automáticamente (regla 5).
