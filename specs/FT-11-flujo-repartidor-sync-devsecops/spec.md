# Especificación — FT-11 Flujo del repartidor: sync con solicitante + disponibilidad/notificaciones + DevSecOps verificable

> Reglas de uso (AGENTS.md §3): spec antes del plan. Formato canónico `specs/_template.md`.
> Rector: `.specify/memory/constitution.md` + `AGENTS.md` + `Memoria.md` + `docs/ENVER_UI_BASELINE.md`.
> Fuente: encargo del propietario (2026-12-01). **Es autorización de producto**, no revisión externa.

---

## 1. Contexto y objetivo

- **Proroblema**: el flujo del repartidor (FT-08) termina en un detalle estático sin acciones (`RescuerOrderDetailScreen` no ejecuta transiciones) y su feed lee fixtures propios (`RescuerFeedRepository`) desconectados del pedido publicado por el solicitante (FT-10): no hay ciclo compartido, ni seguimiento operativo del repartidor (frames 134/215–219), ni cierre (220/221), ni reputación (111), ni cancelación del repartidor (226–228); tampoco hay notificaciones de nuevas solicitudes ni permiso `POST_NOTIFICATIONS`.
- **Objetivo**: (1) los dos roles operan sobre el **mismo pedido** de `DemoPedidoRepository` con máquina de estados compartida y roles explícitos; (2) flujo navegable del repartidor fiel a `NewFramesRepartidor` (aceptar → conseguir → en camino → entrega → espera de confirmación → cierre → reputación/cancelación); (3) disponibilidad "en guardia" + notificaciones DEMO locales honestas; (4) verificación DevSecOps ejecutada (gates, secretos, permisos, auditoría) y matriz de evaluación sin porcentajes inventados.
- **Fuera de alcance**: endpoints nuevos (CAPEND intactos); push real/FCM (sin secretos); servidor real de sync (la "sync" es memoria local en una instalación DEMO: se documenta, no se afirma entre dispositivos); stats/puntuación inventadas (98.5 %, Nivel 4, 4.9, % OWASP total); dependencias nuevas; commits/push/PR; firma de Fase C; rediseño de Home/Perfil/Login; 5º tab.

### 1.1 Frames de referencia (`NewFramesRepartidor` — inventario verificado, sin Frame213 ni Frame208)

| Archivo | Pantalla FT-11 | Fuente (texto literal) |
|---|---|---|
| `5. Frame213.kt` (en `NewFrames/`) | Feed "Quiero repartir" = `RescuerHomeScreen` FT-08 | ya implementado; aquí se cambia su fuente DEMO al repo compartido |
| `Frame113.kt` | Detalle disponible → «Tomar este rescate» | "MISIÓN DE RESCATE", "Tomar este rescate ($45 MXN)" |
| `Frame134.kt` | Tracking etapa ACEPTADO | CTA «Comenzar a conseguir producto», "Pedido asignado" |
| `Frame215.kt` | Tracking CONSIGUIENDO | CTA «Ya tengo el producto», "Consiguiendo producto" |
| `Frame216.kt` | Tracking PRODUCTO_CONSEGUIDO | CTA «Ir al punto de entrega», "Producto conseguido" |
| `Frame218.kt` | Tracking EN_CAMINO | CTA «Llegué al salón», "En camino al punto" |
| `Frame217.kt` | Tracking LLEGUE | CTA «Pedido entregado», "Llegaste al punto de entrega", "Reportar problema en puerta" |
| `Frame219.kt` | Tracking ESPERANDO_CONFIRMACION | "Esperando confirmación", botón temporal «Ir a entrega completada» |
| `Frame220.kt` | Cierre | "MISIÓN CUMPLIDA", «VOLVER A VER PEDIDOS», «Ver detalle de pedido» |
| `Frame221.kt` | Detalle completado | "MISIÓN CUMPLIDA", timeline, «Ir a mis pedidos» |
| `Frame111.kt` | Reputación | reglas +40/+30/+20/−10/−25 literales, anillo de puntos |
| `Frame226.kt` | Cancelar: motivos | 5 motivos literales + comentario (obligatorio en "Otro motivo") |
| `Frame228.kt` | Cancelar: confirmación | «¿Cancelar este pedido?», «Sí, cancelar pedido» |
| `Frame227.kt` | Cancelar: listo | "CANCELACIÓN COMPLETADA", «Volver a pedidos» |
| `Frame222–225.kt` | Historiales (fuera de alcance de este slice salvo mínimos) | se documentan, no se implementan |

