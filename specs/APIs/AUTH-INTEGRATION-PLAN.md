# AUTH-INTEGRATION-PLAN — Integración real de autenticación (registro/login/logout)

> **Estado**: IMPLEMENTADO y VERIFICADO localmente (2026-11-19), rama `feat/auth-api-integration` (sin commit/push — requieren autorización humana).
> **Fuente del contrato**: especificación entregada por el propietario (URL base, rutas, cuerpos y códigos). NO se inventó ningún endpoint.
> Formato: requisitos → implementación → pruebas → vulnerabilidades → resultados → pendientes.

---

## 1. Requisitos y contrato (tal como fue entregado)

Base URL única y exclusiva: `https://d3htt8nzgp6ksn.cloudfront.net` (HTTPS obligatorio; sin HTTP, sin balanceador, sin URLs inventadas).

| Endpoint | Método | Cuerpo | Respuesta esperada |
|---|---|---|---|
| `/api/v1/auth/register` | POST | `fullName`, `email`, `password` (exactamente esos 3 campos) | `201` → mensaje de éxito + navegar a login (SIN auto-login) |
| `/api/v1/auth/login` | POST | `email`, `password` | `200` → `{"accessToken","tokenType":"Bearer","expiresIn":900}` |
| `/api/v1/auth/logout` | POST | SIN cuerpo + `Authorization: Bearer <token>` | `204`; en fallo SE LIMPIA la sesión local igualmente y NO se afirma confirmación del servidor |

Reglas de negocio del cliente:
- Dominio de registro EXACTO `@uttt.edu.mx` (case-insensitive); contraseña ≥ 12 caracteres.
- El teléfono se conserva en la UI como **opcional** y **NUNCA se envía** al backend.
- Sin refresh token (no inventado): al expirar el token (`expiresIn`) se limpia la sesión y toca volver a iniciar sesión.
- Token cifrado con Android Keystore (AES-256/GCM), jamás en texto plano ni en logs.
- Eliminar TODO bypass de acceso de prueba.

## 2. Implementación (archivos)

**Nuevos (producción):**
- `app/src/main/java/com\uttt.enverdelivery\app\data\json\JsonLite.kt` — JSON mínimo SIN dependencias (sólo cadenas + enteros; escape completo; orden de pares fijo del contrato).
- `.../data/remote/AuthApi.kt` — transporte `HttpURLConnection` (stdlib, 0 dependencias nuevas), `timeoutMs` configurable (10 s), `require(baseUrl.startsWith("https://"))` salvo modo de prueba inyectado (`allowInsecureHttpForTests`), `instanceFollowRedirects=false` (una 3xx no se reescribe en silencio). Diagnóstico temporal inyectable: sólo `op`, `etapa` (conexion/envio/respuesta/lectura), `http=<código>` o `fallo=<TipoExcepción>` y `duracionMs=` — NUNCA cuerpos/correos/contraseñas/tokens (cubierto por prueba). `Resultado.Ok/Http/Red(tipo)` con `TipoRed` ∈ {TIMEOUT, CONEXION, TLS, OTRO}.
- `.../data/session/Session.kt` — `Session(accessToken, expiresAtMillis)` + interfaz `TokenStorage`.
- `.../data/session/KeystoreTokenStorage.kt` — Keystore `AndroidKeyStore`, clave AES/GCM no exportable; en SharedPreferences sólo IV + token cifrado + expiración; cualquier fallo → `clear()` (fail-safe); sin logs.
- `.../data/session/SessionManager.kt` — puerta única de sesión: `guardarSesion`, `tokenActual` (limpia si expiró), `authorizationBearer()`, `cerrarSesionLocal()`, reloj inyectable (testeable).
- `.../data/AuthGraph.kt` — fábrica singleton (sin framework DI, constitución §A.6) que compone `AuthRepositoryApi(AuthApi(diagnostico = Log.d("EnverAuth", …)), SessionManager(KeystoreTokenStorage))` (logger a Logcat en producción; no-op por defecto para pruebas JVM).

