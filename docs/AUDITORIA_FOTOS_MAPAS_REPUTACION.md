# Auditoría: fotos, mapas, reputación, niveles, historial y sesión (2026-12-06)

Leyenda: **[C]** causa confirmada con evidencia · **[H]** hipótesis · **[A]** verificado por prueba automática · **[F]** requiere prueba física/DEV.

## 1. Foto del pedido
- **[C]** Fallo previo «No pudimos preparar la foto»: comparación de rutas no canónicas de `cacheDir` (corregido, etapa anterior).
- **[H]** El fallo actual de subida en el teléfono no está confirmado. Candidatos: validación estricta de la respuesta de presign/PUT, CloudFront/Content-Length, moderación o 409 `media_not_usable`.
- Se agregó un **«Detalle técnico»** en el mensaje de error y `MediaApi.ultimoDiagnostico` (etapa reserva/subida, HTTP, motivo, MIME, bytes, ms; sin token, URL firmada ni contenido). La próxima prueba en DEV dirá cuál es la causa. **[A]** `MediaApiContractTest.diagnostico_tecnico_*`. **[F]** subida real, asociación y recuperación de `imageUrl`: NO verificadas.
- Publicar sin foto sigue disponible, pero no sustituye el arreglo de la subida.

### Preguntas a Backend (fotos)
1. Endpoint y método exactos del presign y de la subida; ¿el PUT va al backend (`/api/v1/media/{id}/upload`) o a una URL S3 prefirmada?
2. ¿Binario crudo, multipart o base64? Cabeceras obligatorias y si exige `Authorization: Bearer` en el PUT.
3. MIME admitidos y tamaño máximo reales (el contrato dice JPEG/PNG, 1 B–5 MiB); ¿Android debe convertir siempre a JPEG?
4. Secuencia exacta con ejemplos de petición/respuesta (201 presign, 200 PUT) y si puede añadir campos nuevos a esas respuestas (la app rechaza campos fuera del contrato).
5. ¿Cuál es el campo exacto para asociar la imagen en `POST /orders` (`mediaId`)? ¿Es nulable/omitible?
6. `imageUrl` en el detalle: ¿pública o temporal? ¿Cuánto dura y cómo se pide de nuevo?
7. Códigos HTTP y de error posibles; significado exacto de `409 media_not_usable` y cuándo ocurre (¿moderación, expirada, ya usada, no subida?).
8. ¿Cómo se integra la moderación de AWS (síncrona/asíncrona) y qué estado ve el cliente mientras se evalúa?
9. CORS y restricciones del bucket/CloudFront que afecten a un cliente Android (Content-Length, Transfer-Encoding chunked).
10. ¿Los logs del servidor muestran la reserva y el PUT del último intento fallido (hora UTC, mediaId)?

## 2. Mapas y seguimiento
- **[C]** Estilo `https://tiles.openfreemap.org/styles/liberty` (calles); con puntos muy cercanos el ajuste de cámara hacía zoom excesivo y no se veían calles. Se limitó el zoom máximo a 17 y se muestra un aviso si el estilo/teselas fallan. **[F]** confirmar en dispositivo.
- **[C]** **Hoy NO es posible** el seguimiento en tiempo real entre dos teléfonos: el contrato no tiene endpoint para enviar/leer la ubicación del repartidor, ni proveedor de rutas. No se simula ni se dibuja una línea recta como ruta.
- Se muestra la ubicación propia de cada dispositivo (FusedLocation) y el punto de entrega.

### Preguntas a Backend (mapas)
1. ¿Existirá endpoint/canal para publicar la ubicación del repartidor y leerla el solicitante (ruta, método, cuerpo)?
2. Campos (lat, lng, precisión, marca de tiempo), frecuencia máxima y límites de tasa.
3. ¿WebSocket, SSE o polling? Autorización (solo el solicitante del pedido asignado).
4. Estados del pedido en los que se permite compartir; retención y privacidad; qué hacer con datos obsoletos y sin permiso de ubicación.
5. ¿Habrá proveedor de rutas (propio o de terceros) o debe el cliente integrarlo? Sin él solo se mostrarán los dos puntos.

