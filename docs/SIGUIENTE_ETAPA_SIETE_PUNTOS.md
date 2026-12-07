# ENVER — Siete puntos (2026-12-06): fotos, moderación, estadísticas, cuenta, niveles, aislamiento, asignación

Sin credenciales ni tokens. «Verificado» = automático (JVM, compilación, lint). Nada se probó aún en teléfonos ni contra DEV en esta etapa.

## 1. Fotografía obligatoria y moderación de imágenes
- **Causa probable del fallo** (hipótesis fuerte, no reproducida en dispositivo): la captura de la cámara (S24 → ~8–12 MB, y con datos tras el marcador JPEG final) no pasaba `FotoPublicacion.leer` (límite 5 MiB y exigencia de terminar en `FFD9`) y se mostraba «No pudimos leer la foto… continúa sin foto». Corregido con `PreparadorFoto` (decodifica con muestreo, aplica EXIF, lado mayor 1600 px, JPEG q85; resultado limpio y < 5 MiB).
- La foto es **obligatoria**: paso 1 la exige; se retiró «Continuar sin foto» y `SIN_FOTO`; sin foto válida no hay acción de publicar (`accionesPublicacion`).
- Errores distintos (`MensajesFoto`): rechazo del servidor (409 `media_not_usable`, 400/415) → «no cumple las reglas… toma otra»; 413 tamaño; red/503/429/reserva vencida → reintentar con los datos conservados. La foto rechazada no se asocia: el `mediaId` solo se usa si el PUT devolvió 200.
- La foto se recupera de `imageUrl` del servidor (`OrderDetail`), ahora mapeada también en el detalle y mostrada en el seguimiento del solicitante.
- **Bloqueo de Backend:** el contrato C2 **no documenta** ningún servicio ni código de moderación de imágenes (solo 409 `media_not_usable`, 400, 413, 415). Android respeta esas respuestas; no inventa un endpoint ni una validación local de contenido. Pendiente de Backend: confirmar qué código/estado devuelve la moderación de AWS (¿en el PUT, asíncrona?, ¿`media_not_usable` al crear el pedido?) y si puede quedar «pendiente de moderación».
- No verificado contra DEV.

## 2. Moderación de texto
- Inventario de campos editables: registro (nombre), pedido (título, detalles, referencia de lugar), cancelación del solicitante (2 diálogos: motivo/detalle), cancelación del repartidor (comentario), calificación (comentario), reporte (descripción), titular bancario. Sin moderar por no ser texto libre publicable: correo, contraseña, teléfono, CLABE, tarifa, buscadores de lugar y de pedidos.
- `ModeracionTexto` (único punto central): palabras completas, sin acentos, sustituciones (0/1/3/4/5/7/@/$), letras repetidas, separadores (`p.u.t.o`, `p u t o`), abreviaciones (`pne`, `ttas`, `pdjo`, `pto`, `hdp`…) y términos en inglés. Excepciones de contexto: «pto./pta.» seguidos de de/del/entrega/encuentro/baja/alta. No bloquea subcadenas («pendiente», «computadora»).
- Aplicado en pantallas (error en vivo y botón bloqueado, texto conservado), en los validadores centrales (`LogicaCalificacion`, `LogicaReporte`, `MotivosCancelacionRepartidor`, `ValidacionBancaria`) y en la capa de datos de publicación (`OrdersRepository`), de modo que una pantalla omitida no evita la regla.
- **Protección local solamente.** El contrato C2 no documenta moderación de texto del Backend; la garantía autoritativa NO existe hoy. Una petición directa a la API puede enviar texto indebido. No se afirma protección completa contra evasiones (p. ej. otras grafías, otros idiomas, homoglifos).