**Reescritos/modificados (producción):**
- `.../data/AuthRepository.kt` — eliminado el stub `AuthRepositoryPendienteDeContrato`; nuevo `AuthRepositoryApi` (corutina en `Dispatchers.IO`):
  - Validación de contrato en cliente antes de abrir red (dominio, longitud, campos).
  - Mapeo de errores honestos: `401/403` login → "Correo o contraseña incorrectos."; `429` → espera; `409` registro → "Ese correo ya está registrado."; otros `4xx` → mensaje del servidor (`message`/`error`/`detail`, ≤200 chars) o genérico; `500..599` → "El servidor no está disponible ahora mismo."; 1xx/3xx → "Respuesta inesperada del servidor."; `Red` clasificado → timeout → "El servidor tardó demasiado en responder…", TLS → "No se pudo establecer una conexión segura…", desconexión/otro → "No se pudo conectar con el servidor. Revisa tu conexión."
  - `cerrarSesion()`: sin token → no abre red y asegura cierre local; `204` → Exito + limpia; cualquier fallo → **limpia siempre** y mensaje que distingue "Se cerró la sesión en este dispositivo" (nunca afirma confirmación del servidor).
- `ui/screens/auth/ValidacionEntrada.kt` — + `esEmailInstitucional` (regex exacta `@uttt.edu.mx`, IGNORE_CASE) y + `esPasswordSegura` (≥12).
- `ui/screens/auth/LoginScreen.kt` — eliminado el bypass `AccesoPruebaDebug` (era la línea 278); llamada real con estado de carga (spinner + botón deshabilitado); textos de dominio corregidos a `@uttt.edu.mx`.
- `ui/screens/auth/RegisterScreen.kt` — validaciones de dominio/12 caracteres; teléfono opcional (sólo se valida si se capturó y NO se envía); llamada `registrarCuenta(nombre, correo, password)`; estado de carga; placeholder "Mínimo 12 caracteres".
- `ui/screens/onboarding/WelcomeSuccessScreen.kt` — botón ahora es "Ir al Login e iniciar sesión" (`onIniciarSesionClick`): **Home sin login = bypass**, prohibido.
- `navigation/AppNavHost.kt` — éxito de registro → `navigateToLogin` (no Home); `MainScaffold` recibe `onCerrarSesion`.
- `navigation/NavigationActions.kt` — nueva `cerrarSesionIrALogin()`: `navigate(LOGIN) { popUpTo(HOME){inclusive=true}; launchSingleTop }` (no queda Home alcanzable sin sesión).
- `ui/components/navigation/MainScaffold.kt` — parámetro `onCerrarSesion` reenviado a `PerfilScreen` (parámetro nuevo al FINAL, sin tocar firma de otras pantallas).
- `ui/screens/perfil/PerfilScreen.kt` — botón "Cerrar Sesión" ahora abre `AlertDialog` de confirmación → `AuthGraph.repositorio(contexto).cerrarSesion()` en `rememberCoroutineScope` con spinner; éxito → navegación de cierre; error → mensaje honesto en el diálogo y botón "Salir de la app" (la sesión local ya fue limpia).
- `AndroidManifest.xml` — + `<uses-permission android:name="android.permission.INTERNET" />` (única razón de red de la app).
- `app/build.gradle.kts` — eliminado el bloque `debug { buildConfigField DEV_TEST_* }` y el `import java.util.Properties` asociado.

**Bypass eliminado por completo:**
- BORRADOS: `app/src/debug/.../AccesoPruebaDebug.kt` y `app/src/release/.../AccesoPruebaDebug.kt`.
- `local.properties`: eliminadas las líneas `DEV_TEST_EMAIL` y `DEV_TEST_PASSWORD` (archivo no versionado; el registro histórico con esas credenciales vive en entradas antiguas de Memoria/CHANGELOG y NO se reescriben retroactivamente).
- Greps de cierre: `AccesoPruebaDebug` = 0, `AuthRepositoryPendienteDeContrato` = 0, `DEV_TEST` = 0 (sólo un comentario en build.gradle.kts que documenta la eliminación).

