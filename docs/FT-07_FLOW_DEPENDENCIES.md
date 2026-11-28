# FT-07 — Matriz de dependencias de flujos (Solicitante / Repartidor)

> **Fecha**: 2026-11-25 · **Estado**: documento de preparación (no implementa código).  
> **Fuentes**: PDF `ENVER_Modulos_Endpoints_Movil_Backend_Actualizado_v3_FINAL.pdf`; greps en `app/src/main`; specs/docs del repo.  
> **Regla**: no se asumen estados de pedido oficiales salvo texto de contrato; no se inventan pantallas.

---

## 1. Criterio de columnas

| Columna | Significado |
|---|---|
| **Endpoint** | Ruta exacta del PDF v3 (si existe en el contrato) |
| **Contrato request** | ¿El cuerpo/verbos están confirmados en PDF? |
| **Contrato response** | ¿Se conoce el shape lo suficiente para la UI? |
| **Código en app** | Método de red en `src/main` (hoy: solo auth, 0 de estos 18) |
| **UI actual** | Pantalla hoy (demo/local o inexistente) |
| **Estado FT-07** | implementable / CAPEND contrato / pendiente aprobación / infra |
| **Evidencia que falta** | Qué hay que recibir o verificar para desbloquear |

**Estados oficiales de delivery (PDF, únicos verificados):**  
`Publicado → Aceptado → En camino → Llegué → Esperando confirmación → Completado`  
**No** es estado oficial del contrato: “producto comprado”, “Enviado”, “Entregado” como sinónimos libres — no usar en UI/API hasta confirmar.

---

## 2. Flujo SOLICITANTE