## 3. Conteo de entregas
- Solo `Completado` suma; `Cancelado` y los estados intermedios no. Se deduplica por id y los roles no se mezclan. **[A]** `ConteoEntregasTest`.
- **[H]** Las «2 entregas» extra probablemente son entregas completadas anteriores de la cuenta DEV; la pantalla de calidad ahora lista las entregas contadas para verificarlo.
- **Pregunta:** ¿`assigned-to-me` incluye todo el historial o solo uno reciente/paginado?

## 4. Reputación y valoraciones
- **[C]** `ProfileResponse.rating` y `OrderDetail.rating` son «proyección actual: siempre null» en el contrato; por eso aparece «Sin valoraciones». No se arregla en Android ni se inventa un promedio.
- El perfil muestra «4.7 de 5» cuando el servidor lo entregue (valores 1–5) y la tarjeta ahora abre la pantalla existente «Mi calidad de repartidor» (no se duplicó). Las estrellas están separadas de los puntos de progreso.
- **Preguntas:** ¿cuándo se proyectará `rating` y su cantidad (`ratingCount`)? ¿Hay promedio por rol? ¿Qué es el «porcentaje» (se reemplazó por el avance hacia el siguiente nivel)?

## 5. Puntos, penalizaciones y niveles
- Regla única `PuntosProgreso`: +1 por entrega/rescate completado; cancelar tras aceptar resta 10 (Aceptado) / 15 (En camino) / 20 (Llegué o esperando confirmación); sin penalización antes de aceptar, por error técnico o rechazo del servidor; una vez por (pedido, rol); piso 0; niveles `NivelesRol` (umbrales sin cambios).
- Libro local por cuenta (`LibroPenalizaciones`, SharedPreferences): persiste entre sesiones en el mismo dispositivo, **no** entre dispositivos. **[A]** `PuntosProgresoTest`.
- Se retiró el esquema anterior +30/+20/−10 que contradecía a los niveles.
- **Limitación:** hoy solo se registra la cancelación del solicitante. El contrato no tiene cancelación del repartidor ni indica quién canceló ni en qué etapa.
- **Preguntas:** ¿Backend persistirá/autorizará los puntos? ¿Expondrá quién canceló, motivo y etapa? ¿Habrá endpoint de cancelación por repartidor?

## 6. Historial por rol
- En modo repartidor, «Mis pedidos» usa `assigned-to-me`. Un pedido completado abre el detalle del repartidor (producto, descripción, ganancia, lugar, progreso, solicitante) sin acciones de solicitante. La pantalla del solicitante no se tocó.
- Valoración única: se marca por cuenta en el dispositivo, y `409 rating_already_exists` se trata como ya registrada. **[A]** `HistorialPorRolTest`.
- **Pregunta:** ¿qué campo/endpoint da el nombre del repartidor al solicitante y cómo saber si ya existe valoración del pedido (consulta)?

## 7. Sesión
- **[C]** El JWT dura 900 s y no existe refresh en el contrato; por eso la sesión caduca. La app no simula autenticación ni guarda la contraseña. Al cerrar sesión se borran token e identidad. **[A]** `PersistenciaSesionTest`.
- **Preguntas:** ruta, método, cuerpo, respuesta, duración y revocación de un refresh token, o duración mayor del access token. Re-login silencioso con credenciales cifradas en Keystore solo con tu aprobación.

## Pendiente físico
Subida real de foto, mapa con calles, ubicación en dos teléfonos, flujos de cancelación y navegación por rol: requieren dispositivos/DEV.

---
# Actualización tras pruebas en dos teléfonos (2026-12-06, segunda ronda)

