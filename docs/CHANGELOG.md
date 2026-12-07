# ENVER — Changelog

## DevSecOps — Cierre técnico (2026-12-07)

- H22 (latente): el marcador solo recibe «+» y dígitos (`numeroMarcable`); se bloquea la inyección de códigos MMI/USSD.
- Nuevas pruebas: `SecurityMarcadorTest` (3) y `RegresionPantallasUiTest` (4, en dispositivo).
- Verificación completa: unitarias 682/0, instrumentadas 17/17, análisis estático, secretos y dependencias sin hallazgos (`docs/DEVSECOPS_AUDIT.md` §14).

## DevSecOps — Decisiones del propietario (2026-12-07)

- H21: el token FCM queda excluido de los respaldos (`backup_rules.xml`, `data_extraction_rules.xml`); el resto de los datos se sigue respaldando.
- La CLABE copiada se marca como sensible en Android 13+ (`PortapapelesSensible`); la función de copiar no cambia.
- Documentado y sin aplicar: plan de pinning con Backend, FLAG_SECURE en el pago, minSdk, pendientes de Backend (`docs/DEVSECOPS_AUDIT.md` §13).

## DevSecOps — Endurecimiento sin cambios funcionales (2026-12-07)

- CI: Gitleaks, OSV-Scanner, Semgrep CE, CodeQL; actions fijadas por SHA; imágenes por digest; Dependabot con *cooldown*; bloqueo de dependencias (`app/gradle.lockfile`).
- Release: R8 activado; `Log.d/v/i` eliminados; `release-build.yml` manual (APK sin firmar + SBOM + SHA-256, sin `mapping.txt`).
- Seguridad: moderación de texto resistente a Unicode (H20); `distributionSha256Sum` en el wrapper.
- Pruebas: +18 JVM (659 → 677) y +11 instrumentadas (Keystore, foto sin GPS, deep links) ejecutadas en un OPPO CPH2205.
- Sin cambios de pantallas, navegación, contratos HTTP ni reglas de negocio. Detalle: `docs/DEVSECOPS_AUDIT.md` §11-§12.

## FT-13 — Alta de rescatista: finalizar el Paso 2 (2026-12-05)