| Paso de flujo | Endpoint | Contrato request | Contrato response | Código | UI actual | Estado | Evidencia que falta |
|---|---|---|---|---|---|---|---|
| Crear pedido | `POST /api/v1/orders` | **Sí** — body exacto PDF: `selectedCategory, orderTitle, specialInstructions, tarifa, deliveryTime, mediaId` | 2xx suficiente si no se lee el recurso; body de éxito **no** obligatorio hoy | **No** | Paso 4 publica **local** (honesto: “se habilitará cuando se integre el servidor”) | **implementable** (request) + **infra** (POST→503) | Tras Fase A+B: implementar. E2E real: que POST deje de 503 |
| Consultar pedidos propios | `GET /api/v1/orders/mine` | — (GET) | **No** — envoltorio desconocido (array vs paginado) | **No** | Pedidos = `PedidosLocalState` demo | **CAPEND contrato** (+ GET real=401 sin token) | Envoltorio + campos de `OrderItem` en listado |
| Abrir detalle | `GET /api/v1/orders/{id}` | — | **No** — shape de detalle | **No** | `ArticleDetailScreen` por `SampleArticles` (demo) | **CAPEND contrato** | Schema de detalle |
| Consultar estados | (misma lectura de detalle/lista; **no** hay endpoint `/status` en PDF) | — | — | **No** | Sin UI de estados de pedido | **CAPEND** (depende de #5/#6/#8) | Definición de campo de estado en response; mapeo a etiquetas UI |
| Cancelar | `POST /api/v1/orders/{id}/cancel` | **Parcial** — ruta sí; **cuerpo de motivo sin confirmar** | Parcial | **No** | Sin botón cancelar | **CAPEND contrato** | Campo de motivo (nombre, obligatoriedad) + codes de éxito/error |
| Confirmar recepción | `POST /api/v1/orders/{id}/confirm-completion` | **No** (body vacío?) — es transición de delivery en el PDF | Parcial | **No** | No existe | **CAPEND contrato** | ¿Body vacío?; quién lo llama (¿solicitante o servidor?) |
| Calificar | `POST /api/v1/orders/{id}/rating` | **Sí** — `{"score":<int>,"comment":<str>}` | 2xx si no se lee recurso | **No** | No existe UI rating | **implementable** (request) + **sin gancho UI** hasta pedido **Completado** accesible (#5/#8) + **infra** POST=503 | Contrato de listado/detalle para mostrar el CTA; server real 2xx |

### 2.1 Mapeo wizard → body `POST /orders` (verificado en código)

| Campo PDF | Origen en la app hoy | Notas |
|---|---|---|
| `selectedCategory` | `CreateOrderUiState.selectedCategory` (default `"Comida"`; chips Papelería/Comida/Tecnología/Otros) | Coincide con valores del contrato de ejemplo |
| `orderTitle` | `CreateOrderUiState.orderTitle` (obligatorio en Paso 1) | |
| `specialInstructions` | `CreateOrderUiState.specialInstructions` (obligatorio Paso 1) | |
| `tarifa` | `CreateOrderUiState.tarifa` (**string** sanitizada; `ValidacionTarifa`) | PDF ejemplo `"30"` string — alinear envío a string, no number, salvo contrato diga lo contrario |
| `deliveryTime` | `CreateOrderUiState.deliveryTime` — títulos UI: `"Ahora"`, `"Hoy más tarde"`, … (`TimeOption.title`) | PDF ejemplo `"Ahora"` — **coincide** con una opción; validar con backend si admite solo ese vocabulario |
| `mediaId` | **No existe** en el wizard | Enviar **`null`** hasta que `POST /media/presign` esté implementado (CAPEND + S3). **Nunca** enviar `photoPath` ni `imageResId` |
| *(prohibidos)* | `photoPath`, `imageResId` | Solo locales; no van al backend (R2) |

**Validación previa al envío (ya en UI Paso 1–3, reutilizar):** título no vacío, detalles no vacío, `isValidTarifa`, `deliveryTime != null`, y si `=="Hoy más tarde"` hora futura válida. Sin esos gates → no disparar la petición.

---

## 3. Flujo REPARTIDOR

| Paso de flujo | Endpoint | Contrato request | Contrato response | Código | UI actual | Estado | Evidencia que falta |
|---|---|---|---|---|---|---|---|
| Consultar pedidos disponibles | `GET /api/v1/orders` (feed; el PDF no lista un `/available` aparte) | — | **No** — envoltorio + semántica “disponibles vs todos” no confirmada | **No** | Home muestra `SampleArticles` (demo solicitante) | **CAPEND contrato** | Envoltorio; filtrado de disponibles; rol en server |
| Consultar elegibilidad Rescatista | `GET /api/v1/users/me/rescuer-status` (+ `activeRole` ≠ elegibilidad) | — | **No** — campos de respuesta | **No** | Perfil: modo estático «Próximamente»; sin acción | **CAPEND contrato** | Schema de `rescuer-status`; regla de elegibilidad |
| Aceptar pedido | `POST /api/v1/orders/{id}/accept` | **Parcial** — ¿body vacío? sin confirmar | Parcial | **No** | No existe | **CAPEND contrato** (+ infra POST=503) | Body exacto + codes; condición de elegibilidad del server |
| Consultar asignados | `GET /api/v1/orders/assigned-to-me` | — | **No** — envoltorio | **No** | No existe | **CAPEND contrato** | Envoltorio + campos |
| Iniciar entrega | `POST …/start-delivery` | **Parcial** (¿body?) | Parcial | **No** | No existe | **CAPEND contrato** | Body + codes |
| Registrar llegada | `POST …/arrive` | **Parcial** | Parcial | **No** | No existe | **CAPEND contrato** | Body + codes |
| Pedir confirmación final | `POST …/request-completion` | **Parcial** | Parcial | **No** | No existe | **CAPEND contrato** | Body + codes |
| Confirmación de recepción | `POST …/confirm-completion` | **Parcial** | Parcial | **No** | No existe | **CAPEND contrato** | ¿Quién lo invoca en el flujo de producto? |
| Calificación del pedido | (igual que solicitante #17) | Sí `{score,comment}` | 2xx | **No** | No | implementable + sin UI | Ver solicitante |

### 3.1 Notas de producto / UI

- **No existen** specs, capturas ni diseños de pantallas de seguimiento/repartidor en el repo (búsqueda: `*repartidor*`, `*seguimiento*` en specs → 0; `docs/**/*.{png,jpg}` → solo drawables de artículos/launcher).  
- **No crear** pantallas nuevas de tracking hasta entregar diseño (límite del usuario).  
- Terminología abierta `Rescatista`/`repartidor` (Memoria pendiente #10) — no unificar sin decisión.  
- Home “Necesito / Quiero repartir” hoy solo cambia `selectedTab`, no consume API de delivery.

---

## 4. Resumen de bloqueos (contrato vs infra)

| Bloqueo | Afecta | Tipo |
|---|---|---|
| Envoltorio de listados/detalle | Solicitante: mine/detalle/estados; Repartidor: feed/asignados | **Contrato** |
| Body de cancel + motivo | Solicitante cancelar | **Contrato** |
| Body de 5 transiciones delivery (+ elegibilidad) | Todo el flujo repartidor | **Contrato** |
| Schema `users/me*`, `rescuer-status`, `active-role` | Perfil/rol/elegibilidad | **Contrato** |
| Response `media/presign` + S3 | `mediaId` real en create | **Contrato + infra** |
| Revisión módulo 010 enrollment | Alta repartidor | **Aprobación** |
| POST `orders`/`rating`/… = 503 | E2E de create/rating/accept… | **Infraestructura** |
| GET protegidos = 401 sin token | Sondeo sin sesión | **Esperado** (no es defecto) |
| Sin diseños de UI de seguimiento | Pantallas nuevas | **Producto/diseño** |
| Fase A + Fase B sin firmar | Cualquier código de producción FT-07 | **SDD** |
