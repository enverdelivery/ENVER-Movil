# Especificación — FT-10 Flujo del solicitante: publicación → entrega → reporte → calificación

> Reglas de uso (AGENTS.md §3): spec antes del plan. Formato canónico `specs/_template.md`.
> Rector: `.specify/memory/constitution.md` + `AGENTS.md` + `Memoria.md` + `docs/ENVER_UI_BASELINE.md`.
> Fuente: encargo del propietario (2026-11-30). **Es autorización de producto**, no revisión externa.

---

## 1. Contexto y objetivo

- **Problema**: el wizard del solicitante termina en el paso 4 con un aviso local ("la publicación se habilitará cuando se integre el servidor") sin flujo posterior: no hay pantalla de éxito, ni espera, ni seguimiento, ni recepción, ni calificación, ni reporte, ni cancelación. "Mis pedidos activos" en Home está hardcodeado (`HomeScreen.kt:383-399`).
- **Objetivo**: flujo navegable completo en **modo DEMO** desde la publicación hasta la calificación y el reporte, con capa de repositorio que aísle DEMO de REAL y permita integrar el backend sin rehacer UI.
- **Fuera de alcance**: procesador de pagos; endpoints inventados (los CAPEND siguen prohibidos); cambios al contrato `POST /api/v1/orders` existente; rediseño de Home/Pedidos/Perfil fuera de lo estrictamente necesario; 5º tab; dependencias nuevas; commits/push/PR; firma de Fase C de FT-07/FT-08/FT-09.

### 1.1 Frames de referencia (`New Frames 2.0` — inventario verificado)

| Archivo | Composable frame | Pantalla FT-10 | Nota |
|---|---|---|---|
| `1. Frame80.kt` | `SearchInProgressScreen` | Espera "Buscando repartidor" | sin Scaffold en el frame → se integra con header/navbar globales |
| `2. Frame58.kt` | `LiveTrackingScreen` | Seguimiento con repartidor | "Santiago" es ejemplo, prohibido fijarlo |
| `3. Frame57.kt` | `DelivererPaymentScreen` | Datos de pago (transferencia/efectivo) | CLABE de ejemplo inválida (15 dígitos) → no copiar |
| `4. Frame84.kt` | `DeliveryAtDoorScreen` | Repartidor en la puerta / entrega | |
| `5. Frame85.kt` | `OrderReceptionScreen` | Confirmar recepción | |
| `6. Frame55.kt` | `RateExperienceScreen` | Calificación del repartidor | |
| `7. Frame57.kt` | `ReportOrderIssueScreen` | Reportar problema | **el "Frame 56" del encargo es en realidad este archivo (número 57) en la carpeta**; no existe `Frame56.kt` |

Los frames son guía provisional: sus headers/bottom bars duplican `EnverGlobalHeader`/`EnverBottomNavigationBar` y **NO** se copian; sus paletas se traducen a `ui/theme/Color.kt`; sus datos hardcodeados (Santiago, `#ENV-8930`, `$35.00`, `012 180 015489230`, horas fijas) **no** entran en código productivo.

## 2. Requisitos