- A solicitud expresa del propietario en esta conversación, finalizar el Paso 2 es la acción de inscripción y sustituye el CTA separado «Enviar inscripción», sin añadir CTA ni pantalla de autorización. Se reutilizan «Completar tu perfil de repartidor» (con la validación existente) y «Omitir por ahora» (sin datos bancarios), sin modificar `RescuerBankScreen`, campos ni validaciones.
- El host controla el checkbox de reglas por sesión y par: desmarcado no avanza, marcado llega al Paso 2 sin D2. Flecha/Back desde el Paso 2 conservan la marca dentro del flujo; salir o rechazar la limpia. No se persiste la marca ni se conserva el borrador bancario entre pantallas.
- Sin reglas autorizadas, aviso temporal al finalizar y **cero POST**; con fixture autorizado, una acción con guard, GET previo, un POST y GET posterior. No se añadió un mecanismo externo ni hay endpoint de reglas. D2 sigue pendiente del texto y versión canónicos y del mecanismo de entrega confirmado; C2 exige `acceptedRules: true` y `rulesVersion`. El flag vigente no se probó; los 503 históricos no equivalen al aviso local. [Auditoría §13.2](INTEGRACION_BACKEND_AUDIT.md#132-alta-de-rescatista-finalizacion-del-paso-2).
- Gate aportado: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (3m31s)**; XML **536 pruebas / 59 suites / 0 fallos, errores u omisiones**, lint **0 errores**, `git diff --check` limpio. `visual-preservation` señaló estáticamente la diferencia frente al CTA histórico; la solicitud del propietario no acredita equivalencia ni cierre visual. Sin DEV, instrumentación ni instalación; sin cierre de FT-13.

## FT-13 — Alta de rescatista: T2.4/T2.5, evidencia local anterior (2026-12-05)

- `UsersApi` exige versión explícita en el método heredado sin consumidores productivos y comparte la validación ASCII; `academic-v1` ya no es el valor por defecto. Si un POST ambiguo se concilia con GET `false`, `AltaRescatista` conserva el problema normalizado y `RescuerFlowHost` muestra un mensaje seguro sin habilitar la cuenta.
- `AltaRescatistaTest`: cliente normal con el ejemplo (solo GET), POST 200 → GET `false` y POST 503 → GET `false`. `UsersApiContractTest`: 200 con versión explícita. Gate aportado: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (4m4s)**, **535 pruebas / 59 suites / 0 fallos, errores u omisiones**, lint **0 errores**. APK parcial, no instalado.
- [Auditoría §13.1](INTEGRACION_BACKEND_AUDIT.md#131-alta-de-rescatista-bloqueo-antes-del-post): sin fixture el aviso se genera antes del POST, no es un nuevo 503. D2 sigue sin fuente contractual para el par de reglas y su entrega en DEV; los tres 503 históricos siguen sin diagnóstico. PATCH T1.1/T1.2 no implementado (D1); correlación D4 solo en loopback. Sin cierre de FT-13.

## FT-13 — Evidencia parcial, sin cierre (2026-12-05)

- [Registro T7.3 y trazabilidad](INTEGRACION_BACKEND_AUDIT.md#13-ft-13-verificacion-parcial): gate exacto verificado por el agente principal, **BUILD SUCCESSFUL (24s)**, **532 JVM / 59 suites / 0 fallos, errores u omisiones**, lint **0 errores**. APK parcial identificado por SHA-256, no instalado. Preservación solo estática.
- El propietario decidió «Mantener alcance actual»: sin más cambios funcionales, T6.1–T6.3 abiertas. P sigue bloqueado; D2/D4 y diagnóstico de los 503 históricos quedan pendientes. Sin ronda física, aceptación humana de Fase C ni cierre de FT-13.

## FT-13 — Preparación para revisión humana

- Se revalidó la línea base Android: build, 422 pruebas JVM y lint sin errores. [Seguimiento técnico de FT-13](INTEGRACION_BACKEND_AUDIT.md#seguimiento-ft-13-antes-de-aprobación): límites de cobertura de Enrollment y PATCH, correlación HTTP pendiente y eventos repetidos de notificación. Sin implementación aceptada; ronda física reservada para el APK final.

## FT-12 — Auditoría documental integral P0–P10 (2026-12-04)

- Se consolidaron el contraste de catálogos, la matriz de brechas y responsables, el contrato de media e imágenes y el reporte de los tres 503 de alta en la [auditoría §12](INTEGRACION_BACKEND_AUDIT.md#12-auditoría-integral-ft-12-p0p10). La guía anterior se conserva con aviso de supersesión. No hay cambios funcionales.
- El agente principal verificó solo Oppo por ADB (APK distinto del local, sin instalar), `/health` 200 como liveness y gate **BUILD SUCCESSFUL (12s)**, unitario **UP-TO-DATE**, XML previos **422/55/0** y lint **0 errores**. El Logcat solo acredita los códigos de alta, no su causa ni la elegibilidad resultante.
- La suite JVM existente se reejecutó por separado con éxito. [FT-13 Backend 2.0](../specs/FT-13-backend-20/spec.md) queda como borrador, sin cambios de producción.
- Quedan abiertos el diagnóstico backend, la revisión SDD de las correcciones y las pruebas físicas. No se certifica E2E, FCM ni producción.

## FT-12, slice P0–P4: alta, aviso local y nombre del solicitante (2026-12-04)

- **P0 · Alta de repartidor:** el CTA de bienvenida antes enviaba el enrollment y un fallo de perfil podía reiniciar la primera visita. Ahora se distingue teléfono ausente de teléfono no verificado y se envía el `POST` antes de bienvenida. Solo `Ok` con `rescuerEnabled=true` persiste el alta por cuenta y muestra bienvenida; su CTA solo navega. `GET /users/me/rescuer-status` recupera el alta al reabrir. El estado local no autoriza `accept`. La edición de teléfono desde Perfil queda pendiente por separado: hoy no existe en esa pantalla.
- **P1 · Aviso local:** `orderId` y rol `rescuer` viajan en un `PendingIntent` con URI única por pedido. `MainScaffold` no consume el ID antes de tiempo; onboarding lo deja pendiente hasta Home. Home consulta `GET /orders/{id}` independientemente del feed, valida el ID y la asignación para pedidos no publicados que se puedan abrir, y muestra el error del aviso por separado.
- **P2 · Nombre:** `OrderDetail.requesterName` se propaga al modelo y al detalle de repartidor. El refresh solo conserva el nombre anterior si es el mismo ID y el detalle no trae uno.
- **P3 · Gate ejecutado:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --max-workers=2` → **BUILD SUCCESSFUL (3m55s)**, tras intentos expirados a 300/360 s. XML: **422 pruebas, 55 suites, 0 fallos/errores/saltos**; lint: **0 errores**. Nuevos casos en `OrdersApiContractTest` y `PedidoDetalleSolicitanteMapperTest` (+8 netas); dedup y contrato `UsersApi` ya existían.
- **P4 · Evidencia y pendientes:** revisión visual solo estática, sin capturas; el baseline no inventaría los frames de repartidor. Sin prueba instrumentada ni E2E en este slice. Pendiente Oppo→Samsung (un solo dispositivo ADB): confirmar cuenta/flag del backend y `200` con `rescuerEnabled=true`, tap en frío y caliente, y nombre real. Deuda preexistente sin corregir: polling activo al abrir detalle interno y error de push `requester` con una selección previa. Sin firma humana ni commits/push/PR. Ver [auditoría §11D](INTEGRACION_BACKEND_AUDIT.md#11d-ft-12-slice-p0p4-alta-aviso-local-y-nombre-del-solicitante).

## P0 aceptación + P1 latencia de aviso (2026-12-04)

Hechos verificados con gates reales. Sin commits/push/PR.

- **P0 «Tomar este rescate»:** causa raíz = mensaje de elegibilidad renderizado **dos veces** (gate estático + `mensajeError` del host) y accept **nunca invocado** cuando `rescuerEnabled` era `null`/`false` con el botón aún habilitado. Fix: `ElegibilidadAceptar` (fuente única de mensaje; `false` → botón off; `null` → **reconsulta** `rescuer-status` y solo acepta si el servidor devuelve `true`). Home: «Revisar elegibilidad» (`null`) vs «Reintentar inscripción» (`false`). Sin aceptación simulada ni bypass.
- **P1 latencia:** traza = polling de feed 5 s (solo pantalla visible) + 2 GET secuenciales; FCM bloqueado (sin `google-services.json`/registro/emisor). Optimización: `listarDisponibles` + `listarAsignados` **en paralelo** (ciclo `5 s + max(T1,T2)`); intervalo sin cambios (sin medición en dispositivo).
- **Tests:** `ElegibilidadAceptarTest` (6 casos: true/false/null/DEMO/sin-duplicado).
- **Gates:** `assembleDebug` + `testDebugUnitTest` + `lintDebug` → **414 tests / 0 failures / 54 suites · lint 0 errors**.
- **Pendiente:** E2E físico Oppo→Samsung; cuenta Samsung con `rescuerEnabled=true` en servidor; medición de latencia en hardware; push FCM; T7.2; sin commits/push/PR.

## Cierre P5–P8 + contrato nuevo (2026-12-04)

Hechos verificados con gates reales. Sin commits/push/PR.

- **Recompensa restaurada:** `POST /orders/{id}/increase-reward` del contrato `DocumentacionActualizada` cableado en UI (`EsperaPublicacionScreen` + `PedidoFlowHost`); API ya tenía tests de ruta/cuerpo/Idempotency-Key.
- **P7 CAPEND:** comentarios obsoletos corregidos en `src/main` (grep CAPEND = 0); DEMO en UI solo tras `esDemo`.
- **P5/P6/P8 verificados** sin cambio de código (backoff 503, permisos contextuales, cancelación con tests).
- **Gates:** `assembleDebug` + `testDebugUnitTest` + `lintDebug` → **408 tests / 0 failures / 53 suites · lint 0 errors**.
- **P9:** matriz de 16 áreas **derivada** del inventario del contrato → `docs/MATRIZ_16_AREAS_PRUEBAS_DERIVADA.md` (no es la lista oficial T7.2; sin texto fuente en repo).
- **Pendiente:** T7.2 26 preguntas; pruebas físicas; push FCM; sin commits/push/PR.

## Cierre de bloque: migración Google Maps → MapLibre+OpenFreeMap, feed por cursor y deep-link push con reconsulta (2026-12-04)

Hechos verificados con gates reales ejecutados el 2026-12-04. Sin commits/push/PR.

### Cambios
- **MapLibre + OpenFreeMap (reemplaza Google Maps):**
  - `gradle/libs.versions.toml`: eliminados `mapsCompose` 6.12.2 y `playServicesMaps` 20.1.0; añadido `maplibreAndroid = "13.7.1"` → librería `org.maplibre.gl:android-sdk-opengl` (OpenGL ES, minSdk 24).
  - `app/build.gradle.kts`: eliminados `leerMapsApiKey()`, `manifestPlaceholders["MAPS_API_KEY"]` y las dependencias maps-compose/play-services-maps; añadido `libs.maplibre.android`.
  - `app/src/main/AndroidManifest.xml`: eliminado el meta-data `com.google.android.geo.API_KEY` (sin API key de Google).
  - `EnverApp.kt`: `MapLibre.getInstance(this)` en `onCreate` (antes de crear cualquier MapView).
  - `CreateOrderStep2Screen.kt`: mapa reescrito con `AndroidView` + `MapView` (SDK crudo) + estilo OpenFreeMap Liberty `https://tiles.openfreemap.org/styles/liberty`; lifecycle del MapView con `LifecycleEventObserver`; pin por `MarkerOptions().position()`; click vía `addOnMapClickListener`; contrato `selectedLat`/`selectedLng` preservado; Geocoder y permisos FusedLocation conservados. **Mismo layout de siempre:** 240dp de alto, esquinas 24dp, overlays idénticos.
  - Nota: `maplibre-compose` 0.21.0 exigía compileSdk 37.2 (proyecto en 37.1) → se usó el SDK crudo; no se tocó `compileSdk`.
- **Feed con paginación por cursor** (`ApiPedidoSolicitanteRepository.kt`): `MAX_PAGINAS = 10`; `listarMisPedidos`/`listarDisponibles`/`listarAsignados` recorren `cursor`/`nextCursor`, acumulan con `distinctBy { it.id }`; cualquier página con error → `null` (≠ `emptyList()`).
- **Deep-link push → reconsulta al backend:** `AppNavHost.kt`/`MainScaffold.kt` reciben `orderIdPush`, `pushRole`, `onPushPedidoConsumido`; al recibir push con sesión se ejecuta `consultarEstado(id)` (**GET /orders/{id}**) y se abre `PedidoFlowHost` con el estado **REAL** (solicitante) o se entra a modo repartidor; sin sesión no se consulta; error/503 → mensaje honesto en la lista (`PedidosScreen.mensajeExterno`), sin inventar etapa. `RescuerFlowHost.kt`/`RescuerHomeScreen.kt` con `orderIdPush`: si el pedido aparece en el feed tras cargar, se abre su subflujo.
- **Documentación:** `docs/INTEGRACION_BACKEND_AUDIT.md` §10 (cierre), `docs/CONTRATO_FCM.md` (deep-link reconsulta `GET /orders/{id}`; registro de token y emisor siguen **NO IMPLEMENTADOS**), `docs/ENVER_CURRENT_STATE_AUDIT.md` (fila Paso 2 → MapLibre/OpenFreeMap sin API key), `docs/ENVER_UI_BASELINE.md` (descripción del mapa actualizada, valores de layout iguales), `Memoria.md` entrada de estado.

### Verificación (evidencia real, 2026-12-04)
- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` → **BUILD SUCCESSFUL — 389 tests, 0 failures, 52 suites**.
- `.\gradlew.bat :app:lintDebug` → BUILD SUCCESSFUL (solo warnings de deprecación preexistentes `Icons.AutoMirrored`/`Divider`).
- `compileDebugKotlin` → OK tras la migración de mapa.

### Bloqueos (no verificado — NO aprobado)
- Backend en **503** (`temporarily_unavailable`) en todas las rutas de negocio → E2E físico (Oppo/Samsung), aceptación real, push entrante y multidispositivo en vivo: **BLOQUEADO**.
- Sin `app/google-services.json` ni emisor FCM en backend → push real no verificable (sin el JSON el plugin google-services no se aplica; build verde intencional).
- Sin endpoint de refresh token → sesión limitada a `expiresIn` (900 s).

---

## Auditoría funcional de Inicio/Perfil/Pedidos y cierre del punto 1 (2026-11-25)

Rama `feat/auth-api-integration` (sin commit/push — requieren autorización humana). Objetivo: auditar el funcionamiento real de Inicio y Perfil, retirar opciones que aparentaban funciones no implementadas y alinear textos con el contrato real, sin inventar datos ni funciones.

### Cambios
- `ui/screens/perfil/PerfilScreen.kt`: «Modo Solicitante» era un `Button` con `onClick = {}` → etiqueta estática (mismos colores/forma); «Perfil de Repartidor ¡Activo!» → «Próximamente»; teléfono «+52 (81) 1982-4411» y CLABE «Spin by Oxxo (••••9012)» → «Sin teléfono registrado» / «Sin método de pago registrado» con aviso «Próximamente» (el backend no expone esos datos); «Ver todas» → «Aún sin entregas»; badge «0 Activas» → «Próximamente»; importaciones sin uso eliminadas.
- `ui/screens/usuario/UsuarioUi.kt`: nuevas constantes `TELEFONO_NO_DISPONIBLE`, `PAGO_NO_DISPONIBLE`, `PROXIMAMENTE`, `ENTREGAS_VACIO` (estados vacíos honestos, sin cifras inventadas).
- `ui/screens/onboarding/WelcomeSuccessScreen.kt`: se retiró la promesa de activar el rol de Repartidor desde el perfil; ahora indica que se habilitará en una próxima actualización.
- `ui/screens/pedidos/PedidosScreen.kt`: el buscador filtraba solo producto/costo; ahora también aula (facultad) y repartidor (solicitante), coherente con su placeholder.
- Se conservan los datos de demostración del catálogo aprobados en FT-02 (solicitante/valoración solo visibles en el detalle del artículo).

### Decisiones de producto / deuda (documentadas, no modificadas)
- La app inicia siempre en Bienvenida/Login: no hay restauración de sesión al reabrir (el token persiste, pero se exige login). Sin endpoint de perfil, una cuenta ya existente en un dispositivo sin registro previo muestra placeholders neutros.
- Sin guardia de UI para token expirado porque aún no se consumen endpoints autenticados.
- Insignia «Resuelve Rápido»: ambigua; el producto debe definir si es real o informativa.
- `specs/FT-05-perfil/spec.md` describe un perfil sin botones: es histórica y no refleja la implementación actual.

### Verificación (evidencia real)
- `:app:testDebugUnitTest` → **75/75, 0 fallos** (nuevos: `UsuarioUiTest.datos_sin_backend_muestran_estado_vacio_honesto`, `SessionManagerTest.login_con_el_mismo_correo_en_mayusculas_conserva_identidad`, `SessionManagerTest.sesion_e_identidad_sobreviven_a_un_nuevo_gestor_tras_reinicio`).
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL; `:app:assembleDebug` → BUILD SUCCESSFUL; `:app:lintDebug` → BUILD SUCCESSFUL, 0 errores / 28 warnings + 1 hint.
- Pruebas en dispositivo NO ejecutadas: `adb devices -l` sin dispositivos (bloqueado).

---

## Auditoría global de datos ficticios y consistencia de identidad (2026-11-20)

Rama `feat/auth-api-integration` (sin commit/push — requieren autorización humana). Objetivo: eliminar datos ficticios presentados como información real del usuario y garantizar consistencia de campus, dominio y nivel en toda la app.

### Origen real de los datos de identidad
- El JWT de login solo trae `sub/jti/iss/aud/iat/exp` (verificado en `JwtTokenIssuer.cs` del backend): sin claims de nombre/correo. El registro devuelve `id`, `fullName` y `email`; esos metadatos (sin contraseña) se guardan CIFRADOS con Android Keystore tras el 201 y se leen para saludo/perfil. Si no hay identidad fiable, se muestran placeholders neutros («¡Hola!», «Tu Nombre», «Correo no disponible») — nunca datos inventados.
- Cambio de cuenta: al iniciar sesión con un correo distinto al de la identidad guardada, ésta se descarta antes de abrir la sesión (nunca se muestran datos del usuario anterior).

### Cambios
- `ui/components/common/EnverGlobalHeader.kt`: campus "Campus Central - Monterrey" → "Campus Central Tula-Tepeji" (usando `ValoresPerfil.CAMPUS`, único en todas las pantallas).
- `ui/screens/onboarding/WelcomeSuccessScreen.kt`: "Campus Asignado: Central UTTT" → "Campus Central Tula-Tepeji"; iniciales y nombre reales del registro (antes "MA" / "Mateo Alarcón").
- `ui/screens/home/HomeScreen.kt`: banner de verificación "@tec.mx o credencial oficial." → "@uttt.edu.mx o credencial oficial." (dominio institucional corregido).
- `ui/screens/perfil/PerfilScreen.kt`: insignia "Semana Parciales" con "5 rescates de calculadoras y cargador" → "Sin rescates registrados en esta semana" (eliminado contador ficticio que contradecía rescates: 0).
- `ui/screens/usuario/UsuarioUi.kt` (ya existente): `ValoresPerfil` centraliza `CAMPUS = "Campus Central Tula-Tepeji"`, `COMUNIDAD_POR_DEFECTO = "@uttt.edu.mx"`, `NIVEL = "Nivel 1 · Rescatista"` y estadísticas en cero.

### Datos ficticios retirados en esta tarea
"Campus Central - Monterrey" (header global), "Central UTTT" (WelcomeSuccess), "@tec.mx" (banner Home), "5 rescates de calculadoras y cargador" (insignia Perfil).

### Estados ficticios documentados como deuda (no aprobados para modificar)
Teléfono "+52 (81) 1982-4411", CLABE "Spin by Oxxo (••••9012)", insignias de mérito, "Modo Solicitante" y "Perfil de Repartidor ¡Activo!" en `PerfilScreen` son datos ficticios no enumerados en el alcance; requieren decisión del propietario antes de tocarlos (AGENTS §2: no expandir alcance).

### Investigación: desaparición del nombre del usuario
No se encontró ningún bug que haga desaparecer el nombre. El flujo de identidad implementado en la tarea 4 es correcto: registro guarda `fullName`/`email` cifrados; `guardarSesionDeLogin` conserva la identidad si el correo del login coincide y la descarta si es otra cuenta; la expiración del token (900 s) borra solo el token, no la identidad; el cierre de sesión borra todo. Sin registro previo en el dispositivo, `identidad()` devuelve null y se muestra el saludo genérico «¡Hola!» por diseño (no existe endpoint de perfil para recuperar el nombre de una cuenta ya existente).

### Verificación (evidencia real)
- `:app:testDebugUnitTest` → **72/72, 0 fallos** (27 `AuthApiIntegrationTest`, 13 `SessionManagerTest`, 8 `UsuarioUiTest`, 11 `ValidacionEntradaTest`, 8 `ValidacionTarifaTest`, 4 `ValidacionHoraTest`, 1 `ExampleUnitTest`).
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL; `:app:assembleDebug` → BUILD SUCCESSFUL; `:app:lintDebug` → BUILD SUCCESSFUL, 0 errores / 28 warnings.
- Invariantes de seguridad: `AccesoPruebaDebug`=0, `DEV_TEST` en `local.properties`=0, permiso `INTERNET`=1.

---

## Limpieza de datos de demostración y personalización por identidad en Inicio/Perfil/Pedidos (2026-11-20)

Rama `feat/auth-api-integration` (sin commit/push — requieren autorización humana). Objetivo: eliminar datos ficticios presentados como información real del usuario y preparar Inicio y Perfil para la identidad del usuario autenticado.

### Origen real de los datos de identidad
- El JWT de login solo trae `sub/jti/iss/aud/iat/exp` (verificado en `Enver.API/Security/JwtTokenIssuer.cs` del backend, rama `develop`): sin claims de nombre/correo. El registro devuelve `id`, `fullName` y `email`; esos metadatos (sin contraseña) se guardan CIFRADOS con Android Keystore (misma clave del token) tras el 201 y se leen para saludo/perfil. Si no hay identidad fiable, se muestran placeholders neutros («¡Hola!», «Tu Nombre», «Correo no disponible») — nunca datos inventados.
- Cambio de cuenta: al iniciar sesión con un correo distinto al de la identidad guardada, ésta se descarta antes de abrir la sesión (nunca se muestran datos del usuario anterior).

### Cambios
- `data/session/Session.kt`: `Identidad(fullName, email)`; `TokenStorage` añade `saveIdentity/loadIdentity/clearIdentity`, `clearSession` (solo token al expirar) y `clear` (token + identidad al cerrar sesión).
- `data/session/KeystoreTokenStorage.kt`: identidad cifrada (`identity_enc`/`identity_iv`); fallo de descifrado → limpieza de la identidad (fail-safe).
- `data/session/SessionManager.kt`: `guardarIdentidadDeRegistro`, `identidad()`, `guardarSesionDeLogin(token, expiraEn, correo)` (descarta identidad si el correo no coincide); `cerrarSesionLocal()` limpia todo.
- `data/AuthRepository.kt`: registro 201 guarda `fullName`/`email` (del cuerpo o de lo escrito por el usuario); login usa `guardarSesionDeLogin`.
- `data/AuthGraph.kt`: expone `identidad(context)` (misma instancia de sesión, sin DI duplicado).
- `ui/screens/usuario/UsuarioUi.kt` (NUEVO, puro, probado en JVM): `saludo()` (solo primer nombre: «Aleks Andrew Garcia Granados» → «¡Hola, Aleks!», sin nombre → «¡Hola! 👋»), `iniciales()`, `nombre/correo/comunidad()` para perfil; `ValoresPerfil` con estadísticas en cero.
- `ui/screens/home/HomeScreen.kt`: saludo real, badge «Nivel 1 - Rescatista», «0 activos». El «Campus Central - Monterrey» del encabezado global se mantiene (texto congelado en la línea base; anotado como deuda para el propietario).
- `ui/screens/perfil/PerfilScreen.kt`: nombre/correo/comunidad reales (placeholder neutro si no hay), Nivel 1, Campus Central Tula-Tepeji, reputación 0/5.0, 0 entregas, 0 favores, 0 rescates. Teléfono, CLABE, insignias y roles de repartidor se mantienen (fuera del alcance de esta tarea; registrados como deuda).
- `ui/screens/onboarding/WelcomeSuccessScreen.kt`: iniciales y nombre reales del registro (antes «MA» / «Mateo Alarcón»).
- `ui/screens/pedidos/PedidosLocalState.kt`: eliminada `historialDemo` (2 pedidos ficticios); añadido `limpiar()`.
- `ui/screens/pedidos/PedidosScreen.kt`: el historial muestra solo pedidos locales del usuario; sin pedidos → estado vacío existente; el estado local se limpia al cerrar sesión (en `PerfilScreen`, ambas ramas de `onCerrarSesion`).

### Datos de demostración retirados
«¡Hola, Mateo!», «Mateo Alarcón»/«MA», «Nivel 4 - Rescatista», «Nivel 4 · Rescatista», «Comunidad @tec.mx» (perfil), «Tu Nombre», «Ing. en Tecnologías Computacionales · 5to Semestre», «ID: A01784920 · Campus Monterrey», «4.9 / 5.0», «34 valoraciones de alumnos», «14» entregas, «8 favores», «28» rescates, «4 obtenidas», «+14 activos», `historialDemo` (2 pedidos).

### Estados vacíos implementados
Saludo genérico, nombre/correo de perfil como placeholders neutros, «Todavía no tienes pedidos» (ya existente, ahora efectivo al eliminar el fallback de demostración).

### Verificación (evidencia real)
- `:app:testDebugUnitTest` → **60/60, 0 fallos** (27 `AuthApiIntegrationTest`, 13 `SessionManagerTest`, 8 `UsuarioUiTest` [nueva], 11 `ValidacionEntradaTest`, 1 `ExampleUnitTest`).
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL; `:app:assembleDebug` → BUILD SUCCESSFUL; `:app:lintDebug` → BUILD SUCCESSFUL, 0 errores / 28 warnings (5 nuevos `ApplySharedPref` en `KeystoreTokenStorage`, mismo patrón `.commit()` ya existente en ese archivo: escritura síncrona deliberada).
- Invariantes de seguridad: `AccesoPruebaDebug`=0, `DEV_TEST` en `local.properties`=0, permiso `INTERNET`=1. No hay secretos, tokens ni PII en los logs de diagnóstico.

### Límite y estado del backend
- El registro/login reales siguen bloqueados por el 503 de confianza de CloudFront (documentado en la entrada anterior); no hay E2E real. La identidad se prueba con el servidor local simulado y con la lógica de sesión.

### Pendientes de autorización (no aprobados)
- Pantalla de Perfil: inconsistencias de campus ("Campus Central - Monterrey" en `EnverGlobalHeader` y "Central UTTT" en `WelcomeSuccessScreen` vs "Central Tula-Tepeji" del perfil); teléfono "+52 (81) 1982-4411", CLABE "Spin by Oxxo", insignias ("5 rescates de calculadoras y cargador"), "Modo Solicitante" y "Perfil de Repartidor ¡Activo!" son datos ficticios no enumerados en esta tarea — requieren decisión del propietario antes de tocarlos (AGENTS §2: no expandir alcance).
- Capturas visuales en dispositivo: no hay dispositivo USB (`AUWK4HAMINSGKVS8` desconectado) — verificación solo por revisión de diff.

---

## Diagnóstico del fallo de registro — causa raíz en backend 503 + diagnóstico seguro en el cliente (2026-11-19)

**Causa raíz demostrada y LOCALIZADA EN CÓDIGO (no era la app)**: el 503 lo genera **`CloudFrontTrustAdapter`** (`Enver.API/Composition/CloudFrontTrustAdapter.cs:57-61` del repo backend, rama `develop`): la verificación de confianza CloudFront→origen (`X-Enver-Origin-Verify` = secreto + `CloudFront-Forwarded-Proto: https` + `CloudFront-Viewer-Address` ip:puerto) falla (`verified=false`) y, salvo `GET /health` exacto, devuelve 503 `problem+json` (`ApiProblemDetails.cs:35`) ANTES del routing. Evidencia: `GET /`, rutas inexistentes, `POST/HEAD /health` y `GET /health/` → **todos 503**; sólo `GET /health` → 200; `AuthenticationRequestLimitsMiddleware` queda descartado (passthrough cuando no hay metadata de endpoint). `/health` 200 NO acredita dependencias: es liveness sin checks. El mensaje del usuario corresponde a la rama 5xx de `AuthRepositoryApi` ⇒ la app recibió el 503.

### Cambios mínimos (sólo diagnóstico + diferenciación de mensajes)
- `data/remote/AuthApi.kt`: diagnóstico temporal inyectable (`op`, `etapa` conexion/envio/respuesta/lectura, `http=<código>` o `fallo=<TipoExcepción>`, `duracionMs=`) — NUNCA cuerpos, correos, contraseñas ni tokens; `Resultado.Red(tipo)` clasificado en `TIMEOUT`/`CONEXION`/`TLS`/`OTRO`; `timeoutMs` configurable (default 10 s); `instanceFollowRedirects=false` (una 3xx se declara «respuesta inesperada» en lugar de reescribirse en silencio).
- `data/AuthGraph.kt`: cablea el logger a Logcat (`Log.d`, tag `EnverAuth`); por defecto `AuthApi` lleva logger no-op para que la JVM de pruebas (sin `isReturnDefaultValues`) no toque `android.util.Log`.
- `data/AuthRepository.kt`: mensajes diferenciados — timeout → «El servidor tardó demasiado en responder. Intenta de nuevo.», TLS → «No se pudo establecer una conexión segura con el servidor.», desconexión/otro → «No se pudo conectar con el servidor. Revisa tu conexión.»; ramas explícitas 500–599 vs 1xx/3xx («Respuesta inesperada del servidor. Intenta más tarde.»).

### Verificación (evidencia real)
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL; `:app:testDebugUnitTest` → **53/53, 0 fallos** (+6 pruebas: registro 503 con `http=503` en diagnóstico, registro 3xx sin seguir redirección, login 200 malformado, timeout diferenciado, TLS diferenciado con servidor TCP plano, diagnóstico sin datos sensibles); `:app:assembleDebug` → BUILD SUCCESSFUL; `:app:lintDebug` → 0 errores / 23 warnings (baseline preexistente).
- Auth intacto: `AccesoPruebaDebug`=0, `DEV_TEST` en `local.properties`=0, permiso `INTERNET`=1. Sólo se modificaron `AuthApi.kt`, `AuthRepository.kt`, `AuthGraph.kt`, `AuthApiIntegrationTest.kt` y docs.

### Investigación profunda (misma fecha) — repositorio backend localizado, sin acceso AWS

- **Repositorio del backend encontrado y leído** (sólo lectura): `https://github.com/enverdelivery/ENVER-Backend.git`, clonado en temp. Ramas: `main` (foundation), **`develop` (53 commits, código real)**, `feature/authentication`, `feature/infrastructure`. `Enver.API/Http/ApiProblemDetails.cs` de `develop` produce **exactamente** la respuesta de producción (title/detail/code/traceId) ⇒ producción corre código derivado de `develop`.
- **Matriz de acceso real comprobada**: backend repo = LECTURA sí; **AWS = NO** (sin CLI, sin `~/.aws`, sin módulos AWS.Tools, sin variables de entorno, sin otros perfiles con `.aws`); `kubectl` sólo contexto `docker-desktop` (daemon caído); `docker` daemon caído; sin `gh`. Las operaciones AWS históricas (`perfil enver-infra`, SSM, CloudFront) se ejecutaron desde OTRO equipo (usuario `Alexander Vega`), no desde esta máquina.
- **Regresión acotada en el tiempo**: la `memoria.md` del backend (`develop`) documenta el gate **«ACTIVATE CLOUDFRONT MODE A/B + FINAL HTTPS AUTH TESTS — COMPLETE / REGISTER 201 / LOGIN 200 / LOGOUT 204»** el **2026-11-19 ~04:07 UTC** por la misma URL pública; a las **14:46–14:57 UTC** de hoy todo ruta distinta de `GET /health` devuelve 503 ⇒ la falla es **deriva de configuración posterior a ese gate**, no un defecto de código (mismo código pasó entonces).
- **Sondas discriminantes (2026-11-19 14:46–14:57 UTC, `curl.exe`, sin efectos secundarios)**: `GET /` → 503 (traceId `719da47185c4d4444ff6b7014931e9c2`); `GET /no-existe-xyz` → 503; `GET /api/v1/auth/xyz` → 503; `POST /health` → 503; `HEAD /health` → 503; `GET /health/` → 503; `POST /api/v1/auth/register` (cuerpo inválido) → 503 (Date `14:57:20 GMT`, traceId `8d6f2ef4523d5eb61a54710974b9dc97`); `GET /health` → 200 `Healthy` en todos los intentos. **Directo al ALB** (`enver-dev-alb-1073601258…`): `GET /health` → 200; **12/12 `GET /` → 503** ⇒ flota uniforme en modo CloudFront activo (sin instancias legacy).
- **Las tres ramas de deriva posibles** (indistinguibles sin lectura AWS): (a) cabecera de origen `X-Enver-Origin-Verify` ausente/cambiada en la distribución `E2ZL0CKKMP8PIV`; (b) la Origin Request Policy `b9f8d40a-b6b7-4d1c-9cbf-dd55d50341b6` desprendida o sin reenviar `CloudFront-Forwarded-Proto`/`CloudFront-Viewer-Address`; (c) el secreto runtime de los hosts (`/etc/enver/cloudfront-origin.json` → overlay → `/run/enver/appsettings.Runtime.json`) ya no coincide con la distribución.
- **Checklist para el responsable de backend/infraestructura (sólo lectura)**: 1) `aws cloudfront get-distribution-config --id E2ZL0CKKMP8PIV` → confirmar CustomHeaders `X-Enver-Origin-Verify` presente (sin imprimir valor), `OriginRequestPolicyId = b9f8d40a-…` adjunta al behavior; 2) en A (`i-0a66085b7b2411393`) y B (`i-00de11a3f3c1a8aa5`) vía SSM: `Enabled=true` en `/etc/enver/cloudfront-origin.json`, config efectiva en `/run/enver/appsettings.Runtime.json`, `systemctl status`, digest de imagen `sha256:4148390644…`; 3) journald con los traceIds/horas arriba (el adaptador NO registra el motivo de rechazo — carencia de observabilidad a recomendar); 4) comparar con los recibos del gate de activación (`final-receipt.json` ~04:07 UTC) para detectar qué cambió. **Prohibido para nosotros**: imprimir secretos, mutar AWS, reiniciar servicios o desplegar.
- **Estado por capas (separado, sin mezclar)**: código Android implementado ✅ · pruebas automatizadas 53/53 ✅ · API pública respondiendo (health) ✅ · **autenticación real verificada E2E ❌ BLOQUEADA por el 503 de confianza** · **artefacto firmado para Play ❌ sigue sin keystore** (requisito independiente; sin nuevo build de release en esta ronda).

### Límite y estado del backend
- **El endpoint NO responde correctamente en producción**: el registro/login/logout reales siguen bloqueados; no se crearon usuarios ni se ejecutó ningún registro real (las sondas fueron cuerpos inválidos sin efectos). Documentado como BLOQUEADO, no aprobado.
- Próximo paso concreto: el responsable de infraestructura ejecuta el checklist de sólo lectura anterior, corrige la deriva (restaurar cabecera/policy/secreto según lo que encuentre) y reejecuta el flujo académico único; luego la app Android puede reintentar sin cambios (sólo Logcat `EnverAuth` para confirmar `http=201/200/204`).
- El dispositivo `AUWK4HAMINSGKVS8` sigue desconectado: comparación on-device PENDIENTE.

---

## Integración real de autenticación — registro/login/logout contra la API (2026-11-19)

Rama `feat/auth-api-integration` (sin commit/push — requieren autorización humana). Contrato entregado por el propietario: base `https://d3htt8nzgp6ksn.cloudfront.net`.

### Transporte y sesión (sin dependencias nuevas)
- NUEVOS `data/json/JsonLite.kt` (JSON mínimo de sólo cadenas/enteros con escape completo), `data/remote/AuthApi.kt` (`HttpURLConnection`, timeouts 10 s, exige HTTPS en producción vía `require`, sin logs de cuerpos/tokens; `Resultado.Ok/Http/Red`), `data/session/Session.kt` (`Session` + interfaz `TokenStorage`), `data/session/KeystoreTokenStorage.kt` (Keystore AES-256/GCM, en prefs sólo IV+token cifrado+expiración, fallo → `clear()`), `data/session/SessionManager.kt` (puerta única: expiración respetada, `authorizationBearer()`, reloj inyectable) y `data/AuthGraph.kt` (fábrica singleton sin framework DI).
- `AndroidManifest.xml`: + permiso `INTERNET` (única razón de red).

### Repositorio real
- `data/AuthRepository.kt`: eliminado el stub `AuthRepositoryPendienteDeContrato`; nuevo `AuthRepositoryApi` en `Dispatchers.IO` con validación previa (dominio/longitud) y mapeo honesto: 401/403 login → "Correo o contraseña incorrectos."; 409 registro → "Ese correo ya está registrado."; 4xx → mensaje del servidor o genérico; 5xx → servidor no disponible; red caída → revisar conexión; `cerrarSesion()` con `Bearer` + sin cuerpo, `204` → éxito, cualquier fallo → **limpieza local siempre** y mensaje que NO afirma confirmación del servidor.

### UI conectada
- `LoginScreen`: eliminado el bypass `AccesoPruebaDebug` (línea 278); llamada real con spinner/bloqueo; textos de dominio a `@uttt.edu.mx`.
- `RegisterScreen`: dominio exacto `@uttt.edu.mx`, contraseña ≥12, teléfono OPCIONAL (sólo se valida si se captura y NUNCA se envía), `registrarCuenta(nombre, correo, password)`, estado de carga.
- `ValidacionEntrada`: + `esEmailInstitucional` (regex exacta, case-insensitive) y + `esPasswordSegura` (≥12).
- `WelcomeSuccessScreen`: el éxito de registro ahora lleva al LOGIN ("Ir al Login e iniciar sesión") — Home sin login era un bypass de autenticación.
- Navegación: `NavigationActions.cerrarSesionIrALogin()` elimina `HOME` de la pila; `AppNavHost`/`MainScaffold`/`PerfilScreen` cablean el cierre con `AlertDialog` de confirmación → API real → salida honesta.

### Bypass de prueba eliminado por completo
- BORRADOS `src/debug/.../AccesoPruebaDebug.kt` y `src/release/.../AccesoPruebaDebug.kt`; eliminado el bloque `debug { buildConfigField DEV_TEST_* }` de `app/build.gradle.kts`; eliminadas las líneas `DEV_TEST_EMAIL/PASSWORD` de `local.properties` (no versionado). Greps de cierre: 0 referencias.

### Verificación (evidencia real)
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL (sólo warnings preexistentes de deprecación).
- `:app:testDebugUnitTest` → **47/47, 0 fallos** (16 `AuthApiIntegrationTest` con servidor local simulado: contrato exacto de 3 campos, sin teléfono, 201/200/204/4xx/5xx, red caída, HTTPS-only; 7 `SessionManagerTest`; 11 `ValidacionEntradaTest`; 13 preexistentes).
- `:app:lintDebug` → BUILD SUCCESSFUL, **0 errores** (23 warnings: 19 preexistentes + 4 menores nuevos en `KeystoreTokenStorage`: `commit()`/`edit` sin KTX — escritura síncrona deliberada).
- `:app:assembleRelease :app:bundleRelease` → BUILD SUCCESSFUL, pero artefactos **SIN FIRMAR** (`app-release-unsigned.apk` 14 727 421 B; `app-release.aab` 14 273 954 B; `jarsigner -verify` → "jar is unsigned").
- NO ejecutado: prueba end-to-end contra la API real ni verificación visual en dispositivo (PENDIENTE).

### Bloqueos para Google Play
- **Sin keystore/`signingConfig`**: Play rechaza APK/AAB sin firmar (bloqueador #1). Recuperación de contraseña sin contrato (fuera de alcance). Prueba en dispositivo y revisión visual PENDIENTES.

---

## Etapa 8 — Paso 2 con mapa real, buscador funcional y Paso 3 de tiempo (2026-10-31)

### Dependencias agregadas (justificadas para el mapa)
- `gradle/libs.versions.toml` + `app/build.gradle.kts`:
  - `com.google.maps.android:maps-compose:6.12.2` (Google Maps Compose; rama compatible con Kotlin 2.2.10 del proyecto — las 8.x/9.x exigen stdlib 2.4 y rompen la compilación).
  - `com.google.android.gms:play-services-maps:20.1.0` (Maps SDK explícito).
  - `com.google.android.gms:play-services-location:21.3.0` (ubicación actual vía FusedLocationProviderClient).

### Clave de Google Maps (pendiente de configurar)
- `AndroidManifest.xml`: `<meta-data com.google.android.geo.API_KEY value="${MAPS_API_KEY}"/>` dentro de `<application>`.
- `app/build.gradle.kts`: `defaultConfig.manifestPlaceholders["MAPS_API_KEY"]` toma la propiedad `MAPS_API_KEY` (vacía si no existe; **valor de referencia del mapa: "TBD_uv" comentado en el código**).
- **Para activar el mapa**: agregar en el `gradle.properties` raíz `MAPS_API_KEY=<clave del proyecto Google Cloud con Maps SDK for Android habilitado>`. Sin clave el mapa se renderiza en blanco en ejecución (no afecta la compilación).

### Permisos agregados (`AndroidManifest.xml`)
- `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION` (solo para mostrar la ubicación actual en el Paso 2).

### Paso 2 — `CreateOrderStep2Screen.kt` (reescrito)
- **Mapa real interactivo**: `GoogleMap` (240dp, esquinas 24dp; sustituye a la escena simulada). Mover, zoom y desplazamiento nativos. `onMapClick` coloca/mueve el pin sobre la coordenada tocada; banda flotante inferior muestra las coordenadas `Lat/Lng` del punto o el nombre si llegó por el buscador. El pin usa el icono por defecto del SDK (el hue verde no está disponible en maps-compose 6.x).
- **Ubicación actual**: permiso solicitado al entrar (`RequestMultiplePermissions`); al conceder, `FusedLocationProviderClient.lastLocation` centra la cámara y `isMyLocationEnabled=true`. Denegado → mensaje informativo (""Permite la ubicación…") y el mapa sigue funcionando con "Toca el mapa para seleccionar el punto de entrega" como etiqueta.
- **Buscador funcional**: `Geocoder` del sistema (`getFromLocationName`, 5 resultados, sesgado ±0.02° al centro visible), botón "Buscar" + `ImeAction.Search`; lista blanca de resultados bajo el campo; al elegir uno se anima la cámara (`CameraUpdateFactory`), se fija el pin y se muestra la dirección. El campo inicia vacío con placeholder ( igual que Login/Registro).
- **Detalle para tu repartidor**: placeholder real (gris `#94A3B8` cuando vacío, texto SIEMPRE en `#0F172A` al escribir); `locationDetail` inicia vacío (ya no viene preescrito).
- **Tus lugares habituales**: tarjeta clicable; cuando activa, borde verde + `CheckCircle` verde; cuando no, borde gris + `RadioButtonUnchecked` gris. Restaurado guarda `uiState.selectedHabitualPlace`.
- Los chips "Edificio B (Seleccionado)"/"Edificio A" y el pill "14 rescatistas cerca" quedan tal cuál la referencia visual.

### Paso 3 — nuevo `ui/screens/createorder/CreateOrderStep3Screen.kt`
- " ¿Para cuándo lo necesitas?" + "Selecciona el tiempo en el que necesitas que llegue tu pedido." con la misma tipografía/estilo de los pasos 1–2.
- 3 tarjetas de selección única (misma estética del Paso 2): ⚡ "Ahora" (entrega inmediata), 🕐 "En 1 hora", 📅 "Hoy más tarde".
- `uiState.deliveryTime` persiste; cuando no hay selección, sugerencia "Selecciona una opción para continuar" y **botón deshabilitado**; con selección, "Continuar con la confirmación" va al Paso 4; atrás → Paso 2; `OrderStepProgressHeader(3)`.

### Estado compartido (`CreateOrderUiState`)
- Nuevos campos: `selectedLat`, `selectedLng`, `selectedAddressLabel`, `selectedHabitualPlace`, `deliveryTime`; `locationSearch` y `locationDetail` inician vacíos (placeholders reales).

### Compilación
- `:app:compileDebugKotlin` ✅ · `:app:assembleDebug` ✅.
- Incidencias resueltas: maps-compose 9.0.1 y 8.4.0 exigen Kotlin 2.4 (proyecto en 2.2.10) → fijado 6.12.2; el parámetro `hue` no existe en esa API → marcador por defecto; `BitmapDescriptorFactory` no resolvió → se eliminó el icono personalizado.
- **No probado en runtime** (sin emulador): mapa, permisos, Geocoder y opciones del Paso 3 deben validarse en dispositivo; el mapa requiere la API key configurada.
- Intactos: Paso 1 (validaciones y cámara), placeholder del Paso 4, Home/Login/Register, navegación, barra inferior y encabezado global.

---


### Alcance del encabezado global (corrección)
- Retirado de `WelcomeScreen.kt`, `LoginScreen.kt`, `RegisterScreen.kt` y `WelcomeSuccessScreen.kt` (con sus imports; el `Spacer` original de Register/WelcomeSuccess restaurado). Sus diseños, formularios y navegación quedan intactos.
- Ahora se instancia **únicamente en `MainScaffold.kt`** (estructura compartida de la sección principal): cubre Home, Nuevo pedido (los 4 pasos heredan el mismo), Pedidos y Perfil, sin duplicarlo en `HomeScreen.kt` ni en los archivos de pasos.

### Diseño del encabezado (`EnverGlobalHeader.kt`)
- Nueva distribución: **rayo ⚡ en círculo verde a la izquierda** (40dp, `CenterStart`) y **bloque central centrado horizontalmente en pantalla** (align Center): "ENVER — SÁLVAME LA CLASE" (14sp ExtraBold) e inmediatamente debajo "Campus Central - Monterrey" (11sp, icono de ubicación 12dp). Círculo del rayo y textos centrados coexisten sin perder centrado real (Box + align).
- **Eliminada la insignia "Nivel 4 - Rescatista"** del encabezado (no trasladada a otras pantallas aparte de Home).

### Insignia "Nivel 4 - Rescatista" → bienvenida de Home
- `HomeScreen.kt`: el bloque de saludo pasó a `Row` (greeting a la izquierda, insignia a la derecha, `Alignment.Top`): "¡Hola, Mateo! 👋" / "¿Qué te salvas hoy?" intactos + `Surface` redondeada (12dp) verde tenue `EnverBadgeBg` con "⚡ Nivel 4 - Rescatista" (10sp bold, `EnverDarkGreen`). Único lugar de la app donde aparece.

### Indicador "PASO N DE 4" amplio y reutilizable (`CreateOrderFlowScreen.kt`)
- Extraído el componente compartido `OrderStepProgressHeader(currentStep)`: etiqueta + `StepProgressBar` integradas en un mismo bloque a **todo el ancho disponible** (segments `weight(1f)`, alto 6dp, espaciado 6dp; verde los pasos ≤ actual, gris los restantes).
- Usado por el Paso 1, el Paso 2 y los placeholders (pasos 3–4); el número y la barra se actualizan según el paso activo. El flujo/estado no se tocó.

### Paso 2 DE 4 — Ubicación (integración del código de referencia)
- Nuevo `ui/screens/createorder/CreateOrderStep2Screen.kt` (`CreateOrderStep2Content`), fiel a la referencia: "¿Dónde te llevamos el auxilio?", buscador (limpiar incluido), chips "Edificio B (Seleccionado)"/"Edificio A", escena de mapa con pin e informativo de rescatistas, "Detalle para tu repartidor", "Tus lugares habituales", botón "Continuar a tiempo de entrega" y línea "Compañeros verificados con matrícula activa".
- **Adaptado a la arquitectura**: sin `Scaffold`/barra duplicada (aporta `MainScaffold`, sección NUEVO activa), paleta duplicada mapeada al tema (mismos hex), indicador propio sustituido por `OrderStepProgressHeader(2)`, back circle → regresa al Paso 1, "Continuar" → Paso 3 (placeholder).
- **Estado compartido**: nuevos campos en `CreateOrderUiState` (`locationSearch`, `locationDetail` con los valores de la referencia) → se conservan al avanzar/regresar y entre secciones.
- **Sobre el mapa**: la referencia trae un mapa **simulado** (Box estático). Se integró tal cual (fielidad visual); el comportamiento real de "tocar para colocar/mover pin" requeriría un proveedor de mapas (p. ej. Google Maps SDK para Compose + clave de API). **Se identificará el requisito exacto cuando el usuario lo decida**; no se añadió dependencia ni clave, y no se inventaron edificios ni etiquetas.

### Compilación
- `:app:compileDebugKotlin` ✅ y `:app:assembleDebug` ✅ (solo warnings de API deprecada, preexistentes/estilo).
- Verificación estática: `EnverGlobalHeader(` solo en `MainScaffold`; "Nivel 4 - Rescatista" solo en Home; `OrderStepProgressHeader` compartido por pasos 1–4. Sin emulador: no se realizaron pruebas visuales en runtime.

### Pendiente para el Paso 2 real
- Decisión sobre proveedor de mapa interactivo (SDK + API key) o mantener la escena visual de la referencia.
- Datos reales de rescatistas cercanos y lugares habituales (hoy textuales de la referencia).
---

## Etapa 7 — Encabezado global: alcance, diseño, insignia y progreso amplio + Paso 2 (2026-10-30)

## Etapa 6 — Ajustes de Home, encabezado global y sección Nuevo pedido (2026-10-30)

### Análisis del código de referencia de Crear Pedido
- Solo se entregó el **Paso 1 de 4**; los pasos 2–4 no tienen referencia → implementados como placeholders conectados (avanzar/regresar, sin inventar diseño).
- Código tenía: paleta duplicada (mapeada al tema, mismos hex), barra inferior duplicada dentro de la pantalla (no se utilizó: la aporta `MainScaffold`), `Scaffold` propio (eliminado), falta de import `BorderStroke` (agregado), tarifa como texto libre sin validación, cámara solo visual y estado que se perdía entre pasos — todo corregido en la integración.

### Archivos creados
- `ui/components/common/EnverGlobalHeader.kt` — encabezado global ("ENVER — SÁLVAME LA CLASE", campus y badge "Nivel 4 - Rescatista"), una implementación compartida.
- `ui/screens/createorder/CreateOrderFlowScreen.kt` — sección Nuevo pedido: `CreateOrderUiState` (estado compartido, hoisted a `MainScaffold`: conserva datos entre pasos y secciones), flujo de 4 pasos en un solo destino (`currentStep` interno), Paso 1 fiel a la referencia con **validaciones** (título/detalles/tarifa obligatorios con mensajes visibles), **tarifa numérica** (teclado decimal, prefijo `$`, sanitizado: solo dígitos + 1 punto, máx 2 decimales, sin negativos/0) y **cámara real y opcional** (permiso `CAMERA` + `TakePicture` + `FileProvider`, vista previa real de la foto tomada, "Quitar"/"Tomar otra"; denegado → mensaje y se puede continuar sin foto). Pasos 2–4: placeholder con progreso, regresar y datos conservados (diseño pendiente de referencia; "Continuar a Ubicación" anticipa el paso 2).

### Archivos modificados
- `MainScaffold.kt` — agrega `EnverGlobalHeader` (una instancia para todas las secciones) y conecta `NUEVO` → `CreateOrderFlowScreen`; estado del flujo hoisted aquí.
- `HomeScreen.kt` — (A) "Mis pedidos activos" muestra contenedor con **"No hay pedidos"** cuando no existen (el espacio se conserva); (B) chips switch real: "Lo más solicitado" muestra sus 2 pedidos, "Más reciente" muestra **"No hay pedidos recientes"** en el mismo espacio (sin datos disponibles, nada inventado); (C) botón **"Pedir auxilio"** → navega a la sección Nuevo pedido (vía estado de `MainScaffold`, sin segundo NavHost); se retiró el header duplicado (lo cubre el global).
- `WelcomeScreen.kt`, `LoginScreen.kt`, `RegisterScreen.kt`, `WelcomeSuccessScreen.kt` — encabezado global insertado al inicio (contenido propio intacto; placeholders y diseños conservados).
- `AndroidManifest.xml` — permiso `CAMERA` + `FileProvider` (@xml/file_paths) para la cámara real.

### Archivos creados de recursos
- `res/xml/file_paths.xml` — rutas del FileProvider para fotos temporales del pedido.

### Navigation
- Sin rutas nuevas: los 4 pasos viven dentro del destino `home` como **estado interno de la sección NUEVO** (requisito: una sola sección del menú). Comportamiento del Atrás y flujos existentes intactos.

### Compilación
- `:app:compileDebugKotlin` ✅ · `:app:assembleDebug` ✅.
- **Validación solo estática/compilación**: sin emulador, no se probaron cámara ni navegación en runtime. Revisión de código: validaciones, switch de pedidos, estados vacíos y conectividad de pasos verificados en fuente.

### Pendientes
- Referencias de los **pasos 2–4** del pedido (actualmente placeholder; el estado ya los conecta).
- Datos reales de pedidos recientes y activos (hoy se muestra el estado vacío "No hay pedidos" / "No hay pedidos recientes").
- Persistencia de fotos capturadas (hoy en cache del app).

---

## Etapa 5 — Corrección visual de Home (2026-10-30)

Basado en el código de referencia del usuario. Cambios:

### `ui/screens/home/HomeScreen.kt`
- Pedidos convertidos a **disposición vertical** (`Column` + `OrderCardVerticalFullWidth` full-width, apilados con `Arrangement.spacedBy(16.dp)`); se eliminó el `LazyRow`/carrusel horizontal y el sub-composable `OrderCardItem` (reemplazado por el de la referencia).
- Nueva tarjeta full-width: zona de imagen superior de 140 dp (fondo gris `#CBD5E1` según referencia) que **carga las fotos locales existentes vía `EnverImage`+`ImageSource`** (`articulo_calculadora_casio`, `articulo_cartulina_plumon`, mapeadas con el nuevo campo `OrderItem.imageResId`), badge de categoría flotante, precio/botón "Ver detalles →" en fila y badge "100% tuya".
- Sub-filtros "Lo más solicitado"/"Más reciente" restyleados según referencia: fondo blanco + borde `#E2E8F0` / seleccionado verde tenue `#E6F4EA` (`EnverSubtleGreenBg`, nuevo color en el tema) con borde verde.
- Header: saludo 26sp; eliminado el avatar circular (queda el badge "Nivel 4 - Rescatista" rediseñado); botones de modo con contenedor 28dp/botones 24dp y altura 44dp.
- `orderList` actualizada a los 2 pedidos de la referencia (datos existentes conservados).
- **Intactos**: banner "¿Emergencia en plena clase?", "Mis pedidos activos", "100% Estudiantes Verificados" y scroll vertical general.
- Sin `Scaffold` ni barra propia (lo aporta `MainScaffold`, sin duplicación).

### `ui/components/navigation/EnverBottomNavigationBar.kt`
- **Únicos cambios**: las etiquetas de texto ("Inicio"/"Pedidos"/"Perfil") eliminadas — ahora **solo iconos** (24dp); activo verde, inactivo gris. Misma Surface blanca, sombra 8dp, altura 64dp, padding 24dp, FAB central de 44dp y navegación por estado de `MainScaffold`.

### `ui/theme/Color.kt`
- Añadido `EnverSubtleGreenBg` (`0xFFE6F4EA`, verde tenue para chips/fondos de subsecciones).

### `ui/components/navigation/MainScaffold.kt`, media/, navegación
- Sin cambios.

### Dependencias
- Ninguna nueva.

### Compilación
- `:app:compileDebugKotlin` ✅ y `:app:assembleDebug` ✅. Validación solo estática/compilación — sin emulador disponible, no se ejecutaron pruebas visuales en runtime.

### Pendientes
- Filtrado funcional de pedidos por chip (hoy solo cambia la selección visual; los datos son los de la referencia).

---

## Etapa 4 — Home y navegación principal (2026-10-30)

### Archivos creados
- `ui/screens/home/HomeScreen.kt` — código entregado, integrado tal cual en contenido + `OrderItem` (paleta `EnverHome*` centralizada al tema, mismos hex; sub-composable auxiliar `OrderCardItem` intacto).
- `ui/components/navigation/EnverBottomNavigationBar.kt` — barra inferior del diseño de Home, extraída como componente reutilizable (código idéntico).
- `ui/components/navigation/MainScaffold.kt` — contenedor compartido: `Scaffold` con la barra inferior fija y el contenido de la sección activa (`MainSection`: Inicio/Nuevo/Pedidos/Perfil). Solo `Inicio` tiene diseño real; las demás muestran placeholder mínimo documentado.
- `ui/components/media/ImageSource.kt` — modelo del origen de una imagen (`Local(resId)` / `Remote(url)`).
- `ui/components/media/EnverImage.kt` — componente único de carga: `Local` → `painterResource`; `Remote` → placeholder (la migración a nube solo requiere reescribir esa rama, sin tocar pantallas).

### Archivos modificados
- `navigation/NavRoutes.kt` — ruta `home`.
- `navigation/NavigationActions.kt` — `navigateToHome()`: `navigate(HOME){ popUpTo(LOGIN){inclusive=true}; launchSingleTop=true }`. `LOGIN` es siempre el fondo de pila en ambos flujos (el splash ya salió con popUpTo inclusivo), así que la pila queda solo con `home`: Atrás desde Home **no** regresa a Login/Registro/Success/splash.
- `navigation/AppNavHost.kt` — destino `home` → `MainScaffold`; `onLoginClick` y `onGoHomeClick` conectados a `navigateToHome()` (demostración visual, sin validar credenciales).
- Recursos: imágenes movidas de `java/.../images/` (ubicación inválida dentro de fuentes) → `res/drawable-nodpi/` con nombres válidos: `articulo_calculadora_casio.png` y `articulo_cartulina_plumon.png`. Son fotos de productos que corresponden a los títulos de `OrderItem`; sin referencias previas en código (verificado por grep).

### Dependencias
- Ninguna nueva (los iconos de Home pertenecen a `material-icons-extended` ya agregada).

### Compilación
- `:app:compileDebugKotlin` ✅ · `:app:assembleDebug` ✅. Validación solo estática/compilación — sin emulador en este entorno, no se ejecutaron pruebas visuales.

### Pendientes
- Diseño real de secciones Nuevo/Pedidos/Perfil (MainScaffold ya las cambia manteniendo la barra).
- Cargar imágenes en las tarjetas de pedidos cuando el diseño lo especifique (usar `EnverImage` + `ImageSource`).
- Migración de `ImageSource.Remote` a una lib de carga asíncrona cuando se defina el backend.

---

## Etapa 3 — Ajustes de formularios y pantalla post-registro (2026-10-30)

### Archivos modificados
- `ui/screens/auth/LoginScreen.kt` — texto introducido y cursor ahora oscuros (`focusedTextColor`/`unfocusedTextColor` `#0F172A`, `cursorColor` `#10B981`) en ambos campos; placeholders, iconos y fondos sin cambios.
- `ui/screens/auth/RegisterScreen.kt` —
  - mismo criterio de texto/cursor en los 5 campos;
  - selector de país ahora funcional: `DropdownMenu` con 10 países (MX, US, CA, BR, AR, CO, ES, GB, DE, FR), actualiza bandera y prefijo, conserva el número escrito (estado `selectedCountry` y `phone` independientes);
  - eliminado el campo "Confirmar contraseña" (estado `confirmPassword`/`isConfirmPasswordVisible`, icono `CheckCircleOutline`, etiqueta y campo);
  - espacio superior del formulario duplicado (`Spacer` inicial 8→16 dp; `Box` padding 20 dp intacto, el inferior no cambió).
- `ui/theme/Color.kt` — añade `EnverInfoBg` (`#EEF2F6`, caja informativa de la pantalla de éxito).
- `navigation/NavRoutes.kt` — nueva ruta `register_success`.
- `navigation/NavigationActions.kt` — nueva acción `navigateToRegisterSuccess()`.
- `navigation/AppNavHost.kt` — destino `register_success`; `onSubmitClick` del Registro ahora navega a `WelcomeSuccessScreen`; `onGoHomeClick` queda preparado (no-op) para el futuro Home.
- `docs/NAVIGATION_FLOW.md`, `docs/FRONTEND_ARCHITECTURE.md` — flujo y estructura actualizados.

### Archivos creados
- `ui/screens/onboarding/WelcomeSuccessScreen.kt` — pantalla de bienvenida post-registro (código entregado, paleta centralizada en el tema; visual idéntico). Distinción: `welcome` = splash inicial; `onboarding/WelcomeSuccessScreen` NO es splash.

### Dependencias
- Ninguna nueva.

### Pendientes
- Pantalla Home (cablear `onGoHomeClick`) y popup-to al llegar al Home.
- Emulador no disponible en este entorno: validación únicamente de compilación (`compileDebugKotlin` y `assembleDebug` OK).

---

## Etapa 2 — Frontend inicial y navegación (2026-10-30)

### Cambios

**Archivos creados**
- `ui/screens/auth/LoginScreen.kt` — código entregado como referencia, integrado tal cual.
- `ui/screens/auth/RegisterScreen.kt` — código entregado como referencia, integrado tal cual.
- `navigation/NavRoutes.kt` — constantes de rutas (`welcome`, `login`, `register`).
- `navigation/NavigationActions.kt` — acciones de navegación (incluye `popUpTo` inclusivo para no volver al Welcome).
- `navigation/AppNavHost.kt` — grafo de navegación y cableado de callbacks de las pantallas.
- `docs/FRONTEND_ARCHITECTURE.md`, `docs/NAVIGATION_FLOW.md`, `docs/CHANGELOG.md` — documentación técnica.

**Archivos renombrados / movidos**
- `ui/screens/WelcomeScreen.kt` → `ui/screens/welcome/WelcomeScreen.kt` (organización por funcionalidad).

**Archivos modificados**
- `ui/theme/Color.kt` — paleta ENVER centralizada: `EnverGreen`, `EnverGreenLight`, `EnverDarkGreen`, `EnverBackground`, `EnverCardBg`, `EnverInputBg`, `EnverTextMuted`, `EnverBadgeBg`.
- `ui/screens/welcome/WelcomeScreen.kt` — ahora recibe `onNavigateToLogin` y autonavega tras 2 s mediante `LaunchedEffect` + `delay` (se cancela sola al salir de composición).
- `MainActivity.kt` — delega a `AppNavHost` dentro de `EnverTheme`; ya no contiene composables propios.
- `gradle/libs.versions.toml`, `app/build.gradle.kts` — dependencias agregadas (ver abajo).

**Archivos eliminados**
- Ninguno (el `WelcomeScreen.kt` original se movió, no se perdió código).

### Dependencias agregadas

| Artefacto | Versión | Motivo |
|---|---|---|
| `androidx.navigation:navigation-compose` | 2.10.2 | Navegación real entre pantallas (no existía en el proyecto). |
| `androidx.compose.material:material-icons-extended` | 1.7.8 | Las pantallas entregadas usan iconos fuera del set core (`School`, `Shield`, `Visibility`, `HelpOutline`, `Badge`, `PhoneAndroid`, `ChatBubbleOutline`, `CheckCircleOutline`, `PersonOutline`). Última versión publicada; no gestionada por el BOM actual. |

No se actualizaron versiones de Gradle, Kotlin, AGP ni Compose BOM.

### Problemas detectados y soluciones

1. **Colisión de paletas**: `LoginScreen` definía `val EnverGreen…EnverTextMuted` a nivel de archivo, y `RegisterScreen` definía `EnverGreenReg…`; además `EnverGreen` ya existía en `ui/theme/Color.kt`. **Solución**: centralizar toda la paleta en `ui.theme.Color.kt` y reemplazar los sufijos `*Reg` por los nombres compartidos. Cero cambio visual (mismos valores hex).
2. **`Unresolved reference 'Preview'`** al integrar los archivos (el código entregado no importaba `androidx.compose.ui.tooling.preview.Preview`). **Solución**: agregar el import — único cambio fuera del alcance descrito.
3. Welcome duplicaría el splash nativo: el proyecto **no** tiene splash nativo configurado (`themes.xml` usa el theme por defecto), por lo que no había nada que conservar ni duplicar.

### Pendientes para etapas posteriores

- Pantalla de recuperación de contraseña (el callback `onForgotPasswordClick` está preparado y conectado como no-op en el grafo).
- Registro real (validación de matrícula, envío de PIN, backend).
- Autenticación real y estado de sesión persistente.
- Pantalla "Paso 2 de 2" del registro y posterior flujo principal (inicio, pedidos, perfil, historial).
- Componentes reutilizables en `ui/components/` cuando surjan shared real (ej. campos con estilo común).
- Validación en emulador/dispositivo físico (no disponible en este entorno).