## A. Foto: 503 al subir
- **Evidencia del teléfono:** etapa subida, HTTP 503, 485 ms, JPEG de 29 798 bytes. La **reserva (POST `/api/v1/media/presign`, 201) ya había funcionado** y el que falla es `PUT /api/v1/media/{id}/upload` contra el host de la API (CloudFront). Eso descarta preparación local, MIME, tamaño (≪ 5 MiB) y autenticación (un 401 habría sido otro código).
- **Confirmado:** el cliente recibió un 503 en el PUT. **No confirmado:** si lo emite la API (`temporarily_unavailable`, dependencia de almacenamiento/moderación) o un intermediario; el contrato dice «Dependencia o confirmación no disponible». No se atribuye a S3, moderación o CloudFront sin evidencia.
- El registro de desarrollo (`EnverFoto`) ahora incluye `op`, `host` (solo origen), etapa, HTTP, `envelope_api` (si el cuerpo es el envelope de error de la API), `code`, presencia de `traceId`/`Retry-After`, MIME, bytes y ms. Sin token, URL firmada ni cuerpo. **Con el próximo intento fallido, `envelope_api=si/no` y el `traceId` dirimen la duda.**
- Interfaz: ya no muestra etapa/HTTP/motivo/MIME/bytes/ms. Mensaje: «No pudimos subir la foto. Puedes reintentarlo o publicar sin foto; tus datos se conservan.»
- Reintento: cada intento crea una reserva nueva; **no se crea pedido ni asociación hasta que el PUT confirma** (`mediaId` solo se adjunta en `POST /orders` tras 200), así que no hay medios asociados duplicados. La foto y el formulario se conservan; «Publicar sin foto» publica sin `mediaId`.
- No hay reintento automático del PUT: el contrato no dice si es idempotente (pregunta 3 abajo).
- **No verificado:** asociación y recuperación de `imageUrl` (nunca se completó una subida real).

### Preguntas adicionales a Backend (foto)
1. Con `traceId` y hora UTC del intento: ¿qué falló en `PUT /media/{id}/upload` para devolver 503?
2. ¿El 503 puede venir de moderación/almacenamiento? ¿Es transitorio? ¿Cuántos reintentos y con qué espera?
3. ¿Es idempotente repetir el PUT con la misma reserva (mismo `mediaId`) dentro de los 300 s?
4. ¿Falla igual en DEV con fotos de otros tamaños (p. ej. < 10 KB, > 1 MB) y con PNG?

## B. Mapa
- Evidencia desde esta estación (no del teléfono): `https://tiles.openfreemap.org/styles/liberty` responde 200 (JSON de 43 KB), el TileJSON `…/planet` responde 200 y las teselas apuntan a `https://tiles.openfreemap.org/planet/<versión>/{z}/{x}/{y}.pbf`. La URL del estilo sigue vigente. `MapLibre.getInstance` se inicializa en `EnverApp`; INTERNET está declarado; HTTPS sin restricciones extra.
- Zoom máximo 17 (función `zoomSeguimiento`, probada). Si el estilo/teselas fallan se muestra «No pudimos cargar las calles del mapa…», distinto del mensaje de GPS.
- **Requiere teléfono:** confirmar que las calles se ven en ambos roles.

## C. Ubicación del repartidor entre teléfonos
- Re-auditado el contrato completo: las únicas coordenadas son las del punto de entrega del pedido (`OrderLocation`). **No existe** endpoint/canal para publicar o consultar la ubicación del repartidor ni proveedor de rutas. No se integró nada ni se simuló. Preguntas: ver sección 2 original (endpoint, campos, frecuencia, WebSocket/polling, autorización, estados, retención, datos obsoletos).
- Android ya tiene GPS local (`UbicacionPropia`), cartografía y la lógica de vigencia (`SeguimientoUbicacion`: sin dato / obsoleta / imprecisa) lista para consumir una ubicación remota cuando exista el contrato. Seguimiento fuera de «Quiero repartir» requeriría además un servicio en primer plano con notificación persistente y permiso de ubicación en segundo plano: se decidirá cuando haya canal.