| ID | Requisito |
|---|---|
| R1 | **Publicación REAL honesta**: el paso 4 llama a `OrdersRepository.crearPedido` (contrato existente `POST /api/v1/orders`). Éxito solo con 2xx del servidor que devuelva los datos necesarios; fallo/ambigüedad/conexión → mensaje honesto conservando `CreateOrderUiState` (sin reset). Sin doble publicación: botón bloqueado en vuelo + marca de publicación única por instancia del paso. Sin endpoints/DTO inventados. |
| R2 | **Publicación DEMO**: repositorio demo separado (`DemoPedidoRepository`) que no hace red; publicación simulada con datos etiquetados; indicador **DEMO** visible en las pantallas del flujo; pedidos demo y reales nunca se mezclan ni comparten listas. |
| R3 | **Pantalla de éxito de publicación**: check grande, texto «¡Pedido publicado con éxito!», transición automática ~2 s al seguimiento de espera; en DEMO el éxito se marca como simulado; regreso/back no reproducen la publicación (la publicación ocurre una sola vez, antes de la pantalla de éxito; temporizador solo navega). |
| R4 | **Frame 80 (espera)**: identificador del pedido si existe, artículos/descripción/presupuesto/recompensa, ubicación de entrega, estado `Buscando repartidor` ligado a dominio, explicación de espera, acciones «Aumentar recompensa» y «Cancelar pedido», acceso al seguimiento cuando haya repartidor. Sin temporizadores de avance. |
| R5 | **Aumento de recompensa**: incrementos sugeridos de $10 MXN + otro importe válido; muestra importe anterior, incremento y nuevo total; validación de incremento positivo dentro de límites (`ValidacionTarifa.esValida` del nuevo total); no muta en recomposición; DEMO actualiza el pedido local explícitamente; REAL solo con contrato aprobado → mientras tanto explica que no está disponible. La recompensa **es** la `tarifa`/gratificación actual (hoy no hay desglose precio/tarifa separado: se documenta esta arquitectura de un solo importe, §4). |
| R6 | **Home «Mis pedidos activos»**: lee la fuente de estado del flujo (no hardcodeo); definición de **activo** = estados `PUBLICADO`, `ACEPTADO`, `PRODUCTO_CONSEGUIDO`, `EN_CAMINO` (excluye `CANCELADO`, `COMPLETADO`); pedidos pendientes de aceptación no se presentan como asignados; la lista es por usuario y por modo (DEMO/REAL separados); visible al navegar entre secciones; sin listas contradictorias. |
| R7 | **Frame 58 (seguimiento)**: nombre dinámico del repartidor (del modelo del pedido), teléfono solo si existe y está disponible, ubicación de entrega, resumen del pedido, recompensa, estado y progreso de las 5 etapas, acciones: llamar, ver datos de pago, reportar, cancelar (según reglas). «Santiago» prohibido en productivo. |
| R8 | **Llamada**: `Intent.ACTION_DIAL` con `tel:`; sin permiso `CALL_PHONE`; valida teléfono utilizable; sin número → mensaje claro + acción deshabilitada; sin teléfonos completos en logs. |
| R9 | **Cinco etapas tipadas**: enum de dominio `EtapaPedido` con correspondencia documentada a `EstadosDeliveryOficiales` (PDF v3/FT-08). UI marca solo estados confirmados; acciones de «producto conseguido»/«en camino» pertenecen al repartidor (no se simulan en el solicitante); en DEMO existen transiciones controladas vía repositorio/escenario de prueba (controles visibles SOLO en DEMO, etiquetados); en REAL se muestra el último estado conocido con mensaje honesto si no hay mecanismo de actualización (sin polling/WebSocket/push inventados). |
| R10 | **Frame 57 (pago)**: consulta datos bancarios que el repartidor registró, si el repositorio/contrato lo permite; sin datos → "no disponibles"; efectivo sigue siendo válido; copiar dato con acción claria; distinción correcta CLABE / tarjeta / cuenta; titular cuando exista; sin logs ni exposición; DEMO solo con datos ficticios identificados (nunca datos reales del usuario); se elimina el texto «Paga directamente a Santiago al recibir»; explica que la transferencia se hace desde la app bancaria del solicitante y se verifica con el repartidor. |
| R11 | **Frame 84 (llegada)**: nombre dinámico, ubicación, 5 etapas, confirmación de llegada solo si hay señal válida del backend (si no, texto adaptado al último estado verificable), botón «Ya recibí mi pedido» → recepción; acceso al reporte. La llegada **no** completa la entrega. |
| R12 | **Frame 85 (recepción)**: dos opciones excluyentes («Sí, tengo todo en mis manos y en orden» / «No, hubo un problema con el pedido»); confirmación antes de cerrar; anti doble toque (marca en vuelo); DEMO completa transición local explícita; REAL solo con contrato → si no existe, conserva la solicitud y lo dice; éxito → calificación; problema → reporte (Frame 56/57-7) conservando pedido y contexto, sin marcar satisfactorio. |
| R13 | **Calificación**: 0–5 estrellas (etiqueta textual coherente), etiquetas predeterminadas seleccionables (entrega rápida, producto correcto, producto cuidado, …), comentario opcional con límite de longitud, validación (>=1 estrella o etiqueta para enviar), revisión/confirmación previa al envío; identidad del repartidor = pedido actual; moderación local básica sin afirmar cobertura total y sin servicios externos; sin asociar calificación de un pedido a otro (clave por pedido+usuario). DEMO guarda solo en repo demo; REAL solo con contrato, sin éxito simulado, reintentos sin duplicados (marca de envío por pedido), en fallo conserva puntuación/etiquetas/comentario. |
| R14 | **Éxito de calificación**: pantalla nueva con check grande y «¡Calificación enviada con éxito!», ~2 s → Home; el temporizador no envía ni repite nada; si el envío real no está disponible, no se muestra. |
| R15 | **Reporte (Frame 56 = `7. Frame57.kt`)**: reutilizable desde recepción/calificación/seguimiento; identificación del pedido; categoría obligatoria (lista de categorías del frame); descripción obligatoria con límite; evidencia fotográfica opcional con picker apropiado (`PickVisualMedia`), validación de MIME real + tamaño + errores de lectura; vista previa y retiro; envío con estado de carga y errores; pantalla de confirmación solo si el envío real tuvo éxito; DEMO prueba formulario+evidencia sin subir; REAL conserva formulario y dice que no está disponible sin contrato; sin logs de rutas/PII. |
| R16 | **Cancelación**: diálogo de confirmación + motivo (+ detalle cuando aplique); aviso de consecuencias posteriores a la aceptación sin inventar sanciones; reglas por estado (pendiente vs aceptado vs producto conseguido/en camino: requiere confirmación explícita y queda registrado); DEMO reversible/marcado como demo; REAL sin endpoint inexistente → conserva solicitud y dice que no está disponible; sin penalizaciones automáticas. |
| R17 | **Arquitectura**: interfaces de repositorio + modelos de dominio para las 12 capacidades de la §15 del encargo (publicar, consultar, listar, aumentar recompensa, aceptar, producto conseguido, en camino, llegada, confirmar recepción, calificar, reportar/evidencia, cancelar, datos bancarios) — como **capacidades deseadas**, no autorización para inventar rutas; DEMO y REAL estrictamente separados (mismo patrón que `RescuerFeedRepository`/`RescuerFeedSource`); una sola fuente de verdad de estado por usuario y modo; UI preparada para reemplazar DEMO→REAL sin rehacer pantallas. |
| R18 | **Seguridad**: sin logs de tokens/teléfonos completos/bancos/PII; aislamiento por cuenta (clave de cuenta del patrón `RescuerAccountKey` para el store demo); el solicitante no puede ejecutar transiciones propias del repartidor en REAL; validación de importes/comentarios/motivos/imágenes; sin acciones DEMO presentadas como reales; suite de seguridad FT-09 conservada. |
| R19 | **Pruebas** (§18 del encargo): transiciones válidas/inválidas; separación DEMO/REAL; publicación exitosa/fallida; doble publicación; aumento de recompensa; clasificación de activos; mapeo 5 etapas↔progreso; confirmación de recepción; calificación válida/comentario/reintento; reportes con/sin evidencia; cancelación por estado; aislamiento de usuarios; cero red desde repos demo. |
| R20 | **Mapas**: investigación documentada (`docs/ENVER_MAPS_EVALUATION.md`) de Google Maps Platform, MapLibre, OpenFreeMap + geocodificación/rutas; comparativa de costos/licencias/atención a México/privacidad/esfuerzo; **sin** añadir dependencia de mapas ni cambiar el mapa existente en este slice; recomendación queda pendiente de decisión. |
| R21 | **Verificación**: 4 gates del AGENTS §8 con salidas reales; `adb devices -l` registrado; informe final §19 (rama/git, archivos, tabla de estados, DEMO vs REAL, contratos, gates, mapas, riesgos, próximos pasos). |