## 3. Pruebas (ejecutadas, evidencia real)

Sin dependencias nuevas: doble en memoria de `TokenStorage`, servidor local `com.sun.net.httpserver.HttpServer` (JDK), `runBlocking` (coroutines vía `implementation`).

| Suite | Qué cubre | Resultado |
|---|---|---|
| `AuthApiIntegrationTest` (22) | registro envía EXACTAMENTE `{"fullName","email","password"}` (sin phone/confirmPassword/role) con 201; dominio/contraseña corta NO abren red (requestCount=0); 400 → mensaje del servidor; 409 → "Ese correo ya está registrado."; login 200 guarda token + expiración `ahora+900_000` + `Bearer`; 401 → mensaje exacto y sin token; 500 → sin fingir éxito; red caída → "No se pudo conectar" + diagnóstico con `etapa=`/`fallo=`; logout 204 con `Authorization: Bearer …` + cuerpo vacío + limpia sesión; logout 500 → limpia sesión y mensaje "No se pudo confirmar… Se cerró la sesión en este dispositivo"; logout 401 → limpia sesión; sin token → 0 peticiones; `AuthApi` rechaza `http://` en modo producción ( IllegalArgumentException ) y acepta la base HTTPS real; sesión expirada → cierre sin red; **+ diagnóstico/diferenciación (6 nuevas)**: registro 503 → mensaje honesto + `http=503` en diagnóstico, registro 3xx sin seguir redirección (1 petición), login 200 malformado → "Respuesta inesperada", timeout → mensaje diferenciado + `fallo=SocketTimeoutException`, TLS → mensaje diferenciado (servidor TCP plano + base `https://127.0.0.1`), diagnóstico sin datos sensibles (password/email/token ausentes) | **22/22 OK** |
| `SessionManagerTest` (7) | guardar/leer, token vigente a 999 ms, expiración a 1000 ms limpia almacenamiento, `Bearer` con/sin sesión, `cerrarSesionLocal`, expiración 0 | **7/7 OK** |
| `ValidacionEntradaTest` (11) | + dominio exacto (`uttt.edu.mx` acepta case; rechaza gmail/subdominios/extra) + `esPasswordSegura` ≥12 | **11/11 OK** |
| Preexistentes (13) | Example/ValidacionHora/ValidacionTarifa | **13/13 OK** |
| **TOTAL** | | **53/53, 0 fallos, 0 errores** (`app/build/test-results/testDebugUnitTest/*.xml`) |

## 4. Vulnerabilidades/riesgos cubiertos (y cómo)

| Riesgo | Mitigación |
|---|---|
| Token en texto plano | Keystore AES/GCM; en prefs sólo cifrado+IV+expiración; sin logs en todo el flujo |
| Endpoints/URLs inventadas o HTTP | URL única del contrato; `require(https://)` en producción; permiso `allowInsecureHttpForTests` sólo para el doble local de pruebas |
| Bypass de autenticación | Acceso de prueba borrado (debug+release), BuildConfig DEV_TEST borrado, credenciales locales borradas, Home sin login imposible (éxito de registro → login; logout elimina HOME de la pila) |
| Token expirado viajando en llamadas | `SessionManager` limpia al detectar expiración; sin refresh token inventado |
| Logout que finge éxito | Mensajes distintos para confirmado (204) vs no confirmado; limpieza local SIEMPRE |
| Fallo de red filtrando detalles | `Resultado.Red(tipo)` → mensaje diferenciado (timeout/TLS/conexión) sin detalles técnicos; el diagnóstico de Logcat sólo registra op/etapa/http-o-fallo/duración (probado: sin password/email/token) |
| Registro que envía teléfono no soportado | Contrato exacto de 3 campos (verificado por igualdad literal en test) |

## 5. Resultados de verificación (comandos reales)

