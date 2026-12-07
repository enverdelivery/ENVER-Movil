# ENVER — Segunda etapa de pruebas reales (2026-12-06)

Sin credenciales ni tokens. Lo «verificado» es automático (JVM/compilación); nada de esto se probó aún en teléfono.

## Punto 4 — Cierre de entrega (paso 5 de 5)
- **Causa (confirmada en código y contrato):** el solicitante pasa a `LLEGADA` al ver «Llegué» y ahí `PedidoFlowHost` **no sondeaba**; nunca veía «Esperando confirmación», por lo que «Ya recibí mi pedido» seguía deshabilitado (`LogicaRecepcion.puedeConfirmar` solo admite ESPERANDO_CONFIRMACION). El botón del repartidor se deshabilita a propósito en esa etapa.
- **Corrección:** sondeo cada 4 s en `LLEGADA` (solo lectura). Si llega «Completado» → calificación. `confirm-completion` sigue siendo el único camino a «Completado» (solo solicitante, sin reintento ante fallo; ya reconsulta el estado).
- Contrato: `request-completion` (Llegué→Esperando, repartidor), `confirm-completion` (Esperando→Completado, solicitante).

## Punto 3 — Información para el solicitante
- Ahora muestra: Producto (+categoría), Descripción (`specialInstructions`), Ganancia del repartidor (`cost`, igual que ve el repartidor), «Entrega en» con la etiqueta del servidor; si es solo coordenadas, se resuelve con el `Geocoder` del sistema (ya usado en el paso 2) en segundo plano; las coordenadas quedan como dato secundario.
- Origen del «lat/long»: el paso 2 guardaba `Lat … · Lng …` como etiqueta al tocar el mapa. Ahora al tocar se resuelve el nombre sin bloquear (si falla, queda el texto de coordenadas, que la pantalla ya no usa como principal).
- **Bloqueo externo (nombre real del repartidor):** `OrderDetail` del contrato (`backend-api-contract.md`, «Detalle de pedido») **no incluye** nombre ni id del repartidor y no existe otro endpoint que lo exponga. No se inventa: se muestra «Tu repartidor» hasta que Backend añada el campo.

## Punto 2 — Mapa y ubicación (pasos 2–4)
- Solicitante: mapa real (MapLibre + OpenFreeMap, ya integrado) con el punto de entrega (coordenadas del pedido). Se retiró el mapa decorativo con repartidor simulado.
- Repartidor: mapa con destino y SU posición real (FusedLocation, `BALANCED_POWER_ACCURACY`, 10 s, ≥10 m), solo en ACEPTADO/EN_CAMINO/LLEGUE, se detiene en `onStop`; estados «buscando», sin permiso (botón), obsoleta (>45 s), imprecisa (>150 m); distancia en línea recta.
- **Bloqueo externo:** el contrato no tiene endpoint para publicar ni leer la ubicación del repartidor, así que el solicitante **no puede** ver su posición ni una ruta. Tampoco hay servicio de rutas configurado (`ENVER_MAPS_EVALUATION.md` solo lo evalúa). La app lo dice en pantalla. Se necesita de Backend: `PUT/POST` de ubicación del asignado + lectura para el solicitante.
- Deuda preexistente no tocada: el paso 2 muestra un texto fijo «14 rescatistas activos cerca».

## Punto 1 — Retraso de la notificación (~20 s)
- **Hallazgo:** no hay push real. `google-services.json` no existe, `onNewToken` no registra nada (contrato FCM «NO IMPLEMENTADO»; contrato C2: «Registro/rotación de token push — NOT_IMPLEMENTED») y no hay emisor server-side. El aviso que llegó es una notificación **local** generada por el sondeo del feed del repartidor (`RescuerHomeScreen`), solo con esa pantalla visible, en guardia y con permiso de notificaciones.
- Latencia = hasta 5 s de intervalo **+** la lectura (2 GET en paralelo), que se sumaban. Corrección: cadencia fija (la lectura cuenta dentro de los 5 s). No se acorta el intervalo (carga/batería) ni se promete instantaneidad.
- **Bloqueo externo:** push inmediato en segundo plano exige el proyecto Firebase del propietario, un endpoint de registro de token y el emisor en Backend (`docs/CONTRATO_FCM.md`). Sin medición por etapas (no hay dos teléfonos en esta sesión).
- Se conservan: solo PUBLICADO, dedup por id, solo repartidor habilitado en guardia.

## Archivos
Nuevos: `data/ubicacion/{EtiquetaUbicacion,SeguimientoUbicacion,GeocodificadorInverso,UbicacionPropia}.kt`, `ui/screens/pedido/SeguimientoMapaUi.kt`, `ui/screens/rescuer/RescuerMapaEntrega.kt`, tests `RecepcionPaso5Test`, `SeguimientoUbicacionTest`.
Modificados: `PedidoFlowHost`, `SeguimientoScreen`, `PedidoSolicitanteRepository` (mapper), `ApiPedidoSolicitanteRepository`, `CreateOrderStep2Screen`, `RescuerSeguimientoScreen`, `RescuerHomeScreen`, y el texto «Tu compañero»→«Tu repartidor» en pantallas del solicitante.

## Resultado automático
`assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL; 582 pruebas / 63 suites / 0 fallos; lint 0 errores (54 avisos, 2 sugerencias, iguales que antes). Pruebas instrumentadas: solo compiladas.

## Pasos en dos teléfonos (PENDIENTES)
1. Paso 5: repartidor «Llegué» → «Pedido entregado»; el solicitante (≤4 s) ve «Ya recibí mi pedido» habilitado; confirmar; el repartidor pasa a cierre y el solicitante a calificación. Antes de confirmar, el repartidor no puede completar.
2. Crear pedido tocando el mapa; en seguimiento comprobar producto, descripción, ganancia, lugar con nombre (no lat/long) y el mensaje del nombre del repartidor.
3. Repartidor en pasos 2–4: permitir ubicación, ver su posición y distancia; desactivar GPS y comprobar mensaje; solicitante ve el destino y el aviso de ubicación no disponible.
4. Notificación: repartidor en guardia con el feed abierto; cronometrar creación→aviso (esperado ≤ ~5–8 s, no garantizado); con la app en segundo plano no se espera aviso.