## 3. Estadísticas del perfil
- Fuente: `orders/mine` (rescates pedidos) y `assigned-to-me` (entregas), filtrados por el servidor según el JWT. Solo `Completado`; deduplicado por id; cancelados/en curso no suman. Persisten entre sesiones y dispositivos porque se derivan del servidor.
- **Racha** (`RachaEntregas`, zona `America/Mexico_City`): día activo = ≥1 entrega completada (fecha `updatedAt` del pedido completado); varias el mismo día = 1; día hábil sin entrega congela; dos días hábiles consecutivos sin entrega (viernes+lunes cuentan como consecutivos) la rompen; sábado/domingo no penalizan ni congelan; si hay entrega en fin de semana cuenta como día activo; el día en curso no se castiga; iniciar sesión no cuenta.
- **Reputación:** se muestra `rating` del perfil del servidor, o «Sin valoraciones». **No** se muestra «N valoraciones» porque el contrato no expone el conteo ni separa solicitante/repartidor. Pendiente de Backend: `ratingCount` (y rating por rol) en `ProfileResponse`.
- Límites: `MAX_PAGINAS=10` × 20 pedidos por lista (200); `updatedAt` es la mejor aproximación de la fecha de completado (el contrato no tiene `completedAt`). Insignias y méritos: sin cambios (pendiente).
- «Rescates pedidos — 1 obtenido / 2 obtenidos».

## 4. Eliminar cuenta
- Ya existía (`DELETE /users/me`, solo 204 confirma; 403 `reauthentication_required`, 409 `active_delivery_conflict`). Ahora la alerta explica: eliminación de la cuenta y datos asociados «según las reglas del servidor», sin sesión con ese correo mientras esté eliminada, empezar de cero si se vuelve a registrar; permanente. Cancelar no hace nada. Tras 204 se limpian token, sesión, store de pedidos y la marca local del repartidor. No se afirma borrado total: el contrato no detalla retención de pedidos/valoraciones/fotos. No ejecutado contra DEV (el contrato prohíbe probar con cuentas reales).

## 5. Niveles
- `NivelesRol`: 0–9→1, 10–24→2, 25–39→3, 40–54→4, 55–69→5, 70–84→6, 85–99→7, 100–114→8, 115–129→9, ≥130→10. Texto exacto «Nivel N - Solicitante/Repartidor», sin emoji (Perfil y Home). Verde de claro (`EnverBadgeBg`) a oscuro (`EnverDarkGreen`) con texto de mayor contraste (≥4.5:1 comprobado por prueba). Solicitante cuenta pedidos completados; repartidor, entregas completadas; independientes; el rol mostrado en Perfil sigue al submodo (Solicitante/Repartidor).
- «Rescatista» → «Repartidor» en textos visibles (se conservan el valor de contrato `"Rescatista"` y etiquetas técnicas). Se sustituyó además el rótulo fijo «14 rescatistas activos cerca» (dato inventado) por una indicación real.

## 6. Aislamiento por usuario
- Solicitante: `orders/mine`; repartidor: `assigned-to-me`; ambos por JWT en el servidor. Android no compone historiales con otra identidad. Refuerzo: el store local de pedidos se recrea si cambia la clave de cuenta. Prueba con 2 solicitantes y 2 repartidores contra un servidor que filtra por Bearer.
- **No verificado contra el Backend real.** Si DEV devolviera pedidos ajenos habría que corregir el filtrado en el servidor; Android no lo oculta.

## 7. Asignación exclusiva
- La aceptación ya era de un solo disparo (guard, ticket, relectura, sin reintento ciego). Nuevo: 409 `order_state_conflict` en aceptar → «Este pedido ya no está disponible porque otro repartidor lo aceptó o el solicitante lo canceló.» (o «cancelado por el solicitante» si la relectura lo confirma); la escritura queda bloqueada y el feed (sondeo 5 s) ya no lo lista.
- Prueba de concurrencia con 2 hilos contra un servidor de prueba atómico: solo una aceptación confirmada. **La exclusividad real depende del Backend** (el contrato dice «asignación atómica»; sin verificación E2E: DEV `FLAG_Y_DISPONIBILIDAD_GENERAL_NO_CONFIRMADOS`).