| Comando | Resultado |
|---|---|
| `.\gradlew.bat :app:compileDebugKotlin` | **BUILD SUCCESSFUL** (sólo warnings preexistentes de deprecación: AutoMirrored/Divider) |
| `.\gradlew.bat :app:testDebugUnitTest` | **BUILD SUCCESSFUL** — 53/53 (XML en `app/build/test-results/testDebugUnitTest/`) |
| `.\gradlew.bat :app:lintDebug` | **BUILD SUCCESSFUL** — **0 errores**, 23 warnings (19 preexistentes + 4 menores nuevos: `commit()` síncrono y `edit` sin KTX en `KeystoreTokenStorage` — decisión: escritura síncrona deliberada para persistencia fail-safe) |
| `.\gradlew.bat :app:assembleRelease :app:bundleRelease` | **BUILD SUCCESSFUL** |

Artefactos:
- `app/build/outputs/apk/release/app-release-unsigned.apk` (14 727 421 bytes) — **SIN FIRMAR** (`jarsigner -verify` → "jar is unsigned" en el AAB; nombre `…-unsigned.apk`).
- `app/build/outputs/bundle/release/app-release.aab` (14 273 954 bytes) — **SIN FIRMAR** (`jarsigner` → "jar is unsigned").
- `app/build/outputs/apk/debug/app-debug.apk` (21 460 306 bytes) — debug, instalable.

**NO ejecutado / sin evidencia**: prueba en dispositivo real del flujo login/logout contra la API de producción (el dispositivo `AUWK4HAMINSGKVS8` quedó bloqueado por keyguard en tareas previas); capturas de pantalla; ejecución contra el backend real (las pruebas usan servidor local simulado).

## 6. Pendientes y bloqueos (para publicación en Google Play)

1. **FIRMA: bloqueador principal.** No existe `signingConfig`/keystore en el proyecto → APK/AAB salen sin firmar y Play los rechaza. Requiere: keystore del propietario (`*.jks`, fuera de Git), `signingConfigs.release` + `buildTypes.release.signingConfig` en `app/build.gradle.kts` (propiedades en `local.properties` o variables de entorno, NUNCA en archivos versionados) y re-build.
2. **Prueba en dispositivo contra la API real** (registro/login/logout end-to-end con una cuenta `@uttt.edu.mx`) — PENDIENTE.
3. **Verificación visual** de los cambios de UI (botón de cierre con diálogo, textos de dominio, estado de carga) — PENDIENTE (sin emulador/disponible).
4. `versionCode=1` / `versionName="1.0"` sin incremento; Play Console, data safety y políticas de privacidad externas — fuera del alcance.
5. Recuperación de contraseña (`onForgotPasswordClick` sigue sin implementar: no hay contrato para ello) — PENDIENTE de contrato.
6. Siguientes endpoints autenticados (perfil, pedidos): usar `SessionManager.authorizationBearer()`; hoy sólo existe el contrato de auth.

## 7. Diagnóstico del fallo de registro (2026-11-19) — investigación profunda

**Síntoma reportado**: al registrarse, la app mostraba «el servidor aún no está disponible».

**Causa raíz LOCALIZADA EN CÓDIGO**: el 503 lo emite **`CloudFrontTrustAdapter`** (`Enver.API/Composition/CloudFrontTrustAdapter.cs:57-61`, repo backend rama `develop`): cuando la verificación de confianza CloudFront→origen falla (`verified=false`), cualquier request que no sea `GET /health` exacto recibe 503 `problem+json` (`ApiProblemDetails.cs:35`) **antes del routing**. La verificación exige las tres condiciones: cabecera `X-Enver-Origin-Verify` == secreto del origen, `CloudFront-Forwarded-Proto: https` y `CloudFront-Viewer-Address` ip:puerto válido.

**Evidencia (2026-11-19, `curl.exe`, sin efectos secundarios)**:

| Sonda | Resultado |
|---|---|
| `GET /health` | **200** `Healthy` (único camino que pasa) |
| `GET /`, `GET /no-existe-xyz`, `GET /api/v1/auth/xyz` | **503** (routing ni siquiera se alcanza) |
| `POST /health`, `HEAD /health`, `GET /health/` | **503** (no son el `GET` exacto exento) |
| `POST /api/v1/auth/register` (cuerpo inválido, sin usuarios creados) | **503** — Date `14:57:20 GMT`, traceId `8d6f2ef4523d5eb61a54710974b9dc97` |
| `GET /` vía CloudFront | **503** — traceId `719da47185c4d4444ff6b7014931e9c2` (14:46:15 GMT) |
| Directo al ALB: `GET /health` | **200**; `GET /` 12/12 → **503** (flota uniforme en modo confianza) |

Descartado: `AuthenticationRequestLimitsMiddleware` (passthrough si el endpoint no tiene metadata de autenticación); dependencias Mongo/Redis/cuotas (sólo afectan operaciones de auth ya enrutadas, y GET `/` no tiene ruta). `/health` 200 es **liveness sin checks de dependencias** — no acredita sanidad de nada más.

**Repositorio del backend localizado (lectura)**: `github.com/enverdelivery/ENVER-Backend` (clon temporal); `develop` contiene `ApiProblemDetails` idéntico a la respuesta de producción. Su `memoria.md` documenta el gate **«ACTIVATE CLOUDFRONT MODE A/B + AUTH TESTS: COMPLETE / register 201 / login 200 / logout 204»** vía la misma URL el **2026-11-19 ~04:07 UTC**; a las 14:46–14:57 UTC todo falla ⇒ **deriva de configuración posterior a ese gate**, no defecto de código (el mismo código pasó entonces).

**Ramas de deriva posibles (indistinguibles sin acceso AWS)**: (a) cabecera de origen `X-Enver-Origin-Verify` ausente/cambiada en la distribución `E2ZL0CKKMP8PIV`; (b) Origin Request Policy `b9f8d40a-b6b7-4d1c-9cbf-dd55d50341b6` desprendida o sin reenviar `CloudFront-Forwarded-Proto`/`CloudFront-Viewer-Address`; (c) secreto runtime de los hosts (`/etc/enver/cloudfront-origin.json` → `/run/enver/appsettings.Runtime.json`) distinto del de la distribución.

**Matriz de acceso comprobada**: backend repo = lectura ✅ · AWS = ❌ (sin CLI/`~/.aws`/módulos/vars; operaciones históricas hechas desde OTRO equipo con perfil `enver-infra`) · `kubectl` sólo `docker-desktop` (daemon caído) · sin `gh`. **No se imprimieron secretos, no se mutó nada, no se desplegó.**

**Checklist para el responsable de infraestructura (sólo lectura)**:
1. `aws cloudfront get-distribution-config --id E2ZL0CKKMP8PIV` → CustomHeaders contiene `X-Enver-Origin-Verify` (valor NO imprimir) y el behavior tiene `OriginRequestPolicyId=b9f8d40a-…`.
2. En A `i-0a66085b7b2411393` y B `i-00de11a3f3c1a8aa5` (SSM): `Enabled=true` en `/etc/enver/cloudfront-origin.json`, config efectiva en `/run/enver/appsettings.Runtime.json`, servicio/contenedor activos, digest de imagen `sha256:4148390644…`.
3. Journald con los traceIds/horas de la tabla (el adaptador **no registra el motivo** de rechazo — carencia de observabilidad a considerar).
4. Comparar con los recibos del gate de activación (`final-receipt.json`, ~04:07 UTC) para localizar el cambio.

**Verificación Android (4 comandos, re-ejecutados tras la investigación)**: `compileDebugKotlin` BUILD SUCCESSFUL · `testDebugUnitTest` **53/53, 0 fallos** · `assembleDebug` BUILD SUCCESSFUL · `lintDebug` **0 errores / 23 warnings** (baseline). Sin cambios de código Android en esta ronda.

**Estado por capas**: código Android implementado ✅ · pruebas automatizadas ✅ · API pública (health) respondiendo ✅ · **autenticación real E2E ❌ BLOQUEADA (503 de confianza)** · **artefacto firmado Play ❌ (keystore pendiente, requisito independiente; sin nuevo release en esta ronda)**.