## 3. Estados, transiciones y límites

### 3.1 Modelo tipado de etapas (dominio del solicitante)

```kotlin
enum class EtapaPedido { PUBLICADO, ACEPTADO, PRODUCTO_CONSEGUIDO, EN_CAMINO, ENTREGA_PENDIENTE, /* cierre */ COMPLETADO, CANCELADO }
```

| Etapa FT-10 | `EstadosDeliveryOficiales` (FT-08/PDF v3) | Progreso (etapa completada) |
|---|---|---|
| `PUBLICADO` | `Publicado` | 1 |
| `ACEPTADO` | `Aceptado` | 2 |
| `PRODUCTO_CONSEGUIDO` | (sin equivalente 1:1; el PDF lista `En camino` tras `Aceptado`) → corresponde a la acción del repartidor "recogió" | 3 |
| `EN_CAMINO` | `En camino` | 4 |
| `ENTREGA_PENDIENTE` | `Llegué`/`Esperando confirmación` | 5 (activa) |
| `COMPLETADO` | `Completado` | entrega cerrada |
| `CANCELADO` | — (cancel no está en la lista de 6; es estado terminal propio) | — |

Transiciones **válidas** (máquina pura, testeada): `PUBLICADO→ACEPTADO`, `ACEPTADO→PRODUCTO_CONSEGUIDO`, `PRODUCTO_CONSEGUIDO→EN_CAMINO`, `EN_CAMINO→ENTREGA_PENDIENTE`, `ENTREGA_PENDIENTE→COMPLETADO`; `*→CANCELADO` solo con reglas de cancelación §R16. Toda otra transición es inválida (se rechaza y se registra en resultado, sin excepción). El solicitante solo ejecuta: publicar, aumentar recompensa, confirmar recepción (`ENTREGA_PENDIENTE→COMPLETADO` vía decisión), calificar, reportar, cancelar. Aceptación/recogida/en camino/llegada = repartidor (DEMO: driver de escenario; REAL: backend).

