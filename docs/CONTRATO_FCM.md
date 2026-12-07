# CONTRATO FCM — registro de tokens y emisión de push (PROPUESTO)

> **Estado:** PROPUESTO / NO IMPLEMENTADO en backend. La guía vigente
> (`GuiaEnver/GUIA_INTEGRACION_BACKEND_ANDROID.md`, 21 endpoints) **no**
> documenta notificaciones push. Este documento define el mínimo necesario
> para que el lado Android ya preparado (servicio, token, deep-link) pueda
> operar cuando el backend lo habilite. **No se llama a estas rutas desde
> el código hasta que el propietario las confirme.**
>
> **Actualización 2026-12-04:** el deep-link Android de pedido **sí
> reconsulta** `GET /orders/{id}` al recibir el push (ver §3) — es el único
> punto del flujo de push que ya consume una ruta existente de la guía.
> El **registro/revocación de token** y el **emisor server-side** siguen
> **NO IMPLEMENTADOS** (§1, §2, §3).

## 1. Por qué falta push real

| Componente | Estado (2026-12-04) |
|---|---|
| SDK Android FCM (`firebase-messaging` + BOM) | **listo en el repo** |
| Servicio `EnverFirebaseMessagingService` | **listo** (token + `data` + notificación + deep-link) |
| Deep-link → reconsulta `GET /orders/{id}` | **listo en el repo** (2026-12-04: `MainScaffold` consulta y abre el flujo con estado real; ver §3) |
| `app/google-services.json` | **ausente** (proyecto Firebase del propietario) |
| Endpoint de registro/revocación de token | **no existe en la guía** — NO IMPLEMENTADO |
| Emisor server-side al crear `Publicado` | **no existe** — NO IMPLEMENTADO |

## 2. Registro de token (Android → backend)

**Endpoint propuesto** (confirmar path/shape antes de implementar cliente):

```
POST /api/v1/devices/fcm
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "token": "<FCM registration token>",
  "platform": "android",
  "appVersion": "1.0"
}
```

- **201/200:** token asociado al usuario de la sesión (y al device id si el
  backend lo genera).
- **401:** sesión inválida → el cliente debe reintentar tras login.
- El token FCM **puede rotar**; el cliente debe re-registrar en `onNewToken`.

**Revocación** (logout o cambio de cuenta):

```
DELETE /api/v1/devices/fcm/{token}
Authorization: Bearer <accessToken>
```

- **204:** eliminado. **404:** idempotente (ya no existía).

### Asociación usuario↔token

- El backend debe vincular `token` al `sub` del JWT (o al `id` de usuario).
- Un mismo usuario puede tener N tokens (N dispositivos).
- Un token pertenece a **un** usuario a la vez (último login gana).

## 3. Emisión de push (backend → FCM)

Al crear un pedido (`POST /api/v1/orders` → estado `Publicado`), el backend
debe enviar un mensaje **data** (y opcionalmente notification) a los tokens
de usuarios con rol/activeRole rescatista elegible (o a todos si no hay
filtrado de elegibilidad aún).

### Payload `data` mínimo (ya interpretado por Android)

| Clave | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `type` | string | no | `new_order` \| `order_update` (default `order_update`) |
| `orderId` | string | **sí** | UUID del pedido; sin él el push se ignora |
| `role` | string | no | `rescuer` \| `requester` (default `rescuer`) |
| `title` | string | no | fallback si no hay `notification` |
| `body` | string | no | idem |

Ejemplo:

```json
{
  "data": {
    "type": "new_order",
    "orderId": "3f0a…",
    "role": "rescuer",
    "title": "Nuevo auxilio cerca",
    "body": "Cafetería · $50"
  }
}
```

### Deep-link (tap)

| `role` | Comportamiento Android (actualizado 2026-12-04) |
|---|---|
| `rescuer` | Abre en sección «Quiero repartir» (`EXTRA_IR_REPARTIDOR`); si el push traía `orderIdPush`, el feed lo reconsulta y abre el subflujo del pedido si aparece (`RescuerFlowHost`/`RescuerHomeScreen`) |
| `requester` | Abre en sección «Pedidos» (`EXTRA_ORDER_ID` + `pushRole`) y **reconsulta `GET /orders/{id}`** (`consultarEstado` en `MainScaffold`): con estado → abre `PedidoFlowHost` con el estado **REAL**; sin sesión → no consulta (lista muestra estado de sesión); error/503 → mensaje honesto en la lista (`PedidosScreen.mensajeExterno`), **sin inventar etapa** |

El deep-link reutiliza **solo** rutas ya existentes de la guía
(`GET /orders/{id}`); no se inventa ruta de detalle nueva. La navegación
al detalle desde la lista seguirá abriéndose con la respuesta de esa
reconsulta (o con el pedido del feed), no con datos del push.

## 4. Configuración Firebase (propietario)

1. Consola Firebase → proyecto ENVER → Android app `com.uttt.enverdelivery.app`.
2. Descargar `google-services.json` → colocar en `app/` (ya en `.gitignore`).
3. Habilitar **Cloud Messaging**; el plugin `google-services` se aplica solo
   si el archivo existe (build sin él sigue verde).
4. Server key / service account **solo en el backend**, jamás en la app.

## 5. Límites honestos (no declarar operativo sin evidencia)

- Sin `google-services.json`: Firebase no se inicializa; el servicio no corre.
- Sin endpoint de registro: el token solo vive en `FcmTokenStore` local.
- Sin emisor server: no hay push entrante; el **polling REAL** sigue siendo
  el mecanismo activo de sincronización multidispositivo.
- Backend en **503** (`temporarily_unavailable`) en las rutas de negocio
  (2026-12-04): la reconsulta `GET /orders/{id}` del deep-link **tampoco es
  verificable E2E** hoy (código listo, infra caída).
- Prueba E2E push requiere backend + Firebase Console + 2 dispositivos.
