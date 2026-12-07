# Auditoría de notificaciones (2026-12-06)

## Estado confirmado (evidencia en el repo)
- Dependencia `firebase-messaging` y `EnverFirebaseMessagingService` existen, pero **`app/google-services.json` no existe** → el plugin no se aplica y Firebase **no se inicializa**: hoy no puede llegar ningún push FCM.
- El contrato del Backend lista como `NOT_IMPLEMENTED`: registro/rotación de token push, historial y marcar leída. `onNewToken` solo guarda el token localmente (`FcmTokenStore`); no se llama a ninguna ruta inventada.
- Lo que el usuario percibe como «notificaciones» son avisos **locales** (`SolicitudNotifier`) disparados por *polling* cada 5 s desde `RescuerHomeScreen`, solo mientras esa pantalla está abierta. Por eso no llegan en otra sección, en segundo plano ni con la app cerrada: **causa confirmada**, y el retraso es el intervalo de sondeo (+ duración de las lecturas).
- Deduplicación: por id en SharedPreferences (`enver_notif_dedup`) y baseline persistente; **no era por cuenta** (otra cuenta heredaba avisos y baseline).

## Cambios en Android (independientes del Backend)
1. Avisos locales mientras ENVER está **en primer plano en cualquier sección** (no solo «Quiero repartir»): sondeo cada 15 s del feed solo si el repartidor está en guardia confirmada y el ciclo de vida está en STARTED (no consume batería en segundo plano). Reutiliza el dedup existente. **No sustituye al push**.
2. Cierre de sesión: se limpia el dedup/baseline de avisos y el token FCM local (`SolicitudNotifier.limpiarAlCerrarSesion`, `FcmTokenStore.limpiar`).
3. Tap en una notificación: ya resolvía el pedido por `GET /orders/{id}` y descartaba cancelados/no disponibles; un pedido completado del repartidor abre el detalle de solo lectura.

## Lo que NO se puede hacer sin Backend / Firebase
Entrega con la app cerrada, en segundo plano o con pantalla apagada exige push real. Falta:
- **Firebase:** proyecto del propietario, `google-services.json` colocado localmente en `app/` (no versionar), y verificar canal/permiso `POST_NOTIFICATIONS`.
- **Backend:** ruta para registrar/rotar/borrar el token FCM por cuenta y dispositivo, y emisor FCM (HTTP v1) al publicarse un pedido para repartidores elegibles y en guardia; payload `data` con `orderId`, `role`, `type`.
- Android no garantiza entrega inmediata (Doze, optimización de batería del fabricante); usar prioridad alta solo para eventos de pedido nuevo.

### Preguntas a Backend (notificaciones)
1. ¿Habrá `POST/DELETE` de token de dispositivo? Ruta, cuerpo (token, plataforma, versión), asociación a cuenta y rotación.
2. ¿Qué evento genera el push (pedido publicado, aceptado, en camino, llegué, completado, cancelado) y a quién (elegibilidad y guardia)?
3. Payload `data` exacto y política de colapso/TTL; ¿se envía también `notification`?
4. ¿Qué pasa con el token al cerrar sesión o cambiar de cuenta en el mismo teléfono?
5. ¿Existe un endpoint de «guardia/disponibilidad» del repartidor para que el servidor sepa a quién avisar?