### 3.2 Máquina de pantallas del subflujo (`PedidoPaso`)

```
PUBLICANDO → EXITO_PUBLICACION -(2s)→ ESPERA
ESPERA -(repartidor asignado)→ SEGUIMIENTO
SEGUIMIENTO → PAGO (consulta datos bancarios)
SEGUIMIENTO/ESPERA → REPORTE (contexto pedido conservado)
ESPERA/SEGUIMIENTO → CANCELACION (diálogo+motivo)
SEGUIMIENTO -(etapa ENTREGA_PENDIENTE)→ LLEGADA
LLEGADA -(Ya recibí mi pedido)→ RECEPCION
RECEPCION -(todo ok, confirmado)→ CALIFICACION → EXITO_CALIFICACION -(2s)→ (salir a lista/Home)
RECEPCION -(problema)→ REPORTE
CALIFICACION → REPORTE (enlace)
```

Host interno con `when(paso)` siguiendo el patrón `RescuerFlowHost`/`CreateOrderFlowScreen` (sin NavHost nuevo, sin bottom bar propia).

### 3.3 Fuentes de estado (una por usuario y modo)

- `PedidoSolicitanteStore`: estado en memoria por cuenta (clave tipo `RescuerAccountKey`), contiene `pedidosActivos`, `pedidoEnSeguimiento` y flags anti-doble (publicado/enviado/envío calificación).
- `PedidosLocalState` existente (lista `OrderItem` de historial demo) **no se rompe**: los pedidos publicados por FT-10 se agregan además allí para no vaciar la pestaña Historial (mismo origen, sin contradicción) — o se documenta su migración si el diff lo requiere.
- DEMO y REAL nunca comparten colecciones.