Los frames usan `EnverPalette` ajena y datos hardcodeados (Alex Martínez, #ENV-8930, $45, "Tec") → se traducen a la identidad ENVER actual y a datos del modelo; headers/bottom bars del frame NO se copian.

## 2. Requisitos

| ID | Requisito |
|---|---|
| R1 | **Máquina compartida con roles**: nuevo `EtapaPedido.CONSIGUIENDO` (tras ACEPTADO); `TransicionesPedido` valida por etapa **y rol**: transiciones del repartidor (aceptar, consiguiendo, producto, en camino, llegada, entregar) solo con `REPARTIDOR`; `ESPERANDO_CONFIRMACION→COMPLETADO` y `ENTREGA_PENDIENTE→COMPLETADO` solo con `SOLICITANTE` (el repartidor **nunca** completa sin confirmación del solicitante); transiciones fuera de orden bloqueadas con motivo. |
| R2 | **Sync sobre el mismo pedido**: el feed DEMO del repartidor lista los `PUBLICADO` de `DemoPedidoRepository` (mismo repo/store que el solicitante, `revision` para UI); aceptar asigna `idRepartidor` actual; toda mutación del repartidor se refleja en la UI del solicitante vía repo→store (patrón FT-10 `refrescar`); sin pedidos duplicados. |
| R3 | **Detalle 113**: información real del modelo (categoría, artículos, ganancia, solicitante si existe, ubicación, tiempo) + CTA «Tomar este rescate» → `aceptar`; error honesto si ya fue tomado/estado inválido; etiqueta DEMO visible; datos hardcodeados del frame (Valeria M., 4.8, 32 pedidos, $45, ruta 180 m) **no** se inventan: se muestran solo los que existen en el modelo. |
| R4 | **Seguimiento consolidado (134/215/216/218/217/219)**: UNA pantalla que cambia hero/CTA por etapa con `PedidoTimeline` (5 pasos, componente compartido del solicitante); CTA exactos por etapa; anti doble toque (marca en vuelo); errores honestos; en ESPERANDO_CONFIRMACION el botón «Ir a entrega completada» queda **deshabilitado** con nota "esperando confirmación del solicitante" (cumple R1: el repartidor no completa); estado CANCELADO muestra quién canceló y el motivo si existe. |
| R5 | **Cierre 220 + detalle 221**: al llegar a COMPLETADO (confirmación del solicitante) el repartidor ve «MISIÓN CUMPLIDA» con resumen real (tarifa, solicitante si existe) + «VOLVER A VER PEDIDOS» y «Ver detalle de pedido» (221 con timeline real). |
| R6 | **Reputación 111 sin inventar**: motor puro `ReputacionRepartidor` que **deriva** del conjunto de pedidos asignados (idempotente por construcción): entregas completadas (+30 producto confirmado; +20 si `estrellas==5`), cancelaciones por repartidor (−10, **0** si motivo justificado "Producto no disponible"), tasa de cumplimiento = completados/(completados+cancelaciones) o `—` sin denominador; reglas del frame (+40 a tiempo, −25 abandono) se listan como informativas **sin calcularlas** (no hay timestamps/abandono en el modelo); anillo animado sobre puntos reales; "Últimos rescates" = pedidos completados reales; sin "Nivel 4", "98.5 %", "4.9" ni stats ficticias. |
| R7 | **Cancelación del repartidor (226/228/227)**: motivos literales del frame; comentario obligatorio solo en «Otro motivo» (≤140); confirmación previa; solo con `idRepartidor` asignado y etapa ∈ {ACEPTADO, CONSIGUIENDO, PRODUCTO_CONSEGUIDO}; registro `motivoCancelacion` + `canceladoPor=REPARTIDOR` visibles para ambos roles; salida «Volver a pedidos». |
| R8 | **Disponibilidad ≠ pedido**: `enGuardia` (persistido en `KeystoreRescuerStore`) controla si se **avisa** de nuevas solicitudes; aceptar un pedido no depende de en guardia; desactivación sigue bloqueada sin verificar entregas activas (FT-08 R10–R11 intacto). |
| R9 | **Notificaciones DEMO locales**: permiso `POST_NOTIFICATIONS` en Manifest + request runtime al activar disponibilidad (API 33+; denegado → sigue funcionando sin avisos, dicho en UI); al `publicar` con enGuardia → notificación local etiquetada **DEMO** ("Nueva solicitud disponible (DEMO)"), dedup por id de pedido, tap → abre la app en «Quiero repartir» (deep link por extra en `MainActivity`); sin FCM/secrets; arquitectura REAL documentada. |
| R10 | **Solicitante ve el otro rol**: etiquetas de estado para CONSIGUIENDO; `pasoInicial`/`avanzarDemo` del host solicitante actualizados (incluye CONSIGUIENDO y ruta detallada LLEGUE→ESPERANDO); al cancelar el repartidor, el solicitante ve estado CANCELADO + motivo + quién; recepción habilitada en ESPERANDO_CONFIRMACION y ENTREGA_PENDIENTE. |
| R11 | **DevSecOps verificable**: 4 gates ejecutados con salida real (`compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`); greps de cierre (secretos en diff, logs, CAPEND); permisos del Manifest auditados; CI real (`ci.yml`) citado; auditoría actualizada en `docs/DEVSECOPS_AUDIT.md`; matriz de evaluación con respuestas honestas (sin % de seguridad ni cumplimiento OWASP total inventados). |
| R12 | **Pruebas**: suite nueva con los casos del §16 del encargo + ciclo completo publicar→aceptar→…→confirmar→calificar + negativos (rol equivocado, doble toque, cancelar sin asignación, completar sin confirmación), totales ≥20, ejecutadas de verdad. |
| R13 | **Sin dispositivos**: `adb devices -l` vacío → se declara; se dejan preparados los comandos PowerShell para instrumentadas cuando haya equipo. |

## 3. Fuera de alcance (confirmado)

Historiales 222–225, meta semanal 223, datos bancarios 208 (ya en FT-08), push real, sync entre dispositivos, endpoints, dependencias, cambios de Gradle/tema/navegación base, commits/PR.

## 4. Arquitectura y decisiones

- **Fuente única**: `DemoPedidoRepository` (proceso) + `PedidoSolicitanteStore` (por cuenta, `revision`). El repartidor reutiliza ambos vía `AuthGraph`; NO se crea un segundo repo de pedidos.
- **Asignación**: campo nuevo `idRepartidor: String?` en `PedidoSolicitante` (identidad de cuenta); `nombreRepartidor` conserva el valor DEMO de visualización (patrón FT-10).
- **Campos aditivos** (`nombreSolicitante`, `motivoCancelacion`, `canceladoPor`, `estrellas`, `idRepartidor`) con defaults → compatibles con tests FT-10.
- **Reputación derivada** (no event-sourcing): imposible duplicar puntos por doble toque.
- **Feed DEMO** = `listarDisponibles()` del repo compartido mapeado a `PedidoRepartidor` (mapper puro testeable); fixtures FT-08 dejan de listarse en DEMO (el feed REAL sigue `SinContrato`); `RescuerFeedRepository` se conserva para REAL.
- **Reporte "en puerta" (frame 217)**: diálogo honesto "sin contrato aprobado" (no se simula envío).

## 5. Riesgos

| Riesgo | Mitigación |
|---|---|
| Romper tests FT-10 (máquina de estados) | corregir/actualizar solo lo que la nueva matriz exige; ejecutar suite completa y revisar cada rojo |
| Doble toque en CTA | marca en vuelo local + validación de transición en repo (2ª llamada → Error honesto) |
| Notificación sin permiso | check por API level + resultado del request; nunca crashear |
| Inventar stats | motor solo lee campos existentes; reglas no derivables listadas como informativas |
| Mezclar fixtures con pedidos compartidos | DEMO feed = solo repo compartido; etiquetas `esDemo` en tarjetas |

## 6. Criterios de aceptación

Ciclo completo navegable en una instalación (publicar → notificación → aceptar → 5 pasos → confirmación del solicitante → cierre → reputación) con roles respetados; cancelación del repartidor registrada y visible en el solicitante; suite ≥20 en verde; 4 gates reales; docs/cierre actualizados; sin commits.
