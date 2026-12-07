# specs/ — Índice SDD (spec maestra · CI/CD · APIs · features FT-01..FT-0X)

> Rector: `.specify/memory/constitution.md` + `AGENTS.md`. Referencia de formato: repo MovilSDD (solo lectura, `specs/README.md` + `specs/_template.md`).

## Mapa de specs

| Carpeta | Qué contiene | Estado |
|---|---|---|
| `ENVER-SISTEMA/` | **Spec maestra** del sistema completo (superficies [IMPL]/[PEND]/[POR DEFINIR], arquitectura, integraciones, criterios) | Aprobada como referencia viva (2026-11-08); no sustituye specs por feature |
| `FIX-estabilizacion-main/` | Spec del fix de restos de fusiones duplicados en `main` (4 archivos, −24 líneas) | Implementado y verificado localmente (Checkpoint 4.7 §1); pendiente PR |
| `CI-CD/` | Controles de integración ([CONFIG] vs [PROP]) + `plan.md` con tareas y verificación real | Pipeline implementado en Checkpoint 4.7 (`.github/workflows/ci.yml`); **NO VERIFICADO en GitHub Actions aún** |
| `APIs/` | Estructura/listado para specs por contrato de backend | **PENDIENTE de URL AWS con los contratos reales** (no se inventan endpoints) |
| `FT-01..FT-03/` | Features concretos (spec/plan/tasks + evidencia por tarea) | FT-01 y FT-02 han sido implementados y verificados; FT-03 ha sido implementado |
| `FT-04..FT-05/` | Pedidos locales (demo) y Perfil | Implementados, fusionados a `main` (PR #4/#5, Nov 9) |
| `FT-06-auth-preparacion/` | Validación Login/Registro, medidor dinámico, aviso de privacidad, `AuthRepository` honesto | Implementado en Checkpoint 4.7; pendiente PR; integración AWS real PENDIENTE de contrato |
| `FT-07-integracion-api-v1/` | Integración selectiva de endpoints V1 (spec matriz 18 + plan + tasks) | Fase A/B aprobadas 2026-11-25; T1.1 POST /orders implementado; resto CAPEND/infra |
| `FT-08-flujo-repartidor/` | Flujo repartidor: activación 212/207/208/214, home 213 demo, persistencia por cuenta, Perfil | Fase A/B autorizadas por producto 2026-11-28; **implementado en rama `feat/rescuer-profile-flow`** (gates 133/0, lint 0 err); sin commit/PR; Fase C CHECKLIST sin firmar |
| `FT-09-seguridad-devsecops/` | Métrica OWASP con fórmula, NSC, suite pruebas seguridad, botón «Eliminar cuenta», Dependabot/CI, R8 evaluable | Fase A/B aprobadas 2026-11-29; **implementado en `feat/rescuer-profile-flow`** (gates 190/0, lint 0 err, cumplimiento 69,4 % §9 audit); sin commit/PR; Fase C CHECKLIST sin firmar |
| `FT-10-flujo-pedido-solicitante/` | Flujo solicitante: publicación → espera → seguimiento → pago → llegada → recepción → calificación → reporte → cancelación | Fase A/B aprobadas 2026-11-30; **Bloques B1–B11 implementados** (dominio + repos + store + paso 4 + pantallas fidedignas a frames + mapas); gates 2026-12-01: 238/0, lint 0 err; Fase C CHECKLIST sin firmar |
| `FT-11-flujo-repartidor-sync-devsecops/` | Flujo repartidor fidedigno (frames 111/113/134/215–228) + máquina de estados compartida entre roles + disponibilidad con notificaciones DEMO + DevSecOps verificable + matriz de evaluación | Encargo del propietario (autorización de producto); **Bloques B–G implementados** (dominio/repo/sync/pantallas/tests); gates 2026-12-03: 284/0, lint 0 err, instrumentadas 1/0 en SM-S926B; Fase C CHECKLIST sin firmar; matriz 26 preguntas pendiente de texto |

## Estructura por feature (vigente desde FT-02)

```text
specs/FT-0X-nombre/
├── spec.md        (spec canónica: 7 secciones + Aprobación)
├── plan.md        (diseño puntual: archivos afectados, wiring, gates ENVER, docs vivos)
└── tasks.md       (checklist por fases con `[x]` + "verif:" real por tarea)
```

Canónica de spec: `specs/_template.md`. Cada task marca verificación real (`assembleDebug`, greps, diff) y distingue verificación de compilación de las pruebas que requieren dispositivo/emulador.

## Convenciones adoptadas del profesor (Fase 1, Checkpoint 4.1)

- Spec de 7 secciones + tabla `Aprobación` (Estado/Revisor/Fecha/Evidencia) — reemplaza a la spec de 14 secciones para features NUEVOS.
- `plan.md` pequeño orientado a archivos y gates, sin capas que ENVER no usa (sin DI/Koin/detekt/CI).
- `tasks.md` en estilo checklist plano con verificación explícita por tarea.
- Aprobación solo se marca firmada con evidencia real; al cerrar el slice se concilia spec/plan con lo implementado.
- LOS checkpoints (carpetas `checklists/` por feature) NO se adoptan: el formato del profesor mismo los abandonó a partir de FT-04 y ENVER no corre gates CI.

## Deuda/migración (mínima)

- `FT-01-recuperar-compilacion/` conserva su formato histórico de 14 secciones (v2, aprobada e implementada); no se reescribe. Se migra solo si algo futuro necesita conciliarla.
- Las plantillas de `.specify/templates/` siguen existiendo para trazabilidad del pasado del proyecto; la canónica operativa para features nuevos es `specs/_template.md`.
