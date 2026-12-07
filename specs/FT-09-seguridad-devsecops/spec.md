# Especificación — FT-09 Fortalecimiento de seguridad, DevSecOps y UX de cuenta

> Reglas de uso (AGENTS.md §3): spec antes del plan. Formato canónico `specs/_template.md`.
> Rector: `.specify/memory/constitution.md` + `AGENTS.md` + `Memoria.md` + `docs/DEVSECOPS_AUDIT.md`.
> Fuente: encargo del propietario (conversación 2026-11-29). **Es autorización de producto**, no revisión externa de seguridad.

---

## 1. Contexto y objetivo

- **Problema**: (a) la auditoría DevSecOps no ofrece un porcentaje único reproducible para evaluación académica; (b) la app tiene **0 pruebas de seguridad dedicadas** (las 133 unitarias son funcionales); (c) controles OWASP abiertos: sin Network Security Config, sin SCA, SAST limitado a Lint, sin Dependabot, release sin R8; (d) el Perfil no ofrece «Eliminar cuenta» (pregunta 15 del auditor: respuesta «No»).
- **Objetivo**: 1) metodología de % transparente y aplicada con evidencia; 2) suite de pruebas de seguridad identificable con verificación real; 3) botón «Eliminar cuenta» preparado (sin API inventada); 4) incrementos acotados de fortalecimiento (NSC, CI/SCA, release) manteniendo FT-08 estable; 5) trazabilidad SDD actualizada.
- **Fuera de alcance**: certificate pinning (requiere estrategia de rotación/failover aprobada — solo evaluación documentada); root/tamper detection (solo análisis de utilidad); API real de eliminación de cuenta (no existe contrato); publicación de releases ni secretos de firma; firma de Fase C de FT-07/FT-08; cambios de diseño existente; commits/push/PR sin autorización.

## 2. Requisitos

| ID | Requisito |
|---|---|
| R1 | **Metodología de %** documentada en `docs/DEVSECOPS_AUDIT.md` §0.1: `cumplimiento = controles cumplidos-verificados / controles aplicables × 100`; estados (cumplido/parcial/incumplido/no verificado/N/A) con reglas de numerador y denominador; N/A excluidos del denominador; parcial y no verificados **cuentan en el denominador y no en el numerador**; sin eliminar controles ni cambiar denominador entre auditorías para favorecer el resultado; evidencia por control. |
| R2 | **Informe mínimo**: % global; cumplimiento OWASP MASVS + Mobile Top 10 (aplicables); vulnerabilidades por severidad; pruebas de seguridad ejecutadas; evolución vs auditoría anterior; pendientes por riesgo. |
| R3 | **Suite de pruebas de seguridad** identificable (`app/src/test/.../security/`): aislamiento entre usuarios; persistencia/protección de token; logout/limpieza; cifrado y datos bancarios; ausencia de PII/token/CLABE en logs (estáticamente verificable en fuentes); validación y límites de entrada; manejo de errores HTTP/TLS/red; separación DEMO/REAL; protección anti-CAPEND; reglas de backup. Cada prueba verifica un comportamiento real; conserva las 133 existentes. |
| R4 | **Botón «Eliminar cuenta»** visible bajo «Cerrar sesión» en Perfil: mismo lenguaje visual; diálogo de confirmación con «permanente cuando esté disponible»; cancelar = cerrar sin efectos; confirmar = **solo** mensaje honesto «La eliminación de cuenta estará disponible cuando se integre el servicio»; **sin** borrar datos, cerrar sesión, llamar logout ni simular éxito; preparado para contrato de repositorio independiente (interfaz, sin endpoint/DTO inventado); pruebas de apertura/cancelación/confirmación/ausencia de efectos destructivos. |
| R5 | **NSC**: `network_security_config.xml` con cleartext **denegado** por plataforma; manifest lo referencia. **Sin pinning** (documentar por qué: rotación de certificados, failover, operación). |
| R6 | **CI/SCA**: Dependabot config (gradle + github-actions); paso de pruebas de seguridad visibles en CI; evaluación CodeQL escrita (añadir workflow solo si es config segura y declarada como no verificada hasta que Actions la ejecute). |
| R7 | **Release**: evaluar R8/minify con `proguard-rules.pro`; activar solo si `assembleRelease` queda verificado; si falla, revertir y documentar (sin dejar release roto). |
| R8 | **FT-08 estable**: sin reescrituras de pantallas de repartidor; sin retirar etiquetas DEMO; sin invocar CAPEND; UI preparada para API vía interfaces ya existentes. |
| R9 | **Docs**: `Memoria.md`, `docs/DEVSECOPS_AUDIT.md` (auditoría 2ª pasada con fecha/versión/herramientas/alcance/limitaciones), `specs/README.md`, `CHECKLIST_PR.md`, skills/agentes de seguridad solo con hechos verificables. |
| R10 | **Verificación**: `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug` + nuevos comandos de seguridad; `adb devices -l` registrado (hoy vacío → sin validación visual on-device). |