## Resultado automático
`assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL; 612 pruebas / 69 suites / 0 fallos; lint 0 errores, 56 avisos (+2: `android.media.ExifInterface`, por no añadir dependencias), 2 sugerencias. Instrumentadas: solo compiladas.

## Pasos en teléfonos (PENDIENTES)
1. Crear pedido sin foto: no avanza del paso 1. Con foto de la cámara (50 MP): se publica; ver la foto en el pedido y tras reabrirlo. Foto que el Backend rechace: mensaje de rechazo y poder tomar otra.
2. Escribir «pendejo», «p3ne», «p u t o», «Pdjo» en título/detalles/nombre/comentarios: bloqueado con mensaje; «pendiente», «Pto. de entrega» se aceptan.
3. Perfil: tras completar entregas/pedidos con 2 cuentas, comprobar contadores, racha (lunes→martes→jueves = 3) y nivel/color por rol.
4. Eliminar cuenta con una cuenta de prueba desechable (no real): alerta, cancelar, confirmar, sesión cerrada; reintento de login falla. Con login > 5 min: mensaje de reautenticación.
5. Dos solicitantes / dos repartidores: historiales distintos; cancelar un pedido publicado → desaparece del feed; dos repartidores aceptan a la vez → solo uno; el otro ve el mensaje.

---
## CORRECCIÓN 2026-12-06 (noche): la foto es OPCIONAL y causa real de «No pudimos preparar la foto»
**Esta sección reemplaza lo dicho en el punto 1 sobre «foto obligatoria».**

- **Causa raíz (confirmada por prueba, reproducida en JVM; no medida en el teléfono):** `temporalDeCaptura` (MainScaffold.kt) comparaba la ruta de la captura tal como la entrega `context.cacheDir` contra la raíz **canónica** de `cacheDir`. En Android `cacheDir` es `/data/user/0/<pkg>/cache` (enlace simbólico) y su forma canónica es `/data/data/<pkg>/cache`, así que la comparación era falsa SIEMPRE: devolvía `null`, `PreparadorFoto` recibía `null`, `FotoPublicacion.leer` devolvía `null` y la pantalla mostraba «No pudimos preparar la foto». Fallaba con toda foto (cámara), sin importar tamaño ni formato; **no era** el tamaño, EXIF, AWS ni el Backend (no llegaba a enviarse ninguna petición). La prueba `la_captura_se_acepta_aunque_cacheDir_sea_un_enlace_simbolico_como_en_android` crea un enlace/unión de directorio, demuestra que la regla anterior era falsa y que la nueva acepta. Las pruebas anteriores usaban `canonicalPath`, por eso no lo detectaban.
- **Corrección:** comparación canónica en ambos lados, conservando el rechazo de rutas ajenas, `..` y enlaces que escapan.
- **Foto opcional:** paso 1 ya no exige foto («Foto del producto (opcional)»); nueva acción `SIN_FOTO`; si no hay foto se publica directamente; si falla la preparación/subida o la moderación rechaza, se conservan los datos y se ofrece «Reintentar con foto» o «Publicar sin foto». El `mediaId` solo se envía si el PUT se confirmó.
- **Diagnóstico por etapa:** `PreparadorFoto.preparar` devuelve `Fallo(etapa)` (SIN_ARCHIVO, ARCHIVO_VACIO, ILEGIBLE, NO_ES_IMAGEN, MEMORIA, NORMALIZACION, COMPRESION, DEMASIADO_GRANDE), con mensajes distintos de los de red o moderación; registro técnico (`EnverFoto`, etapa/excepción/bytes, sin rutas ni contenido) por el diagnóstico inyectable.
- **Galería:** nuevo «Elegir de la galería» (`GetContent`, sin permisos): `ImportadorFoto` copia el `content://` a un temporal propio (límite 64 MiB, sin temporal parcial) y lo procesa igual que la cámara. PNG con transparencia se aplana sobre blanco al convertir a JPEG.
- **No verificado:** la decodificación real (BitmapFactory/EXIF) no corre en JVM; hay que probarla en teléfono. Moderación de imágenes del Backend/AWS: sin contrato (solo 409 `media_not_usable`, 400, 413, 415).
- **Pruebas:** 625 pruebas, 0 fallos, 0 omitidas; lint 0 errores / 58 avisos; instrumentadas solo compiladas.
- **Para probar en teléfono:** (1) pedido sin foto → se publica; (2) con foto de cámara → se publica y se ve; (3) foto desde galería (incluida una PNG y una muy grande); (4) si falla: mensaje específico y botones «Reintentar con foto» / «Publicar sin foto» con el formulario intacto; (5) luego aceptar, seguir, entregar, historial con los otros dos teléfonos.
