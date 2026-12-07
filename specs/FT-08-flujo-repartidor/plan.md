# Plan — FT-08 Flujo de repartidor

> Estado: **Aprobado (Fase B — autorización de producto 2026-11-28)**. Rector: spec FT-08 + constitución §A.6 (arquitectura mínima) + §B.

## 0. Control

| Campo | Valor |
|---|---|
| Rama | `feat/rescuer-profile-flow` desde `origin/main` @ `6767222` |
| Commits | **No automáticos** (según encargo); push/PR/merge solo con autorización posterior |
| Dependencias | **Ninguna nueva** (10.1 ➖ · 10.2 stack sin tocar) |

## 1. Decisiones de diseño

1. Subflujo **interno a INICIO** en `MainScaffold` (enum local `ModoInicio`), sin rutas Nav nuevas ni 5º tab.
2. Persistencia en prefs propias `enver_rescuer_secure` cifradas Keystore AES/GCM; **no** ligada a `SessionManager.clear()` (sobrevive logout).
3. Clave de cuenta: `sub:` del payload JWT (base64 local, solo keying) → fallback `email:` minúsculas; si no hay clave → **no persistir** (documentar).
4. `activado` se escribe **solo** en CTA de Frame214.
5. En guardia ≠ activado; desactivación con confirmación pero **no efectiva** (entregas CAPEND).
6. Feed: `RescuerRepository` con `DemoRescuerRepository` (fixtures 213 etiquetados DEMO) y `ApiRescuerRepository` que **no llama red** (contrato CAPEND) → `ResultadoFeed.SinContrato`.
7. Sin ViewModel/DI framework/capas de dominio ceremoniales (consistente con ENVER actual).

## 2. Archivos afectados

### Nuevos
| Ruta |
|---|
| `app/src/main/java/.../data/rescuer/RescuerModels.kt` |
| `app/src/main/java/.../data/rescuer/RescuerAccountKey.kt` |
| `app/src/main/java/.../data/rescuer/RescuerStateStore.kt` |
| `app/src/main/java/.../data/rescuer/KeystoreRescuerStore.kt` |
| `app/src/main/java/.../data/rescuer/RescuerRepository.kt` |
| `app/src/main/java/.../data/rescuer/ValidacionBancaria.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerFlowHost.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerFirstVisitScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerRulesScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerBankScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerWelcomeScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerHomeScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerOrderDetailScreen.kt` |
| `app/src/main/java/.../ui/screens/rescuer/RescuerFeedFilter.kt` |
| `app/src/test/java/.../ValidacionBancariaTest.kt` |
| `app/src/test/java/.../RescuerEstadoTest.kt` |
| `app/src/test/java/.../RescuerAislamientoCuentaTest.kt` |
| `app/src/test/java/.../RescuerFeedFilterTest.kt` |

### Modificados (mínimo)
| Ruta | Cambio |
|---|---|
| `ui/components/navigation/MainScaffold.kt` | rama INICIO alterna Home ⇄ RescuerFlowHost |
| `ui/screens/home/HomeScreen.kt` | **solo** callback `onQuieroRepartir` en el botón existente (visual intacto) |
| `data/AuthGraph.kt` | fábricas `rescuerStore` / `rescuerRepository` (mismo patrón) |
| `ui/screens/perfil/PerfilScreen.kt` | entradas de sección repartidor con patrón `AccountOptionItem` existente |
| `Memoria.md`, `specs/README.md`, `CHECKLIST_PR.md` | registro y trazabilidad |
| `docs/DEVSECOPS_AUDIT.md` | solo si cambia un control con evidencia (backup rules en Bloque 4) |

## 3. Protegidos (no se tocan)

- `EnverBottomNavigationBar`, `EnverGlobalHeader`, `ui/theme/*`, `NavRoutes`/`NavigationActions`/`AppNavHost` (sin rutas nuevas), manifest/permisos, `libs.versions.toml`/`build.gradle.kts`, secciones visuales del Home solicitante más allá del callback, wizard de pedido, auth UI, `KeystoreTokenStorage`/`SessionManager` (lógica de clear existente).

## 4. Wiring de navegación

```
MainScaffold INICIO
  ModoInicio.SOLICITANTE → HomeScreen(onQuieroRepartir = { modo = REPARTIDOR })
  ModoInicio.REPARTIDOR  → RescuerFlowHost(onNecesitoAlgo = { modo = SOLICITANTE })
       store.activado?  no → 212 → 207 → 208 → 214 --CTA--> save(activado) → 213
                        sí → 213
```

## 5. Persistencia

| Campo | Tipo | Notas |
|---|---|---|
| `activado` | Boolean | solo CTA 214 |
| `reglasAceptadasEnMillis` | Long | |
| `versionReglas` | Int | constante `RescuerReglas.VERSION` |
| `enGuardia` | Boolean | default true al activar |
| `titular` / `cuenta` | String? | cifrados; opcionales; nunca en logs |

## 6. Stack / dependencias

Sin cambios de versión. Cero libs nuevas.

## 7. Pruebas y gates

| Gate | Momento |
|---|---|
| `compileDebugKotlin` + `testDebugUnitTest` | fin Bloque 2 y 3 |
| `assembleDebug` + `lintDebug` | cierre Bloque 5 |
| greps CAPEND/semsitivos/sensibles | cierre Bloque 5 |

## 8. Riesgos

Ver spec §7. Mitigación: no persistir sin accountKey; desactivación no efectiva; API stub sin red.

## 9. Textos nuevos (cotizados)

- 212: adaptación de «Activar perfil de repartidor», «Volver a solicitar pedidos», features del hero (textos del frame, campus UTTT/Tula-Tepeji).
- 207: reglas del frame + checkbox + «Comenzar»/«No aceptar».
- 208: «Método de cobro», campos, «Completar tu perfil de repartidor», «Omitir por ahora», aviso NIP/CVV.
- 214: bienvenida con **Rol Inicial Repartidor** (sin Mateo).
- 213: «En guardia», «Pedidos disponibles», filtros, «DEMO · Datos locales», detalle.
- Perfil: entradas Reglas / Datos bancarios / Estado del perfil / Desactivar (confirmación + bloqueo honesto).
- Errores: sin contrato feed; desactivación bloqueada; sin CLABE en mensajes.

## 10. DoD del plan

1. Archivos §2 existentes y §3 intactos (diff revisable).
2. Tests §7 en verde con baseline.
3. CA1–CA8 de spec con evidencia (tests/greps/diff).
4. Memoria + README + CHECKLIST actualizados sin falsas aprobaciones.