## 3. Arquitectura y archivos

```
app/src/main/res/xml/network_security_config.xml        (nuevo)
app/src/main/AndroidManifest.xml                        (ref NSC)
app/src/main/.../ui/screens/perfil/EliminarCuentaLogic.kt (nuevo: máquina de estados pura)
app/src/main/.../ui/screens/perfil/PerfilScreen.kt      (botón + diálogo)
app/src/test/.../security/*.kt                          (nueva suite)
.github/dependabot.yml                                  (nuevo)
.github/workflows/ci.yml                                (+ paso seguridad)
docs/DEVSECOPS_AUDIT.md                                 (§0.1 método + auditoría 2ª)
specs/FT-09-seguridad-devsecops/{spec,plan,tasks}.md    (este SDD)
```

## 4. Riesgos y mitigaciones

- **Prohibido** cambiar denominador/eliminar controles para subir el % (R1 es regla dura).
- R8 puede romper release → verificar `assembleRelease` o revertir (R7).
- NSC mal configurado puede romper red → solo `cleartextTrafficPermitted="false"` con base-config; sin pinning.
- Botón eliminar cuenta no debe parecer funcional de verdad → diálogo lo dice explícitamente.
- Tests que leen fuentes (anti-PII/CAPEND) dependen de rutas relativas → usar `user.dir`/rutas relativas estables al módulo `app`.

## 5. Preservación visual

- Perfil: **añade** un botón bajo «Cerrar sesión» (cambio visible autorizado por encargo §6, declarado aquí) usando `OutlinedButton`/colores ya existentes; nada más cambia.
- Header, navbar 4 tabs, tema, Home solicitante, pantallas FT-08: **intactos**.

## 6. Stack y dependencias

- **Cero dependencias nuevas** (R10 CHECKLIST aplica igual): Dependabot es config de GitHub, no de Gradle. Kotlin 2.2.10 / AGP 9.2.1 / Compose BOM 2026.02.01 / maps-compose 6.12.2 sin tocar.

## 7. Criterios de aceptación

1. §0.1 del DEVSECOPS con fórmula + tabla de estados; auditoría 2ª con % calculado (numerador/denominador/evidencias) y los 6 apartados mínimos (R2).
2. Suite `app/src/test/.../security/` ejecutándose en `testDebugUnitTest`; total ≥133 (sin reducir cobertura).
3. Botón + diálogo en Perfil con pruebas; ningún efecto destructivo en confirmar.
4. NSC presente y referenciado; CI con Dependabot + paso de seguridad.
5. 4 gates Gradle con salida real; `adb devices` registrado.
6. Sin commits (salvo autorización posterior).

## 8. Aprobación

| Campo | Valor |
|---|---|
| Estado | **Aprobada (Fase A — autorización de producto 2026-11-29)** |
| Revisor humano | Usuario propietario (conversación de encargo 2026-11-29; no es revisión externa de seguridad) |
| Fecha | 2026-11-29 |
| Evidencia | Mensaje de encargo §0–§9 (con objeción explícita a falsear métricas) |
