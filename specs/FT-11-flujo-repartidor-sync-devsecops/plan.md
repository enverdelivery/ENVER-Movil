# Plan — FT-11 Flujo del repartidor: sync + disponibilidad/notificaciones + DevSecOps

> Estado: **Aprobado (Fase B — autorización de producto, encargo 2026-12-01)**.
> Rector: spec FT-11 + constitución §A.6 (mínima arquitectura) + §A.10 (verificación) + §A.13 (cero deps) + §C (deny-list).

## 1. Enfoque (incremental, rama siempre compilable)

```
B. Dominio: CONSIGUIENDO + roles (soloRepartidor/soloSolicitante) + lógicas
   (recepción, cancelación repartidor) + campos aditivos + repo hardening
C. Reputación pura derivada (ReputacionRepartidor, reglas frame111)
D. Notificaciones DEMO: Manifest + notifier puro+Android + permiso + deep link
E. Pantallas repartidor: 113 detalle → tracking consolidado → 220 cierre →
   221 detalle → 111 reputación → 226/228/227 cancelación + feed compartido
F. Ajustes solicitante: pasoInicial/avanzarDemo/etiquetas/motivo visible
G. Tests §16 + ciclo integrado + negativos
H. DevSecOps: gates + greps + auditoría + matriz de evaluación
I. Cierre: docs (Memoria/CHECKLIST/README/tasks) + informe
```

## 2. Archivos afectados (permiso de cambio)

| Archivo | Bloque |
|---|---|
| `specs/FT-11-flujo-repartidor-sync-devsecops/{spec,plan,tasks}.md` (nuevos) | SDD |
| `data/pedido/PedidoSolicitanteModels.kt` (CONSIGUIENDO, roles, lógicas, campos) | B |
| `data/pedido/PedidoSolicitanteRepository.kt` (+listarDisponibles, marcarConsiguiendo, marcarEntregado, cancelarRepartidor) | B |
| `data/pedido/DemoPedidoRepository.kt` (hardening de transiciones/asignación/motivos) | B |
| `data/pedido/ApiPedidoSolicitanteRepository.kt` (stubs SinContrato) | B |
| `data/rescuer/ReputacionRepartidor.kt` (nuevo, puro) | C |
| `data/notificaciones/SolicitudNotifier.kt` (nuevo) | D |
| `app/src/main/AndroidManifest.xml` (+POST_NOTIFICATIONS) | D |
| `MainActivity.kt` / `AppNavHost.kt` / `MainScaffold.kt` (deep link + hook notificación) | D |
| `ui/screens/rescuer/*.kt` (nuevos: detalle113, seguimiento, cierre, detalle221, reputación, cancel×3, host; edit: RescuerHomeScreen, RescuerFlowHost) | E |
| `ui/screens/pedido/PedidoFlowHost.kt` (pasoInicial/avanzarDemo) | F |
| `ui/screens/pedido/PedidoUi.kt` (etiquetaEstado/textoPaso CONSIGUIENDO) | F |
| `ui/screens/pedido/SeguimientoScreen.kt` (motivo cancel visible) | F |
| `app/src/test/.../pedido/*.kt` (nuevos suites FT-11) | G |
| `docs/DEVSECOPS_AUDIT.md`, `docs/FT-11_EVALUACION_PROFESOR.md` (matriz) | H |
| `Memoria.md`, `specs/README.md`, `CHECKLIST_PR.md` | cierre |

## 3. Archivos protegidos (NO tocar)

`EnverGlobalHeader`/`EnverBottomNavigationBar` (4 tabs), tema/`Color.kt` (solo usar), pantallas FT-08 salvo las citadas (`RescuerFirstVisit/Rules/Bank/Welcome`), `AuthApi`/`SessionManager`/`KeystoreTokenStorage`, `KeystoreRescuerStore` (formato `campo=valor` solo si hace falta campo aditivo), permisos salvo `POST_NOTIFICATIONS`, `libs.versions.toml`, `gradle.properties`, `NewFrames/`+`New Frames 2.0/` (solo lectura), dependencias Gradle, `local.properties`.

## 4. Estrategia de verificación

1. Tras B: `.\gradlew.bat :app:testDebugUnitTest --tests "...TransicionesPedidoTest" --tests "...FlujoSolicitanteLogicaTest"` + compile.
2. Tras C–G: suites nuevas (≥20) + compile.
3. Cierre de bloque: `compileDebugKotlin` + `testDebugUnitTest` + `assembleDebug` + `lintDebug` con salida real; greps de cierre; `adb devices -l`.
4. Pruebas instrumentadas: NO ejecutables sin dispositivo → comandos PowerShell preparados y declarados pendientes.

## 5. Reversión

Todo el slice es aditivo salvo: `DemoPedidoRepository.marcarLlegada` (ahora → LLEGUE; ruta corta queda como transición válida accesible vía `escenarioAvanzar`), feed DEMO del home (fuente compartida) y `TransicionesPedido` (matriz extendida). Revertir = `git checkout --` de los archivos citados (sin commits en la rama).
