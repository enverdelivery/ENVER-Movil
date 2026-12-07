# Especificación — FT-13 · Integración Android con Backend 2.0

## 0. Datos de control

| Campo | Valor |
|---|---|
| Identificador | FT-13 (`FT-13-backend-20`) |
| Estado | **Aprobada — Fase A** |
| Autor de la redacción | Asistente de especificación |
| Versión | 1 |
| Trazabilidad | Solicitud P0–P10 y [auditoría integral §12](../../docs/INTEGRACION_BACKEND_AUDIT.md#12-auditoría-integral-ft-12-p0p10) |

Esta especificación es independiente de FT-12. Su aprobación habilita la redacción del plan; no firma ese plan ni autoriza tareas o código.

## 1. Problema y contexto

Perfil muestra el teléfono pero no permite corregirlo. El alta de rescatista no reconcilia inmediatamente el resultado con el estado del servidor; un éxito aparente, un rechazo y una respuesta perdida requieren recuperaciones distintas. El aviso local ya permite buscar un pedido por ID en el árbol auditado, pero falta evidencia física de apertura y nombre tras actualizar. El envío de fotos aún usa multipart sin Bearer y el render remoto no está completo.

Para contrato y estados prevalece el [catálogo Backend 2.0 (C2)](../../DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md), no el resumen del handoff ni la guía histórica. `rescuer-enrollment` y `accept` son `READY_WITH_CONDITION`; `READY` tampoco significa E2E verificado. El PUT raw de Media ya regía en C1. Para el estado Android se usa auditoría §12; el [inventario general §§4–5](../../docs/ENVER_CURRENT_STATE_AUDIT.md) aporta contexto de navegación y componentes, no reemplaza los hallazgos más recientes sobre Perfil.

**Evidencia de la auditoría previa a implementar FT-13 (auditoría §12 E1–E6):** solo Oppo CPH2205 en ADB, app 1.0/1, prefijo de hash instalado `351ce365`, distinto del local `0a4f2874`; no se instaló otro APK. `EnverUsers` mostró `GET rescuer-status` 200 a las 14:34:25.611 y tres `GET /users/me` 200 seguidos cada uno de `POST rescuer-enrollment` 503 a las 14:34:29.692, 14:34:33.021 y 14:36:09.845 del 2026-12-04 (hora del dispositivo, zona sin confirmar). No hay cuerpos ni cabeceras capturados, estado posterior, origen/causa del 503, versión efectiva, validez del teléfono ni logs Samsung confirmados. `/health` 200 solo acredita liveness. El gate terminó `BUILD SUCCESSFUL` y lint sin errores; además se reejecutó la suite JVM existente. Eso no verifica el APK físico.

## 2. Objetivo y resultados esperados

- **Alta prioridad:** la persona puede corregir su teléfono, volver al alta y decidir cuándo reintentar. El alta y la aceptación se rigen por elegibilidad confirmada por el servidor, con recuperación explícita y sin escrituras duplicadas ni mensajes que expongan datos.
- **Seguimiento:** el aviso abre el pedido exacto en frío y caliente y el nombre corresponde a ese ID, incluso tras refresh; la cancelación conserva sus reglas. La fotografía opcional puede subirse, asociarse y verse en las superficies existentes, o mostrar el placeholder sin simular éxito.
- El resultado se considera comprobado solo con los criterios aplicables del §6 y evidencia identificada del §13; un bloqueo de DEV se registra como pendiente, no como éxito.

## 3. Usuarios y escenarios

1. **Cuenta que solicita el alta:** tras conocer que falta un teléfono válido, abre Perfil desde el alta, guarda el número, regresa al mismo paso sin perder contexto y decide si envía el alta tras consentir las reglas aplicables. Si no se puede verificar el estado, puede consultar de nuevo sin reenviar el POST.
2. **Rescatista con aviso:** toca el aviso con la app cerrada o abierta; con sesión y visibilidad válidas abre el pedido indicado, reconoce al solicitante y, si decide tomarlo, se verifica el permiso justo antes de solicitar la aceptación.
3. **Solicitante que publica:** conserva la vista previa local; publica con la foto solo si la subida se confirmó, o elige explícitamente continuar sin ella. Los lectores autorizados ven la foto del pedido cuando está disponible.

## 4. Requisitos funcionales

Las rutas siguientes llevan prefijo `/api/v1`. Solicitudes protegidas por HTTPS con Bearer; lecturas, `accept` y `cancel` sin body. JSON únicamente donde lo exige la ficha de C2. Trazabilidad del encargo actual: R1–R4/R6 → P1–P3; R5 → P7; R7 → P4/P5; R8–R9 → P6; criterios §6 → P8. Los sufijos P en las etiquetas son referencias a slices históricos, no a esa numeración.

| ID | Requisito | Prioridad | Verificación |
|---|---|---|---|
| R1 · P0 | Edición mínima junto al teléfono en Perfil. `PATCH /users/me` envía exclusivamente `phone` no nulo si cambió: `+`, primer dígito ASCII 1–9, resto ASCII 0–9, 3–16 caracteres totales. Vacío, inválido o sin cambio no dispara PATCH; no inferir prefijo ni ofrecer borrado. Solo un `200 ProfileResponse` del titular con valor confirmado, o `GET /users/me` que lo confirme tras fallo ambiguo, actualiza el valor mostrado. | Alta | A1 |
| R2 · P0/P5 | Desde el alta, «Editar teléfono» lleva al Perfil existente; «Volver al alta» y Atrás retornan al paso de origen, sin guardar por salir ni disparar POST. Un error de lectura de perfil no significa teléfono ausente. Conservar el último valor confirmado y el borrador de edición durante la recuperación en la misma sesión; ante PATCH incierto, releer perfil antes de permitir un nuevo guardado explícito. El valor previo o un `200` de perfil por sí solos no habilitan `accept`. | Alta | A1, A4 |
| R3 · P0/P5 | `POST /users/me/rescuer-enrollment` solo por acción expresa tras consentimiento no preseleccionado para las reglas mostradas: JSON `acceptedRules:true` y `rulesVersion` validada por Producto y Backend para el entorno (1–64 caracteres ASCII, empieza alfanumérico y admite además `.`, `_`, `-`). Sin versión confirmada o si cambió respecto de la consentida, no enviar hasta presentar las reglas autorizadas y recabar consentimiento. `academic-v1` es ejemplo, no valor garantizado. C2 condiciona el alta a cuenta activa, correo institucional, teléfono válido, flag y versión efectivos. | Alta | A2 |
| R4 · P0/P5 | Tras el 200 del POST o resultado ambiguo (p. ej., 5xx, timeout, desconexión o respuesta ilegible), reconciliar con `GET /users/me/rescuer-status`, sin repetir el POST. Si aplica espera, la lectura de recuperación espera el plazo exigible. Solo `true` de esa lectura para la cuenta vigente confirma elegibilidad y permite avanzar al destino de alta ya existente; no equivale a comprobar el recibo del consentimiento. `false` confirmado mantiene el alta sin habilitar y permite reintento explícito cuando proceda; lectura fallida, nula o no interpretable = desconocido, ofrece «Verificar elegibilidad» (solo GET), no otro POST hasta resolverlo. Al reabrir se recupera el estado del servidor, no se concede permiso por marca local. | Alta | A2, A4 |
| R5 · P0/P8 | Cada intención de «Tomar este rescate» requiere `GET /users/me/rescuer-status` inmediatamente antes de `POST /orders/{id}/accept` en la misma acción, sesión y pedido. Solo `true` de esa lectura permite el POST, sujeto a actor/estado del pedido; `false` bloquea y desconocido ofrece reconsulta sin enviar. Ni `activeRole`, ni caché, ni alta local autorizan. Un solo mensaje por estado/error; 403 no cierra sesión, 409 reconsulta el pedido, y solo éxito confirmado permite avanzar. | Alta | A3, A4 |
| R6 · P0/P5 | Aplicar categorías y recuperación del §8. Bloquear envíos concurrentes de la misma intención (incluido doble toque) y escrituras automáticas de recuperación; respetar `Retry-After` y conservar el último estado verificado sin convertirlo en permiso actual. | Alta | A4 |
| R7 · P1/P2/P8 | Conservar el ID del aviso al entrar en el modo correcto, incluso durante el onboarding; con sesión, reconsultar `GET /orders/{id}` independientemente del feed. Abrir solo detalle visible con el mismo ID y asignación cuando corresponda; sin sesión no consultar. Ante error o respuesta de otro ID, no mostrar un pedido anterior como destino del aviso; el error es independiente del feed. Mostrar `OrderDetail.requesterName`; en refresh prevalece el nuevo nombre no vacío y, si falta, conservar el anterior solo para el mismo ID y cuenta, o el fallback existente sin inventar nombre. No alterar cancelación ni transiciones. | Seguimiento | A5, A6 |
| R8 · P4/P6 | Foto de pedido: `POST /media/presign` con `fileName` y `contentType` → 201, reserva de 300 s, `imageUrl:null`; resolver `uploadUrl` relativa contra el **mismo origen HTTPS** sin duplicar `/api/v1`, validar que indica `PUT` y la ruta contratada del `mediaId`. `PUT /media/{mediaId}/upload` con Bearer, bytes crudos (1 B–5 MiB), `Content-Length` real, mismo `Content-Type` exacto `image/jpeg` o `image/png`, sin parámetros ni `Content-Encoding`. No multipart, base64, URI como body, ni subida directa a S3. Solo 200 con el mismo `mediaId` permite incluirlo en `POST /orders`. Ante reserva vencida o subida no confirmada, conservar preview y ofrecer reintento explícito (nueva reserva si corresponde) o continuar explícitamente sin foto; nunca adjuntar el ID no confirmado. | Seguimiento | A7 |
| R9 · P4/P6 | Propagar el `imageUrl` nullable del servidor por feed y detalle hasta sus consumidores existentes (tarjetas de Inicio, detalle de artículo y detalle de pedido donde ya exista espacio de imagen), también tras refresh del mismo pedido. Cargar mediante `EnverImage`/`ImageSource`; para ausencia, carga, caducidad o fallo, conservar el placeholder actual en la superficie correspondiente. Usar la URL vigente de la proyección, sin arrastrar la de otro ID ni mantenerla tras un `null` confirmado. Conservar recursos locales y avatar actual; no hay avatars remotos nuevos ni datos inventados. | Seguimiento | A8 |

**Textos propuestos, pendientes de Producto:** «Editar teléfono», «Guardar teléfono», «Volver al alta», «Ingresa un teléfono con código de país, empezando con +.», «Reintentar inscripción», «Verificar elegibilidad», «No pudimos confirmar tu elegibilidad.», «Tu cuenta todavía no está habilitada para aceptar pedidos.» y «Continuar sin foto». El resto de la recuperación se describe en §8; no mostrar códigos HTTP, `code`, campos internos ni `detail` crudo en UI.

## 5. Requisitos no funcionales

- Solo una solicitud de escritura activa por intención; sin bucles de reenvío, reducción de intervalo del feed ni objetivo de latencia sin medición. Capturar tiempos de estado/resultado en pruebas sin cambiar la entrega de avisos.
- Mantener Kotlin/Compose y la configuración vigente. Una dependencia de carga remota, si se necesitara, requiere justificación, compatibilidad con el stack documentado y autorización separada; este borrador no elige librería ni autoriza cambios de build.
- Controles con etiquetas accesibles; comunicar error, progreso y espera por texto, no solo por color. No mover foco o pantalla por un fallo ni emitir mensajes duplicados para la misma acción.

## 6. Criterios de aceptación observables

| ID | Dado / cuando / entonces |
|---|---|
| A1 · Perfil | Dado un perfil sin teléfono o con número a corregir, cuando se abre desde el alta y se guarda un E.164 distinto, entonces el PATCH lleva solo `phone`; solo se muestra el cambio confirmado. Vacío, inválido o sin cambios no envían PATCH. Atrás/«Volver al alta» restituye el paso de origen y no inicia el alta. Si se pierde la respuesta, la lectura distingue valor aplicado de no confirmado, sin reenviar en automático. |
| A2 · Consentimiento y alta | Dados consentimiento explícito y versión validada, al enviar se observa exactamente un POST y luego GET de estado en el caso normal o incierto. GET `true` habilita el avance; `false` no; error/null no confirma nada y «Verificar elegibilidad» solo hace GET. Si falta consentimiento o versión confirmada, o si la versión cambió y no hay nuevo consentimiento, se observan cero POST. |
| A3 · Accept | Dado un pedido visible y elegible para la acción, al tocar el CTA se observa GET de estado seguido de un único POST sin body solo con `true` vigente. Si el GET devuelve `false` o falla, hay cero POST incluso si el cliente tenía un `true` previo. Si la cuenta o el pedido cambia durante la lectura, no se envía el POST. 403 conserva sesión y no avanza; 409 relee el mismo pedido. |
| A4 · Recuperación | Dados 400/401/403/404/409/429/500/503 y fallo de red (incluido HTTP sin envelope), cuando se ejercitan las operaciones del alcance, se observa la acción de §8, un solo mensaje funcional y diagnóstico redactado. Con `Retry-After` válido no se repite antes del plazo ni al vencer, y un doble toque no duplica la escritura. Sin cabecera válida la espera local es acotada y no autoriza éxito ni envío automático. |
| A5 · Aviso y nombre | Dado un aviso para A y otro pedido B visible o previamente abierto, al tocar el aviso en frío o caliente se consulta y abre A aunque no esté en el feed; el ID espera si hay onboarding. Un resultado denegado, no encontrado o con ID B no abre B. Al refrescar A, un nombre nuevo prevalece; si falta, solo se conserva el de A en la misma cuenta. B nunca hereda el nombre de A. |
| A6 · Regresiones | Dados pedidos en estados y roles representativos, al cancelar o intentar una transición se mantienen actor, estado, motivo local, retorno y contrato de cuerpo vacío donde corresponda. Un 409 provoca relectura sin éxito simulado. La recompensa existente se verifica sin rediseño (P7): pedido propio publicado sin asignar, total confirmado por servidor y misma clave/payload para reintentar la misma intención. |
| A7 · Subida | Dado JPEG/PNG sintético, la reserva 201 por sí sola no adjunta nada. El PUT envía al origen oficial bytes, MIME y longitud exactos; no sale Bearer hacia otro origen. Solo 200 con ID coincidente adjunta la foto. Reserva vencida, tamaño/MIME inválido o ID incongruente no adjuntan; sin foto se puede continuar sin ampliar permisos. |
| A8 · Render | Dada una URL válida del pedido A, aparece su foto en las superficies aplicables al abrir y tras refresh. Con `null`, URL vencida o fallo se ve el placeholder actual, sin foto de B ni avatar de sustitución. El cargador no envía el Bearer de la API al leer `imageUrl`. |

## 7. Comportamiento actual que debe conservarse

- [Baseline visual §§1.5–1.10, 2–4, 6–7](../../docs/ENVER_UI_BASELINE.md): encabezado y barra inferior únicos (64 dp, iconos sin etiquetas), secciones, tema, tipografía y geometría. Conservar zona de imagen de 140 dp de las tarjetas de Inicio, preview de cámara de 180 dp y controles actuales «Quitar» / «Tomar otra». El formulario mínimo de teléfono y los nuevos estados descritos son las únicas adiciones a Perfil/alta.
- Superficies a comparar: Perfil, reglas/alta/bienvenida y Home del rescatista, detalle/seguimiento y cancelación de pedido, Inicio/detalle de artículo, y wizard en foto/confirmación. Preservar Atrás, borrador, pasos, navegación y sesión existentes salvo el retorno explícito Perfil → alta y la resolución por ID aquí descritos. No recrear los placeholders históricos de la baseline donde ya hay UI funcional.
- Capturas antes/después pendientes; los frames del repartidor no están inventariados en detalle en la baseline. Usar el artefacto de referencia identificado y comparar con revisión humana. Si falta hardware, declarar revisión estática como tal, no equivalencia visual en ejecución.

## 8. Casos límite y errores

Clasificar por HTTP y `code` reconocido de la ficha si existe; tolerar respuesta no JSON o vacía sin atribuir causa. Aplicar únicamente a operaciones del alcance, sin cambiar políticas globales.

| Categoría | Respuesta observable esperada |
|---|---|
| 400 validación; 413 tamaño; 415 formato | Pedir corregir campo, tamaño o formato según la operación; no reintentar con la misma entrada. |
| 401 sesión; 403 permiso | En ruta protegida, 401 usa la recuperación de sesión existente. 403 mantiene sesión y explica que la cuenta/acción no está habilitada; no re-login por un 403 genérico. |
| 404 recurso/reserva | No afirmar si existe un pedido no visible. En Media, revisar sesión y reserva; ofrecer nueva reserva solo si corresponde. |
| 409 conflicto | `rescuer_phone_required` → edición en Perfil; `rescuer_rules_version_conflict` → validar versión y renovar consentimiento, no probar versiones; `order_state_conflict` → releer pedido; `media_not_usable` → no adjuntar, revisar reserva; conflicto de idempotencia → no cambiar clave para forzar la escritura. Conflicto sin `code` reconocido no se atribuye a teléfono o reglas. |
| 429 espera; 500/503 o red | Mantener datos confirmados y distinguir espera, indisponibilidad y falta de conexión sin atribuir una causa interna. Respetar `Retry-After` válido en segundos para el ámbito de la operación, incluso en recuperaciones relacionadas cuando corresponda; sin valor válido, espera local acotada pendiente de acordar. Mostrar cuándo se puede volver a intentar, no disparar otro POST al vencer el plazo. Tras una escritura incierta, reconciliar con la lectura contratada si existe antes de permitir repetir; sin lectura contratada de Media, no presumir subida ni adjuntar. |

## 9. Seguridad y privacidad

- Bearer solo para la API protegida en el origen HTTPS oficial; no seguir redirección de subida fuera de ese origen. Para lectura de `imageUrl` usar la URL entregada por el servidor sin reutilizar credenciales API. Aislar datos/borradores por cuenta; al salir o cambiar sesión no aplicar respuestas pendientes de la cuenta anterior.
- Usar los permisos contextuales existentes: cámara al tomar foto, ubicación al interactuar con mapa, notificaciones al activar guardia donde aplica. Mantener denegación recuperable y foto opcional. No ampliar permisos, almacenamiento persistente ni agregar galería.
- Logs operativos: operación o ruta parametrizada, etapa, HTTP/categoría conocida y duración; sin JWT, headers de autorización, cuerpos, `detail`, teléfonos, nombres, ubicación, fotos, nombres de archivo, CLABE ni URLs temporales. Correlación de soporte, si existe, solo por canal restringido con evidencia redactada; no inferir `traceId` de la captura Oppo.

## 10. Exclusiones explícitas

- No tocar CLABE propia ni por pedido (`E2E_PENDING` por pedido), paso bancario, pagos, captura de datos bancarios reales ni habilitación de transferencias. Tampoco cambios en eliminación de cuenta, reportes con adjuntos o avatar de Perfil.
- Ningún endpoint nuevo; no modificar entrega de notificaciones (emisor, registro FCM, frecuencia de polling, dedup, permisos o canales) sin evidencia y revisión separada. Un aviso observado no prueba origen FCM.
- P7 recompensa y P8 cancelación/transiciones se preservan y verifican, no se rediseñan. P9 no inventa rúbrica ni cierra T7.2. FT-12 firmado, plan, tareas, código y configuración quedan fuera de esta redacción.

## 11. Riesgos y dependencias

| Punto | Riesgo o vacío | Condición y responsable |
|---|---|---|
| P0/P5 | Tres 503 Oppo sin causa ni estado posterior. Flag, versión efectiva y disponibilidad no confirmados. | Backend/Infra: correlacionar ventanas con zona/desfase en canal restringido y contrastar digest, flags, versión y dependencias de las instancias DEV (`api-a`/`api-b`) según §12; no dar por diagnosticado. Producto/QA: fixture institucional activo autorizado. |
| P1/P2/P3 | Samsung y ejecución de los flujos con el APK identificado no confirmados; el gate previo no prueba esos recorridos. | QA: disponer de los dos equipos, cuentas distintas y hash de cada APK; identificar origen del aviso solo si puede comprobarse. |
| P4/P6/P7/P8 | No hay E2E reciente de foto, permisos, recompensa ni cancelación; una URL proyectada no prueba render. | Android/QA: fixtures sintéticos, visibilidad autorizada y comparación visual, sin capturar PII. |
| P9 | [Matriz derivada de 16 áreas](../../docs/MATRIZ_16_AREAS_PRUEBAS_DERIVADA.md) no sustituye rúbrica oficial; faltan las 26 preguntas del propietario. | Producto/propietario aporta fuente; QA vincula evidencia cuando exista. T7.2 pendiente. |
| P10 | Sin aprobación humana ni cierre de producción. | Revisor humano evalúa alcance, evidencia y Fase A antes de pasar a plan. |

## 12. Decisiones pendientes

| Decisión | Quién valida | Condición |
|---|---|---|
| Reglas a mostrar y versión autorizada por entorno | Producto + Backend | Confirmar correspondencia entre texto consentido y versión runtime antes de habilitar el envío. |
| Textos definitivos, retorno al alta y espera local sin `Retry-After` válido | Producto + Android/QA | Acordar mensajes por categoría y límites verificables de espera; no copiar sin revisión el backoff del polling de pedidos. |
| Fixture DEV, diagnóstico 503 y disponibilidad para verificación física | Backend/Infra + QA | Confirmar prerrequisitos, artefactos, ventanas de prueba y aprobaciones; distinguir no ejecutado de bloqueado o fallido. |

## 13. Verificación prevista (sin ejecución en este borrador)

- **JVM:** A1–A4 con dobles de transporte/tiempo para cuerpo y método PATCH, consentimiento, orden POST→GET y GET→accept, resultados ambiguos, cambio de cuenta, doble toque, categorías y cooldown. A5–A8 con fixtures de ID/nombre/URL, regresiones de actor/estado, bytes exactos, límites, origen y ausencia de credenciales en logs o lectura de imágenes. El doble de PATCH no acredita envío real desde Android. Gate pendiente: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
- **Físico (Oppo solicitante, Samsung rescatista; ambos pendientes):** con fixture autorizado comprobar PATCH real y persistencia por lectura, retorno y reintento explícito; verificar POST y GET posterior, más aceptación real solo tras GET `true`, y los negativos `false`/desconocido sin POST. Publicar un pedido en Oppo, tocar el aviso en Samsung con arranque frío y con app abierta, comprobar ID, `requesterName` y refresh; verificar cancelación y 409 con los roles pertinentes y recompensa sobre un pedido propio sin asignar. Probar cámara contextual, denegación/continuación sin foto, subida y render en ambos roles, URL ausente/vencida y placeholder. No provocar indisponibilidad en producción para probar errores.
- **Evidencia requerida (P3/P10):** dispositivo, versión y hash de APK, entorno/fixture no identificable, horas con zona, esperado/observado y capturas redactadas de las superficies afectadas. Adjuntar resultados reales de gate y, si se autorizan y hay dispositivo, `.\gradlew.bat :app:connectedDebugAndroidTest`. Sin dispositivo o fixture, registrar limitación y evidencias faltantes; ni la revisión textual ni el gate histórico sustituyen E2E.
- **Propuesta de precisión para Fase A:** el éxito de Enrollment se prueba con HTTP 200 seguido de GET, no con el 201 que usa el fixture histórico de serialización. Verificar PATCH en el transporte efectivo, además del doble. Para avisos, una recreación no vuelve a abrir un evento consumido y un toque nuevo al mismo ID se procesa una vez. La ronda física corresponde al propietario sobre la versión final consolidada; no es requisito para completar los slices Android ni sus pruebas automatizadas.

## 14. Aprobación humana

| Campo | Valor |
|---|---|
| Estado de aprobación | **Aprobada — Fase A (v1)** |
| Revisor humano | Propietario / usuario de esta conversación |
| Fecha de aceptación expresa | 2026-12-04 |
| CHECKLIST_PR Fase A (1.1, 4.3-A, 5.2-A; fases B/C reservadas) | Resuelta; véase [registro §12](../../CHECKLIST_PR.md#12-registro-de-aprobación-por-fase). |
| Sin conflicto con la constitución | Verificado para Fase A: alcance y preservación declarados, sin permisos nuevos ni autorización de implementación. |

Evidencia de revisión: **1.1** §§1–6 y 10 (alcance y aceptación), **4.3-A** §§4, 7 y 8 (comportamiento visible y preservación), **5.2-A** §9 (permisos existentes en contexto, ninguno nuevo). Firma: mensaje «Apruebo la Fase A de FT-13 v1». Las fases B y C no se aprueban con esa firma.