## D. Historial y «Pedidos disponibles»
- **Causa confirmada** (defecto de Android): `RescuerHomeScreen` componía `disponibles + asignados` y `assigned-to-me` incluye Completados/Cancelados, que aparecían como tarjetas. Corregido con `ListaPedidosRepartidor.componer` (carga inicial y polling): del feed solo Publicados no asignados; de los asignados solo activos. Los terminales viven solo en «Mis pedidos». Pruebas: `DisponiblesSinTerminalesTest`.
- Historial del repartidor: al abrir un completado se pide `GET /orders/{id}` (lectura) y se completa el resumen (descripción, lugar, etc.) antes de mostrar la misma pantalla «MISIÓN CUMPLIDA»; si falla, se muestra el resumen. Sin acciones de solicitante.
- Carreras entre dispositivos (aceptar/completar dos veces): las impone el servidor (`409 order_state_conflict` ya se traduce a «pedido no disponible»); la UI no puede garantizarlo por sí sola.
- **Pregunta:** ¿el feed `GET /orders` garantiza solo `Publicado`? Hoy el ítem del feed no trae `status`, así que no se puede verificar en el cliente.

## E. Reputación por estrellas vs. progreso
- Anillo = **porcentaje de estrellas** (promedio/5: 1★=20 %, …, 5★=100 %, 4.7→94 %); gris con «—» y «Aún sin valoraciones de alumnos» si el servidor no entrega dato. El progreso (puntos, nivel, barra «faltan N para el nivel X») es una sección y un indicador aparte. Conteo de valoraciones solo si se conoce (hoy no).
- Contrato re-auditado: `rating` sigue **siempre null** en perfil, detalle y feed; no hay lectura ni listado de ratings ni conteo. Por eso hoy se verá el estado vacío; no es un fallo de Android. `POST /orders/{id}/rating` solo permite al solicitante; repetición idéntica → 200; datos distintos → 409 `rating_already_exists`.
- **Verificación extremo a extremo de la asociación al repartidor correcto: imposible desde Android** (no hay lectura). Preguntas: ¿cuándo se proyectarán `rating` y `ratingCount` en `GET /users/me`? ¿Promedio por rol? ¿Habrá `GET` de la valoración de un pedido?

## F. Una valoración por pedido
- Estado autoritativo = servidor, accesible solo por la respuesta del POST: 201/200 → guardada; 409 `rating_already_exists` → ya existe (se muestra como ya registrada, sin reenviar). La marca local por cuenta es solo ayuda de interfaz; en otro teléfono el primer intento recibe 200/409 y se refleja. Sin `GET`, no se puede saber antes de enviar.

## G. Puntos y penalizaciones
- Sin cambios de reglas (+1 por éxito; −10/−15/−20 según etapa; piso 0). Aclaración de la diferencia anterior: la pantalla de cancelación del repartidor describía la penalización, pero el contrato **no tiene cancelación por repartidor** (`SinContrato`), así que esa pantalla de éxito no se alcanza y **no se registra ninguna penalización de repartidor simulada**.
- El libro es local al dispositivo: **no** comparte puntos entre teléfonos. Para ello el servidor debe persistir/exponer puntos o eventos (quién canceló, motivo, etapa, rol) y autorizar el cálculo. Preguntas: ¿Backend almacenará puntos y penalizaciones? ¿Expondrá `cancelledBy`, `stageAtCancel`? ¿Habrá cancelación del repartidor?

## H. Sesión
- Re-auditado: JWT de 900 s, `AUTH: Refresh o recuperación de acceso — NOT_IMPLEMENTED`. No existe renovación oficial; no se inventó ninguna ni se guardan contraseñas. Un 401 limpia la sesión y devuelve a login (no se oculta). Token en `KeystoreTokenStorage` (cifrado). Preguntas: ruta/método/cuerpo/respuesta/duración/revocación de un refresh token, o un access token más largo. El re-login silencioso con credenciales guardadas **no se implementó** (requiere autorización expresa).