## 4. Arquitectura y contratos

**Capas existentes que se reutilizan** (sin DI, sin ViewModel nuevo — constitución §A.6):

```
data/pedido/PedidoSolicitanteModels.kt   (nuevo) modelo dominio + EtapaPedido + resultados
data/pedido/PedidoSolicitanteRepository.kt(nuevo) interface única + resultado sellado
data/pedido/DemoPedidoRepository.kt      (nuevo) impl DEMO en memoria por cuenta
data/pedido/ApiPedidoSolicitanteRepository.kt (nuevo) impl REAL → OrdersRepository (publish)
                                             + resto: Resultado.SinContrato (sin endpoint inventado)
ui/screens/pedido/*.kt                   (nuevos) pantallas + lógica pura
AuthGraph: pedidoSolicitante(context) + modo (mismo patrón rescuerFeedSource)
MainScaffold: sección PEDIDOS con sub-modo LISTA ⇄ FLUJO (análogo a ModoInicio)
```

**Dinero (hallazgo del código)**: hoy existe **un solo importe** (`tarifa`, `CreateOrderUiState:82`) etiquetado "Gratificación al compañero" y "Pago total al recibir" en el paso 4; **no hay** separación precio/tarifa/servicio. FT-10 NO introduce desglose inventado: la "recompensa" = `tarifa`; el "presupuesto" mostrado = misma cifra documentada como un solo importe (nota visible). Cualquier desglose futuro requiere spec aparte.

**Contratos existentes vs pendientes**:

| Operación | Contrato | FT-10 |
|---|---|---|
| Publicar pedido | `POST /api/v1/orders` (implementable, hoy 503) | REAL conectado con manejo honesto |
| Consultar estado/detalle/lista `GET /orders`, `/orders/{id}`, `/orders/mine` | **CAPEND** | REAL: último estado conocido + mensaje honesto; sin polling |
| Aumentar recompensa | **no existe** | REAL: no disponible (explicado); DEMO: local |
| Aceptar/recoger/en camino/llegar | transiciones **CAPEND** | DEMO driver; REAL solo lectura |
| Confirmar recepción | **no existe** | DEMO local; REAL no disponible |
| Calificar `POST /orders/{id}/rating` | documentado implementable (FT-07 #17) pero **sin gancho/503** | REAL: solo con contrato aprobado → hoy marcado no disponible, sin éxito simulado |
| Reportar + evidencia (`media/presign` CAPEND) | **no existe** | DEMO local; REAL no disponible |
| Cancelar `POST /orders/{id}/cancel` | **CAPEND** | DEMO local reversible; REAL no disponible |
| Datos bancarios del repartidor | no existe (solo store local cifrado del propio repartidor, **no legible por otra cuenta**) | REAL: no disponibles; DEMO: fixtures ficticios etiquetados |

**Prohibido**: invocar `rescuer-enrollment`, `rescuer-status`, `active-role`, `assigned-to-me`, `/users/me`, `/media/presign`, `GET /orders*` en `src/main`.

## 5. Criterios de aceptación

- **CA1**: En DEMO, publicar desde el paso 4 → pantalla éxito «¡Pedido publicado con éxito!» → ~2 s → Frame 80 con el pedido (título/recompensa/ubicación del formulario), etiqueta DEMO visible; back desde éxito no publica dos veces.
- **CA2**: En REAL, con backend 503/error, el paso 4 muestra el mensaje honesto de `OrdersRepository`, conserva el formulario y **no** navega al éxito; el botón no se puede pulsar dos veces en vuelo.
- **CA3**: Aumento de recompensa: $10 sugerido u otro importe; UI muestra anterior + incremento + total; inválido (≤0, no numérico, total > `99999.99`) bloqueado; recomposición no suma; en REAL el botón explica no disponible.
- **CA4**: Home muestra los pedidos activos reales del store (no "0 activos" hardcodeado) y se actualiza al publicar/cancelar/completar; demo y real no se mezclan; cambiar de cuenta limpia/aisla.
- **CA5**: Seguimiento muestra datos del modelo (nombres del pedido, no Santiago); 5 etapas reflejan solo estados confirmados; en DEMO un driver de escenario (visiblemente DEMO) avanza etapas; en REAL sin contrato se ve el último estado + aviso honesto.
- **CA6**: `ACTION_DIAL` abre el marcador con el número; sin teléfono → mensaje + botón deshabilitado; ningún log contiene teléfono completo.
- **CA7**: Pago muestra datos solo si el repo los devuelve; DEMO con fixtures ficticios etiquetados; REAL sin datos dice "no disponibles"; texto «Paga directamente a Santiago al recibir» ausente.
- **CA8**: «Ya recibí mi pedido» → recepción → confirmar (anti doble toque) → calificación; opción problema → reporte con el pedido conservado; la llegada sola no completa la entrega.
- **CA9**: Calificación: 0–5 estrellas + etiquetas + comentario (con límite) validada; confirmación previa; éxito real o DEMO según modo; en fallo REAL se conserva lo escrito; pantalla éxito calificación solo tras envío real/DEMO exitoso; ~2 s → Home.
- **CA10**: Reporte: categoría+descripción obligatorias; foto con MIME/tamaño validados (sin confiar en extensión); DEMO sin subida; REAL sin contrato conserva formulario con aviso; confirmación solo si hubo éxito.
- **CA11**: Cancelación con diálogo+motivo, reglas por estado, sin sanciones inventadas, DEMO reversible, REAL no disponible explicado.
- **CA12**: Greps: sin `Santiago` en `src/main` (salvo comentarios de frames que no compilan); sin rutas CAPEND; sin logs con teléfono/CLABE; sin dependencias nuevas.
- **CA13**: Gates 4 comandos en verde con ≥190 tests (FT-09) + los nuevos de FT-10.

## 6. Plan de pruebas

- Unitarias nuevas (`app/src/test/.../pedido/`): máquina de etapas (válidas/inválidas), repo demo vs api (separación, cero red en demo), publicación (éxito/error/doble toque), recompensa (límites, no mutación en recomposición vía lógica pura), clasificación de activos, mapeo etapas↔progreso visual, recepción, calificación (validación/reintento/clave por pedido), reporte (con/sin evidencia, MIME), cancelación por estado, aislamiento por cuenta.
- Integración con servidor simulado: la suite existente `EnverApiV1IntegrationTest` ya cubre el contrato de publicación; se conserva.
- Compose/UI: **pendiente** si la infraestructura no existe (no se inventa setup de ui-test sin aprobación) → se declara.
- Gates: `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`; `adb devices -l`.

## 7. Riesgos, límites y deuda

- **Backend 503**: el flujo REAL de publicación fallará en producción hoy → es el comportamiento esperado y honesto; el recorrido completo es DEMO.
- **Alcance grande**: 10+ pantallas; se implementa incrementalmente en bloques con gates intermedios para no dejar la rama rota.
- **Preservación visual**: las pantallas nuevas se adaptan al tema ENVER; Home/Pedidos/Perfil solo cambian en lo estricto (bloque de activos + hosting del subflujo).
- **Frames**: guía provisional; textos del encargo («¡Pedido publicado con éxito!», «¡Calificación enviada con éxito!») tienen prioridad sobre los textos de los frames.
- **Mapas**: sin decisión todavía; no se añade dependencia (R20).
- Fase C de este CHECKLIST queda reservada hasta evidencia + revisión humana.

## Aprobación

| Estado | Revisor | Fecha | Evidencia |
|---|---|---|---|
| Aprobada (Fase A) | Autorización de producto del usuario (encargo 2026-11-30) | 2026-11-30 | Encargo completo en conversación; no es revisión externa de seguridad |
