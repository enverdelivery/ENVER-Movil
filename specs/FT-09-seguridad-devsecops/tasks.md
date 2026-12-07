# Tasks — FT-09 Fortalecimiento de seguridad, DevSecOps y UX de cuenta

> Checklist con verificación real por tarea (`[x]` solo con `verif:` ejecutado).
> Aprobación de tareas: autorización de producto 2026-11-29 (encargo). **No** inventa revisores.

## Bloque A — Metodología de puntuación
- [x] T-A1 `DEVSECOPS_AUDIT.md` §0.1: fórmula + definición de estados (cumplido/parcial/incumplido/no verificado/N/A) + reglas numerador/denominador. verif: lectura del §0.1
- [x] T-A2 Re-aplicar la matriz §1 a fecha 2026-11-29 con % calculado (n/d/evidencias). verif: sección §9 auditoría

## Bloque B — Network Security Config
- [x] T-B1 `network_security_config.xml` (cleartext deny) + ref en Manifest. verif: `assembleDebug` + inspección XML/manifest
- [x] T-B2 Evaluación de pinning escrita (rotación/failover/operación) sin implementar. verif: audit §Medio

## Bloque C — Suite de pruebas de seguridad
- [x] T-C1 `SecurityAislamientoTest` + `SecuritySesionTest`. verif: `testDebugUnitTest`
- [x] T-C2 `SecurityAlmacenamientoTest` + `SecurityLogsTest` (escaneo de fuentes). verif: suite
- [x] T-C3 `SecurityEntradasTest` + `SecurityRedTest`. verif: suite
- [x] T-C4 `SecurityDemoRealTest` + `SecurityCapendTest` + `SecurityBackupTest`. verif: suite
- [x] T-C5 Total ≥133 sin reducir cobertura; ninguna prueba nueva apaga verificaciones. verif: conteo XML → 190 tests / 0 fallos / 22 suites

## Bloque D — Botón «Eliminar cuenta»
- [x] T-D1 `EliminarCuentaLogic.kt` (estados puros) + `CuentaEliminacionRepository` con impl `SinContrato`. verif: `SecurityEliminarCuentaTest`
- [x] T-D2 Botón bajo «Cerrar sesión» + diálogo confirmación (cancelar/confirmar → mensaje honesto). verif: compile + diff Perfil
- [x] T-D3 Pruebas: apertura, cancelación, confirmación, **cero efectos destructivos**. verif: suite
- [x] T-D4 Documentar futura eliminación completa (datos + dependencias backend) como pendiente de aprobación. verif: audit/pendientes

## Bloque E — CI/SCA
- [x] T-E1 `.github/dependabot.yml` (gradle + github-actions, semanal). verif: archivo YAML creado
- [x] T-E2 Paso en `ci.yml` que ejecute y publique la suite de seguridad (visible, falla = rojo). verif: workflow leído (workflow nuevo; ejecución pendiente hasta Actions)
- [x] T-E3 Evaluación CodeQL/Kotlin SAST escrita (workflow único de build; CodeQL declarado no ejecutado hasta Actions). verif: audit §CodeQL

## Bloque F — Release hardening
- [x] T-F1 Evaluar R8: intentar `optimization.enable=true` + `proguard-rules.pro`; `assembleRelease` → si falla, revertir y documentar deuda. verif: salida real del gradle → FALLA (falta flag `android.r8.gradual.support` en gradle.properties, prohibido) → revertido a false; deuda documentada

## Bloque G — Verificación y cierre
- [x] T-G1 4 gates (`compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`) con salidas reales. verif: consola → OK / **190-0** / OK / **0 err-34 warn-1 hint**
- [x] T-G2 `adb devices -l` registrado. verif: comando → **1 device `R5CY20EEL7V` (SM-S926B)** (corrige "vacío" de la 1ª auditoría); `connectedDebugAndroidTest` **sin ejecutar** → limitación declarada
- [x] T-G3 Auditoría 2ª DEVSECOPS: % global + OWASP MASVS/Mobile Top 10 + severidades + pruebas + evolución + pendientes por riesgo. verif: informe → `docs/DEVSECOPS_AUDIT.md` §0.1 + §9 (**25/36 = 69,4 %**)
- [x] T-G4 `Memoria.md` + `specs/README.md` + `CHECKLIST_PR.md` (FT-09 A/B ✅, C ◻ Reservado). verif: docs leídos/editados
- [x] T-G5 Informe final §9 del encargo. verif: respuesta final de la sesión

## Trazabilidad
| Requisito | Tareas |
|---|---|
| R1–R2 (métrica) | T-A1, T-A2, T-G3 |
| R3 (suite seguridad) | T-C1..C5 |
| R4 (eliminar cuenta) | T-D1..D4 |
| R5 (NSC) | T-B1, T-B2 |
| R6 (CI/SCA) | T-E1..E3 |
| R7 (release) | T-F1 |
| R8 (FT-08 estable) | C5, G1 (sin reescrituras) |
| R9–R10 (docs/gates) | T-G1..G5 |
