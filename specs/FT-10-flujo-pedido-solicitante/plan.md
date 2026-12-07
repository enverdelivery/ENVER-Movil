# Plan — FT-10 Flujo del solicitante (publicación → entrega → reporte → calificación)

> Estado: **Aprobado (Fase B — autorización de producto, encargo 2026-11-30)**.
> Rector: spec FT-10 + constitución §A.6 (mínima arquitectura) + §A.13 (cero deps) + §C (deny-list).

## 1. Enfoque (incremental, rama siempre compilable)

```
B1. Dominio: modelos + máquina de etapas + interfaz de repositorio (puro, testeable)
B2. Stores/demo repo + ApiPedidoSolicitanteRepository (publish REAL vía OrdersRepository)
B3. Publicación: paso 4 REAL/DEMO + pantalla éxito + anti doble publicación
B4. Frame 80 espera + aumento recompensa + cancelación (diálogo+motivo)
B5. Home «Mis pedidos activos» desde store (definición de activo)
B6. Frame 58 seguimiento + ACTION_DIAL + Frame 57 pago (datos bancarios demo/no disponibles)
B7. Frames 84/85 llegada + recepción (anti doble toque)
B8. Calificación + éxito calificación
B9. Frame 56/57 reporte (categoría+descripción+evidencia MIME)
B10. Drivers DEMO de escenario + aislamiento por cuenta
B11. Pruebas (§18) + docs + gates + informe §19 + evaluación de mapas
```

## 2. Archivos afectados (permiso de cambio)

| Archivo | Bloque |
|---|---|
| `specs/FT-10-flujo-pedido-solicitante/{spec,plan,tasks}.md` (nuevos) | SDD |
| `data/pedido/PedidoSolicitanteModels.kt` (nuevo) | B1 |
| `data/pedido/PedidoSolicitanteRepository.kt` (nuevo) | B1 |
| `data/pedido/DemoPedidoRepository.kt` (nuevo) | B2 |
| `data/pedido/ApiPedidoSolicitanteRepository.kt` (nuevo) | B2 |
| `data/pedido/PedidoSolicitanteStore.kt` (nuevo) | B2 |
| `data/AuthGraph.kt` (+ composición pedidos solicitante, patrón rescuer) | B2 |
| `ui/screens/pedido/*.kt` (nuevos: host, éxito publicación, espera, seguimiento, pago, llegada, recepción, calificación, éxito calificación, reporte + lógica pura) | B3–B9 |
| `ui/screens/createorder/CreateOrderStep4Screen.kt` (botón → publicación; conserva formulario) | B3 |
| `ui/components/navigation/MainScaffold.kt` (sección PEDIDOS: sub-modo LISTA⇄FLUJO, análogo ModoInicio) | B3–B9 |
| `ui/screens/home/HomeScreen.kt` (bloque «Mis pedidos activos» ← store; resto intacto) | B5 |
| `ui/screens/pedidos/PedidosScreen.kt` (solo si hace falta enlazar detalle/estado; cambios mínimos) | B5 |
| `app/src/test/.../pedido/*.kt` (nuevos) | B11 |
| `docs/ENVER_MAPS_EVALUATION.md` (nuevo) | B11 |
| `Memoria.md`, `specs/README.md`, `CHECKLIST_PR.md` | cierre |

## 3. Archivos protegidos (NO tocar)

`EnverGlobalHeader`/`EnverBottomNavigationBar` (estructura 4 tabs), tema/`Color.kt` (solo usar, no reescribir), pantallas FT-08 (`ui/screens/rescuer/**`), Perfil salvo lo estricto, `AuthApi`/`SessionManager`/`KeystoreTokenStorage`, permisos Manifest (no añadir `CALL_PHONE`), `libs.versions.toml`, `gradle.properties`, `NewFrames/`, `New Frames 2.0/`, dependencias Gradle.

## 4. Diseño de lógica pura (testeable JVM)

- `EtapaPedido` + `TransicionesPedido.valida(de, a, rol)` → sellado `TransicionResultante`.
- `ProgresoEtapas.indice(etapa)` → 0..5 con correspondencia a `EstadosDeliveryOficiales`.
- `LogicaRecompensa.incrementar(actual, incremento) : Resultado<BigDecimal/String>` (positivo, total ≤ 99999.99, formato).
- `LogicaCalificacion.validar(estrellas, etiquetas, comentario) : List<String>` (sin envío si 0 estrellas y sin etiquetas; comentario ≤ 280; rechazo básico de contenido vacío).
- `LogicaReporte.validar(categoria, detalle)` (categoría obligatoria, detalle 1..280).
- `LogicaCancelacion.puedeCancelar(etapa)` → permitido / requiere confirmación / no disponible.
- `ClassificadorActivos.esActivo(etapa)` (R6).
- Máquina de pasos `PedidoPaso` con transiciones permitidas (patrón `RescuerPaso`).

## 5. Modo DEMO vs REAL

- `object PedidoFlowMode { val esBuildDemo = true }` (mismo patrón que `RescuerFeedSource.porDefecto(esBuildDemo = true)`), con selector explícito en `AuthGraph.pedidoSolicitante(context)`.
- DEMO: `DemoPedidoRepository` con fixtures etiquetadas (`esDemo=true`), controles de escenario visibles con badge DEMO.
- REAL: `ApiPedidoSolicitanteRepository` — publicar → `OrdersRepository.crearPedido`; el resto → `SinContrato` con mensajes honestos; nunca éxito simulado.

## 6. Stack

Cero dependencias nuevas. Photo picker: `ActivityResultContracts.PickVisualMedia` (androidx.activity ya presente). Llamada: `Intent.ACTION_DIAL`. Clipboard: API de Compose (aceptando warning de deprecación si aparece, o `LocalClipboardManager` según disponibilidad). Material icons extended ya incluido.

## 7. DoD

1. Gates 4 comandos con salida real (≥190 + nuevos tests FT-10, lint 0 errores).
2. Greps de cierre: sin `Santiago` en `src/main`, sin rutas CAPEND nuevas, sin logs con teléfono/CLABE.
3. Diff revisado: sin cambios en archivos protegidos fuera de permiso.
4. `Memoria.md`/`specs/README.md`/`CHECKLIST_PR.md` actualizados; Fase C reservada; informe §19 entregado.
