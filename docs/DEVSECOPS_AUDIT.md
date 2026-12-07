# Auditoría DevSecOps — ENVER (app Android + superficie backend/expuesta)

> **Fecha de evidencia**: 2026-11-25  
> **Alcance**: solo lectura del árbol versionable + comandos de verificación ejecutados en esta sesión.  
> **No es**: un pentest, un escaneo dinámico de red, ni una aprobación de seguridad.  
> **Regla**: ningún porcentaje de “seguridad” se declara sin método previo; pasar tests unitarios **no** implica ausencia de vulnerabilidades.

---

## 0. Método de puntuación (definido ANTES de evaluar)

1. Cada control recibe **uno** de estos estados (columna *Estado*):
   - `implementado-verificado` — existe en código/config **y** hay evidencia de ejecución o inspección directa en esta sesión.
   - `parcial` — existe pero incompleto, con limitación explícita.
   - `ausente` — no existe en el proyecto.
   - `no verificado` — hay indicios de existencia pero **no** se ejecutó prueba ni se abrió el artefacto suficiente para afirmarlo.
   - `no aplicable` — fuera del alcance de esta app hoy.
2. **No** se calcula un score global tipo “X% seguro”. Si el profesor exige un porcentaje, la respuesta honesta es: *no es calculable con la evidencia disponible*; se reportan conteos por estado y severidad.
3. Severidad = impacto × explotabilidad en el contexto de esta app (token JWT local, HTTPS forzado en cliente, backend con 503 global):
   - **Crítico**: acceso a cuenta/sesión o robo de credencial sin interacción compleja.
   - **Alto**: exposición de datos sensibles o bypass de control de acceso con precondiciones razonables.
   - **Medio**: endurecimiento ausente que aumenta superficie o dificulta detección.
   - **Bajo**: higiene, DX, deuda menor sin explotación directa demostrada.
   - **Info**: observación contextual.
4. Cobertura OWASP: se evalúa **Top 10 web/API** y **OWASP Mobile Top 10** solo donde hay evidencia en el cliente ENVER; lo que depende de AWS/CloudFront/backend se marca `no verificado` con la causa.
5. Un control solo es `implementado-verificado` si: (a) el archivo/línea existe, (b) no se contradice con otro hallazgo, y (c) la verificación es inspección o comando ejecutado (no “debe funcionar”).

### 0.1 Fórmula de cumplimiento (FT-09 T-A1 — obligatoria para el % del encargo)

> Regla de aprobación de producto (2026-11-29): el porcentaje se publica **solo** con esta fórmula y sus componentes a la vista.

```
cumplimiento (%) = controles cumplidos-verificados / controles aplicables × 100
```

- **Numerador**: solo controles en estado `implementado-verificado`.
- **Denominador (aplicables)**: `implementado-verificado` + `parcial` + `ausente` + `no verificado`.
- **Parciales y no verificados** cuentan en el denominador y **NO** en el numerador (nunca se promueven por “casi”).
- **`no aplicable`** se excluye del denominador (no es control de esta app hoy).
- Prohibido: eliminar filas para subir el %, cambiar la fórmula después de medir, o mezclar severidades (el % no pondera por impacto; las severidades se reportan aparte, §4).
- Cada control del numerador exige **evidencia** (ruta o comando) en la tabla §1; sin evidencia = `no verificado`.

---

## 1. Matriz de controles (evidencia real)

| Control / riesgo | Evidencia (ruta o comando) | Estado | Severidad | Acción correctiva | Prueba de verificación |
|---|---|---|---|---|---|
| Secretos en archivos versionables | Escaneo patrones `AIza`/`AKIA`/`BEGIN PRIVATE`/`ghp_`/`aws_secret` en árbol (excl. build/.git/node_modules): 0 coincidencias reales de secreto. `gradle.properties` trackeado solo con `org.gradle.jvmargs`, `org.gradle.configuration-cache`, `kotlin.code.style`. `local.properties` en `.gitignore`. | implementado-verificado | — | Mantener deny-list constitución §C | Repetir escaneo en cada PR (CI ya lo hace) |
| Hardcode de credenciales en Kotlin/XML | Grep `password=`/`api_key=` solo en UI de login/registro y placeholders de docs; `AuthApi` envía credencial en body HTTPS, no las imprime | implementado-verificado | — | — | Tests `AuthApiIntegrationTest` (cuerpo exacto, sin logs) |
| Transporte HTTPS | `AuthApi.kt:33-37` `require(baseUrl.startsWith("https://"))` en prod; base `https://d3htt8nzgp6ksn.cloudfront.net` | implementado-verificado | — | Mantener para V1 | Test existente HTTPS-only |
| Certificate pinning / Network Security Config | Sin `networkSecurityConfig` en manifest; sin `res/xml/network_security_config.xml` | ausente | Medio | Añadir NSC (cleartext deny + pinning opcional) con spec | Test de configuración + probe |
| Seguimiento de redirecciones 3xx | `AuthApi.kt:92-93` `instanceFollowRedirects = false` | implementado-verificado | — | Replicar en transporte V1 | Test 3xx no seguido |
| Timeout de red | `AuthApi` `connectTimeout`/`readTimeout` 10 s | implementado-verificado | — | Igual en V1 | Test timeout |
| Almacenamiento de token | `KeystoreTokenStorage.kt`: AES-256/GCM, clave AndroidKeyStore no exportable; prefs solo IV+ ciphertext+exp | implementado-verificado | — | No persistir en claro | `SessionManagerTest` (15) |
| Expiración de sesión | `SessionManager` limpia token expirado; sin refresh token (por diseño PDF `expiresIn=900`) | implementado-verificado | Info | UX de re-login al expirar | Tests de expiración |
| Cierre de sesión real | `PerfilScreen` → `authRepository.cerrarSesion()` → `POST /logout` Bearer; limpia siempre local | implementado-verificado | — | — | Tests logout 204/401 + UI wiring |
| Restauración de sesión al reabrir app | `AppNavHost` `startDestination = WELCOME`; no hay guard por `haySesion()` al crear nav | implementado-verificado (comportamiento actual) | Bajo | Decisión producto: auto-login vs siempre welcome (Memoria pendiente) | Inspección + decisión humana |
| PII en logs | Único `Log.d` = `AuthGraph` tag `EnverAuth` con `op`/`etapa`/`http-o-fallo`/`duración`; test cubre ausencia de datos sensibles | implementado-verificado | — | Extender mismo patrón a V1 | Test diagnóstico |
| Password en logs/UI | Campo password con visual oculta; no hay `Log` de password | implementado-verificado | — | — | Inspección |
| Validación de entrada auth | `ValidacionEntrada`: email `@uttt.edu.mx`, password ≥12, teléfono 10 dígitos | implementado-verificado | — | Teléfono aún sin contrato backend (no se envía) | `ValidacionEntradaTest` 11 |
| Validación de entrada pedido/tarifa/hora | `ValidacionTarifa` (8), `ValidacionHora` (4); campos de texto del wizard con límites locales | parcial | Bajo | Alinear con contrato `POST /orders` al implementar | Tests existentes |
| Upload de imagen | Sin `media/presign` en prod (grep 0); foto solo local FileProvider | no aplicable (bloqueado contrato/infra) | — | Spec FT-07 R10 | Grep cierre |
| Validación de contenido de imagen en servidor | No hay endpoint de upload activo | no verificado (backend) | — | Exigir al backend al desbloquear media | — |
| Permisos Android (mínimo privilegio) | Manifest: INTERNET, CAMERA, ACCESS_FINE/COARSE_LOCATION; `uses-feature camera required=false`; sin READ_MEDIA_IMAGES actual | implementado-verificado | — | No añadir permisos sin spec | Diff manifest + skill maps |
| Runtime permission camera/location | `CreateOrderFlowScreen` `RequestPermission`/`TakePicture`; `CreateOrderStep2Screen` `RequestMultiplePermissions` + Geocoder | parcial | Medio | Verificar rationale/deny en dispositivo (sin device hoy) | Test instrumentado o revisión manual en `AUWK4…` |
| FileProvider scope | Authority `com.uttt.enverdelivery.app.fileprovider`; paths solo `cache-path order_photos/` | implementado-verificado | — | Mantener | Grep authority + `file_paths.xml` |
| `allowBackup` | `AndroidManifest.xml:17` `true`; `backup_rules.xml` y `data_extraction_rules.xml` **vacíos (templates)** | parcial | Alto | Excluir prefs de sesión o `allowBackup=false` con spec | Revisión de rules + prueba backup |
| Minify / R8 / proguard | `app/proguard-rules.pro` **no existe**; release `optimization.enable = false` | ausente | Medio | Endurecer release (pendiente Memoria #4) | `assembleRelease` + inspección |
| Dependencias obsoletas / CVE | Sin Dependabot/renovate; versions fijas en `libs.versions.toml`; **no** se ejecutó auditoría SCA (sin herramienta en repo) | no verificado | Medio | Añadir SCA en CI (sola) o renovate con aprobación | Comando SCA pendiente |
| CI gates | `.github/workflows/ci.yml`: secret scan + `assembleDebug` + `testDebugUnitTest` + `lintDebug`; triggers PR/push `main`; `permissions: contents: read` | implementado-verificado | — | Añadir SAST/SCA/instrumentadas cuando haya device | Workflow leído |
| SAST más allá de Lint | Solo Android Lint (28 warnings + 1 hint, 0 errors) | parcial | Medio | CodeQL/Kotlin linter extra si el profesor lo exige | — |
| Authz / roles en cliente | Sin endpoints de rol implementados; UI modo estático; enrollment deshabilitado | implementado-verificado (por no implementar) | — | No confiar en `activeRole` local para elegibilidad | Spec FT-07 R9 |
| Manejo de errores HTTP | `AuthRepositoryApi` mapea 401/409/429/4xx/5xx/red con mensajes honestos; no vacía listas en error | implementado-verificado | — | Igual en orders | Tests HTTP |
| Inyección / SQLi | Sin base local SQL; prefs cifradas | no aplicable | — | — | — |
| SSL/TLS user trust | Dependiente del sistema + CloudFront; sin pinning | parcial | Medio | NSC + pinning opcional | — |
| Anti-tampering / root detection | Ausente | ausente | Bajo | Solo si requisito de producto | — |
| Ejecución de pruebas instrumentadas | Solo plantilla `ExampleInstrumentedTest`; `adb devices` **vacío**; 0 runs instrumentados | no verificado | Medio | Ejecutar en dispositivo al haberlo | `connectedDebugAndroidTest` pendiente |
| Escaneo de secretos en CI | Paso `Escaneo de secretos expuestos` en `ci.yml` | implementado-verificado | — | Mantener | Workflow |
| Commits con artefactos de build | Untracked en worktree: `app/release/app-release.aab`, `build*.txt`, `lint_out.txt`, etc. **no trackeados**; `check-ignore` no los ignoró en la sonda de esta sesión | parcial | Medio | `.gitignore` para `*.aab`, logs root; no commitear | `git status` + `check-ignore` |
| MCP servers | No hay `opencode.json`/`opencode.jsonc` en raíz; `.opencode/` solo `agents/`, `skills/`, `node_modules/`, `package.json` | implementado-verificado (ausencia) | Info | Documentar “0 MCP” | Listado directorio |
| Agentes OpenCode | 10 archivos en `.opencode/agents/` | implementado-verificado | Info | — | Listado |
| Skills | 2: `enver-maps-camera-permissions`, `enver-ui-preservation` | implementado-verificado | Info | — | Listado |
| Memoria / configs de agente | `Memoria.md`, `AGENTS.md`, `.specify/memory/constitution.md` (Borrador), skills con deny-list | implementado-verificado | Info | Ratificar constitución | — |

**Conteos de la matriz (fórmula del §0; re-contados 2026-11-25):**  
- **Criterio de conteo**: 1 fila de la tabla §1 = 1 control (las celdas no se parten por `|` internos). Estado = primer token de la columna *Estado* (los sufijos entre paréntesis no crean estados nuevos).  
- **Filas totales**: **36** (no 23 ni 33 — corrección de la cifra previa errónea).  
- `implementado-verificado` = **22** · `parcial` = **6** · `ausente` = **3** · `no verificado` = **3** · `no aplicable` = **2** → 22+6+3+3+2 = **36**.  
**No** se deriva un % de seguridad a partir de estos conteos (no son controles ponderados ni un framework de madurez certificado).

### 1.1 Inventario de endpoints FT-07 (cinco dimensiones separadas)

> **Criterio**: la partición por *estado de contrato* de los **18** endpoints nuevos del PDF v3 es **exclusiva** (una fila = un estado primario). La columna *infra* es una **dimensión transversal** (aplica a la verificación real de todos), no un sexto estado primario.

| Dimensión | Criterio de conteo | Resultado (2026-11-25) |
|---|---|---|
| A. Documentados en PDF v3 (nuevos, fuera auth) | Filas de la matriz spec §4.1 | **18** |
| B. Código implementado en `src/main` (ruta de red nueva) | Greps de rutas de los 18 en `app/src/main` → archivos con método de red | **0** |
| C. Probados con mocks JVM (cuerpo/headers/status) | Suites con aserción de request hacia esas rutas | **0** de los 18 (auth sí: 27 tests, fuera de este inventario) |
| D. Probados contra backend real con éxito 2xx | Sondeos con evidencia de 2xx en la ruta | **0** de los 18 |
| E. Bloqueados | Partición primaria de los 18 | ver abajo |

**E. Partición primaria (suma 18):**

| Estado primario | n | IDs |
|---|---|---|
| implementable (request confirmado; response no requerida por la UI) | **2** | #7 `POST /orders`, #17 `POST …/rating` |
| bloqueado por contrato `[CAPEND]` | **15** | #1–#6, #8–#16 (incluye #16, que **además** tiene dimensión infra para upload) |
| pendiente de aprobación (módulo 010 en revisión) | **1** | #18 `rescuer-enrollment` |
| **Total** | **18** | |

Nota de la discrepancia previa: el resumen antiguo decía `2+14+1=17` y omitía contar #16 en el total (lo dejaba solo en una nota dual). Aquí **#16 cuenta una sola vez** bajo contrato (15), con infra como atributo secundario documentado.

**Dimensión transversal de infraestructura (no es un estado primario):**  
sondeo real 2026-11-25: `GET /health`→**200**; `GET` de rutas protegidas (`/api/v1/orders`, `/orders/mine`, `/users/me`, swagger, presign)→**401** `authentication_failed` (enrutamiento/autenticación del gateway **sí responde**); `POST /api/v1/orders`, `POST …/rating`, `POST …/cancel`, `POST …/accept`, `POST /auth/login`, `POST /auth/register`→**503** `temporarily_unavailable`.  
Conclusión honesta: **0/18** completan E2E; los GET ya no son 503 globales (cambio respecto al informe anterior), pero **toda mutación relevante a FT-07 sigue 503** → verificación real de #7/#17 bloqueada por infra hasta que POST deje de 503. No se afirma integración real.

---

## 2. OWASP Top 10 (API/web) — evaluación con evidencia de cliente

| # | Riesgo | Evaluación ENVER | Estado |
|---|---|---|---|
| A01 | Broken Access Control | No hay endpoints autorizados implementados fuera de auth; sin elevación de rol en cliente. Riesgo residual **en backend** (no auditado aquí). | Cliente: parcial / Backend: no verificado |
| A02 | Cryptographic Failures | Token cifrado AES-GCM Keystore; HTTPS; sin pinning. | parcial |
| A03 | Injection | Sin sinks SQL/HTML dinámico relevantes; JSON manual sin eval. | Cliente: implementado-verificado |
| A04 | Insecure Design | Demo local declarada; sin refresh token; enrollment deshabilitado. `allowBackup` con rules vacías = diseño de backup débil. | parcial |
| A05 | Security Misconfiguration | `allowBackup=true` + rules template; sin NSC; release sin minify; CI mínimo. | parcial |
| A06 | Vulnerable Components | No se ejecutó SCA. | no verificado |
| A07 | Auth Failures | Auth real con validación fuerte de password/email; sin MFA/lockout visibles en cliente (lockout puede ser 429 backend). | parcial |
| A08 | Software/Data Integrity | Sin dependencias de update signature; CI usa actions por tag no SHA (Memoria ya lo nota). | parcial |
| A09 | Logging/Monitoring Failures | Logs mínimo sin PII; sin telemetry de seguridad en cliente. | parcial |
| A10 | SSRF | Cliente no acepta URLs de usuario para fetch server-side. | no aplicable |

---

## 3. OWASP Mobile Top 10 — evaluación

| # | Riesgo | Evaluación | Estado |
|---|---|---|---|
| M1 | Improper Platform Usage | Permisos runtime solicitados; FileProvider exported=false. Sin prueba en device. | parcial |
| M2 | Insecure Data Storage | Token/identidad cifrados; **pero** prefs de sesión candidatas a backup cloud con allowBackup=true y rules vacías. | parcial ( Alto ) |
| M3 | Insecure Communication | HTTPS obligatorio en cliente; sin pinning; 3xx no seguidos. | parcial |
| M4 | Insecure Authentication | Credencial solo en body HTTPS; sin biometría; sesión local con expiración. | implementado-verificado (cliente) |
| M5 | Insufficient Cryptography | AES-256/GCM Keystore. | implementado-verificado |
| M6 | Insecure Authorization | Sin pantallas de rol con datos reales; modo UI no es autorización. | implementado-verificado (por diseño) |
| M7 | Client Code Quality | Lint 0 errors; sin R8; sin análisis estático extra. | parcial |
| M8 | Code Tampering | Sin root/tamper detection. | ausente (Bajo) |
| M9 | Reverse Engineering | Debuggable default en debug; release sin minify facilita RE. | parcial |
| M10 | Extraneous Functionality | Acceso de prueba debug **eliminado** (Memoria auth); sin backdoor DEV_TEST. | implementado-verificado |

---

## 4. Hallazgos por severidad (resumen para Fase 4)

### Alto
1. **`android:allowBackup="true"` con `backup_rules.xml` / `data_extraction_rules.xml` vacíos**  
   - Evidencia: `AndroidManifest.xml:17`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`.  
   - Impacto: posible extracción de prefs (blob cifrado; la clave Keystore suele no viajar en backup, lo **reduce** el impacto pero no lo elimina si hay copia de prefs + device compromise o bugs de restore).  
   - Acción: spec de endurecimiento (excluir `enver_session_secure` o `allowBackup=false`); **no** se cambia en este slice sin aprobación.

### Medio
2. **Sin Network Security Config** (cleartext denegado solo por código HTTPS en AuthApi; sin regla XML de plataforma).  
3. **Release sin minify/proguard** (`optimization.enable = false`, sin `proguard-rules.pro`).  
4. **Sin SCA/CVE scanning** en CI ni local ejecutado.  
5. **Artefactos de build sin ignorar** en worktree (`app-release.aab`, `*.txt` de log) → riesgo de commit accidental.  
6. **0 pruebas instrumentadas ejecutadas**; permisos runtime no verificados en device.  
7. **CI sin SAST** más allá de Lint; actions por tag (supply chain).

### Bajo / Info
8. Sin root detection / anti-tampering.  
9. Sin pinning TLS.  
10. Siempre arranca en Welcome (no restaura sesión) — producto, no vuln.  
11. Conteos de agentes/skills/MCP: 10 / 2 / 0.

### Infraestructura (no defecto de código de la app)
12. **Estado de red 2026-11-25 (re-sondeo)**: `GET /health`=200; GET protegidos (`orders`, `orders/mine`, `users/me`, swagger, `media/presign`)=**401**; POST `orders`/`rating`/`cancel`/`accept` y `auth/login`/`auth/register`=**503**. Antes se reportaba 503 global en GET; **ese dato quedó obsoleto**. Las mutaciones que FT-07 necesita (#7, #17) siguen bloqueadas por infra (503), no por contrato en el request.

---

## 5. Respuestas a las 20 preguntas del profesor

> Convención: **[ejecutado]** = comando/inspección en esta sesión · **[pendiente]** = no se ejecutó · **[no aplica]**.

1. **¿Cuánto pesa la seguridad hoy?**  
   No hay porcentaje defensible. Método §0 + re-conteo §1: **36** controles → 22 `implementado-verificado`, 6 `parcial`, 3 `ausente`, 3 `no verificado`, 2 `no aplicable`. Pasar 75 tests JVM ≠ app segura.

2. **¿Qué del OWASP Top 10 se evaluó?**  
   Top 10 API §2 completo a nivel **cliente** con evidencia; riesgos de servidor/backend = `no verificado` (sin acceso a pentest ni AWS). Mobile Top 10 §3 completo con mismas límites.

3. **¿Vulnerabilidades críticas conocidas?**  
   **No** se ejecutó SCA/SAST de dependencias ni fuzzing. No se afirma “0 críticas”. Crítico potencial no demostrado: backup de sesión + falta de NSC; requiere análisis de platform backup.

4. **Comparación con banca/fintech**  
   **No aplica** como estándar de este repo; ENVER no es app financiera certificada. Brechas típicas fintech ausentes aquí: MFA, biometría, pinning, R8, jailbreak detection, certificación de canal seguro.

5. **CI/CD real vs manual**  
   **Real (GitHub Actions)**: secret scan, assembleDebug, testDebugUnitTest, lintDebug, upload artifacts ([ejecutado] lectura de `ci.yml`).  
   **Manual/local**: comandos Gradle del AGENTS §8.  
   **No existen en CI**: CodeQL, Dependabot, instrumentadas, SCA, release signing pipeline.

6. **Endpoints consumidos de verdad**  
   **Consumidos en producción (cliente)**: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout` (HTTPS CloudFront).  
   **18 endpoints V1 de FT-07**: **0** con código en `src/main`, **0** mocks de esas rutas, **0** 2xx reales (ver §1.1).  
   **Documentados en PDF v3**: 21 totales (3 auth + 18).  
   Sondeo 2026-11-25: health 200; GET protegidos 401; POST orders/rating/cancel/accept y auth login/register **503** → sin E2E de mutación.

7. **Agentes IA / skills**  
   Agentes: **10** (`docs-keeper`, `layer-guardian`, `plan-architect`, `security-reviewer`, `slice-scaffolder`, `spec-drafter`, `task-decomposer`, `test-writer`, `traceability`, `visual-preservation`).  
   Skills: **2** (`enver-maps-camera-permissions`, `enver-ui-preservation`).  
   Criterio: archivos en `.opencode/agents/*.md` y `.opencode/skills/*/SKILL.md`.

8. **Archivos de memoria/config**  
   `Memoria.md`, `AGENTS.md`, `.specify/memory/constitution.md` (Borrador sin ratificar), `CHECKLIST_PR.md`, plantillas `.specify/templates/*`, specs bajo `specs/`. Config opencode de MCP: **no existe**.

9. **Tests: cuántos, cómo, resultado**  
   Comando: `.\gradlew.bat :app:testDebugUnitTest` (últimos XML en `app/build/test-results/testDebugUnitTest/`).  
   **75 tests, 7 suites, 0 fallos/errores** [ejecutado en árbol actual].  
   Desglose: AuthApiIntegration 27 · SessionManager 15 · UsuarioUi 9 · ValidacionEntrada 11 · ValidacionTarifa 8 · ValidacionHora 4 · ExampleUnitTest 1.

10. **Pantallas sin pruebas / tipos de test ausentes**  
    Sin tests UI Compose de pantallas Home/Perfil/Pedidos/wizard (solo lógica pura). Sin instrumentadas ejecutadas. Sin tests de red contra backend real (503). Sin tests de permisos en device.

11. **Otras pruebas ejecutadas**  
    `:app:compileDebugKotlin`, `:app:assembleDebug`, `:app:lintDebug` (0 errors, 28 warnings + 1 hint) según evidencia de tareas 4–6 [historial + XML lint]. En **esta sesión** no se re-corrió Gradle completo; se re-leen XML de tests/lint existentes. Sondeos curl: health 200 / orders 503 / users/me 503 / swagger 503.

12. **¿Hay MCP real o solo de entorno?**  
    **0 MCP servers** configurados en el proyecto (sin `opencode.json`). Skills/agentes son archivos Markdown locales, no MCP.

13. **Validación de imágenes**  
    Cliente: solo cámara local + FileProvider; **sin** envío a servidor. Servidor: endpoint `media/presign` **no verificado** (503 + S3 sin desplegar según PDF). No se afirma validación de tipo/tamaño/hash en servidor.

14. **Validación de texto**  
    Auth: email institucional, password ≥12, nombre ≤50, teléfono 10 dígitos (no se envía). Pedido: tarifa sanitizada; límites de títulos/detalles locales. **Sin** WAF/normalización server-side verificable.

15. **¿Se puede borrar la cuenta?**  
    **No**. Sin endpoint de delete en contrato móvil v3 implementado; sin UI de borrado. Logout limpia **sesión local**, no la cuenta en backend.

16. **Permisos**  
    Declarados: INTERNET, CAMERA, ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION (+ feature camera opcional). Runtime: cámara y ubicación vía ActivityResult. **No verificados en device** (adb vacío). Sin permisos de storage/contacts.

17. **Persistencia de sesión al reabrir**  
    **No** restaura navegación a Home: `startDestination = WELCOME`. El token **puede** seguir cifrado en prefs hasta expirar, pero el arranque UI es Welcome/Login. Comportamiento documentado en Memoria tareas 4–6.

18. **Funciones ML/GenAI**  
    **Ninguna**. Sin deps de ML/LLM en `libs.versions.toml` ni código.

19. **Logout consumido de verdad**  
    **Sí**: Perfil → `cerrarSesion()` → `POST /api/v1/auth/logout` con Bearer + limpieza local siempre. E2E con servidor real **bloqueado** (503). Cubierto por tests mock.

20. **Notificaciones push**  
    **No**. Sin Firebase Messaging ni canales de notificación en Manifest/deps.

---

## 6. Pruebas automatizadas en dispositivo físico

| Ítem | Resultado |
|---|---|
| Dispositivo visible en `adb devices -l` | **Ninguno** (lista vacía, 2026-11-25) |
| `connectedDebugAndroidTest` | **No ejecutado** — pendiente con comando `.\gradlew.bat :app:connectedDebugAndroidTest` cuando haya device |
| Capturas / recorrido manual permisos | **Pendiente** |
| E2E auth/órdenes contra backend | **Bloqueado** por 503 CloudFront |

---

## 7. Comandos ejecutados en esta auditoría (lista)

- Inspección de archivos: `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `ci.yml`, `AuthApi.kt`, `SessionManager.kt`, `KeystoreTokenStorage.kt`, `AuthGraph.kt`, `backup_rules.xml`, `data_extraction_rules.xml`, `file_paths.xml`, specs FT-07, constitución, AGENTS, CHECKLIST, Memoria.
- Escaneo de secretos por patrones en árbol versionable (0 hits de secreto real).
- Conteo de `@Test` por archivo + suma XML `testDebugUnitTest` = 75/0.
- Greps de rutas CAPEND en `src/main` = 0 en todas las rutas.
- `git status` / `git log` / `git ls-files` / `git check-ignore`.
- `adb devices -l` → vacío.
- Sondeos de red 2026-11-25 (esta sesión): `GET /health` 200; GET protegidos 401; POST orders/rating/cancel/accept + auth login/register 503 (cuerpos `problem+json` citados en §1.1/§4).

**No ejecutados (pendientes declarados):** `assembleDebug`/`lintDebug` re-corridos en esta pasada; SCA de dependencias; pentest; instrumentadas; verificación de backup restore; pruebas con backend real sin 503.

---

## 8. Qué NO se cambió en esta auditoría

- Cero cambios de código de producción, Manifest, Gradle, dependencias o permisos.  
- Únicos cambios de documentos en la fase de revisión SDD: correcciones respaldadas en `specs/FT-07-integracion-api-v1/{spec,tasks}.md` (ruta R2, estado de dispositivo, conteo de tareas) y creación de este informe.  
- Sin commits, push, merge ni reset.

---

## 9. Auditoría 2ª — FT-09 (fecha de evidencia: 2026-11-29)

> Aplica la fórmula del **§0.1**. Alcance: mismo árbol versionable, re-evaluación post-FT-09. Sigue **sin** ser pentest ni aprobación de seguridad.

### 9.1 Transiciones de estado desde la 1ª auditoría (2026-11-25 → 2026-11-29)

| Control | Antes | Ahora | Evidencia del cambio |
|---|---|---|---|
| NSC / cleartext | `ausente` | `parcial` | `app/src/main/res/xml/network_security_config.xml` + atributo en Manifest; cleartext deny verificado; **pinning sigue ausente** (evaluado, no implementado: rotación/failover requiere operación) |
| `allowBackup` / rules de backup | `parcial` (rules vacías) | `implementado-verificado` | `backup_rules.xml` y `data_extraction_rules.xml` excluyen `enver_session_secure` y `enver_rescuer_secure`; verificado por `SecurityBackupTest` + inspección. Restauración en dispositivo: **no verificada** (limitación) |
| SCA / Dependabot | `no verificado` (sin config) | `parcial` | `.github/dependabot.yml` (gradle + github-actions, semanal, sin auto-merge). Ejecución real pendiente hasta Actions |
| Minify / R8 | `ausente` | `ausente` (intento documentado) | `optimization.enable=true` → `assembleRelease` **falla**: falta `android.r8.gradual.support` (requiere `gradle.properties`, prohibido sin autorización) → **revertido a false**; deuda abierta |
| CI gates | `implementado-verificado` | `implementado-verificado` | `ci.yml` conserva secret-scan/assemble/test/lint **y añade** paso visible `Suite de seguridad`; ejecución pendiente hasta Actions |

**Filas nuevas (2)**: (a) suite de pruebas de seguridad automatizada → `implementado-verificado`; (b) UX «Eliminar cuenta» sin efectos destructivos → `implementado-verificado`.

### 9.2 Conteo y % (fórmula §0.1)

- **Filas totales**: **38** (36 previas + 2 nuevas).
- `implementado-verificado` = **25** · `parcial` = **7** · `ausente` = **2** · `no verificado` = **2** · `no aplicable` = **2** → 25+7+2+2+2 = 38.
- **Aplicables (denominador)** = 38 − 2 `no aplicable` = **36**.
- **`cumplimiento = 25 / 36 × 100 = 69,4 %`**.
- Evolución: 1ª auditoría con la misma fórmula → 22/34 = **64,7 %** → **+4,7 puntos**.
- Los 11 no-cumplidos: 7 `parcial` + 2 `ausente` + 2 `no verificado` (todos en el denominador).

### 9.3 Cobertura OWASP MASVS / Mobile Top 10 (cliente)

| Área | Estado |
|---|---|
| MASVS-STORAGE / M2 | Token cifrado AES-GCM; prefs sensibles excluidas de backup → mejora, sigue `parcial` (allowBackup=true) |
| MASVS-NETWORK / M3 | HTTPS + 3xx no seguido + timeouts + **NSC cleartext deny** → `parcial` (sin pinning) |
| MASVS-PLATFORM / M1 | Permisos mínimos + FileProvider restringido; runtime permissions **sin verificar en device** → `parcial` |
| MASVS-CRYPTO / M5 | AES-256/GCM Keystore → `implementado-verificado` |
| MASVS-AUTH / M4 | Validación fuerte + expiración + logout real → `implementado-verificado` (cliente) |
| MASVS-CODE / M7, M9 | Lint 0 errores + suite seguridad; **sin R8**, sin SAST extra → `parcial` |
| MASVS-RESILIENCE / M8 | Sin root/tamper → `ausente` (bajo) |
| Mobile Top 10 | Ver tabla §3 actualizada: M2/M3 mejoran, resto igual |

### 9.4 Vulnerabilidades por severidad (revisión 2ª)

- **Crítico**: **0** identificadas.
- **Alto**: **1** → backup (ahora con prefs excluidas; restos: `allowBackup=true` para otras prefs sin datos sensibles conocidos) — baja a **Medio-residual**.
- **Medio**: NSC sin pinning · R8 ausente · SCA sin ejecutar · SAST solo Lint · instrumentadas sin correr · artefactos de build sin ignorar.
- **Bajo/Info**: sin root detection · sin pinning · arranque en Welcome · 0 MCP.

### 9.5 Pruebas ejecutadas (evidencia de comandos)

| Comando | Resultado |
|---|---|
| `.\gradlew.bat :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| `.\gradlew.bat :app:testDebugUnitTest` | **190 tests, 22 suites, 0 fallos** (baseline 133 → **+57**; suite `app.security.*` = seguridad) |
| `.\gradlew.bat :app:testDebugUnitTest --tests "com.uttt.enverdelivery.app.security.*"` | BUILD SUCCESSFUL (paso de CI replicado localmente) |
| `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL |
| `.\gradlew.bat :app:lintDebug` | **0 errores, 34 warnings, 1 hint** (baseline 0/28/1; +6 = iconos AutoMirrored deprecados preexistentes de FT-08) |
| `.\gradlew.bat :app:assembleRelease` (R8 enable=true) | **FALLA** (flag `android.r8.gradual.support`) → revertido |
| `adb devices -l` | **1 dispositivo: `R5CY20EEL7V` (SM-S926B)** — corrige el "vacío" de la 1ª auditoría; `connectedDebugAndroidTest` **sigue sin ejecutarse** |

### 9.6 Pendientes por riesgo (ordenados)

1. **Medio — R8 release**: requiere autorización para escribir `android.r8.gradual.support` en `gradle.properties` (o aceptar config de AGP 9). Deuda abierta.
2. **Medio — SCA/CodeQL no ejecutados**: Dependabot+CI configurados; resultados reales solo cuando Actions corra en el PR. CodeQL/Kotlin SAST: evaluado, **no** implementado (A06/A08 siguen `no verificado`/`parcial`).
3. **Medio — instrumentadas con device disponible**: ~~comando `.\gradlew.bat :app:connectedDebugAndroidTest` pendiente~~ → **ejecutado 2026-12-03 con éxito (1/0 en SM-S926B, ver §10.1)**; queda solo la verificación manual de permisos runtime M1 en dispositivo.
4. **Medio — pinning TLS**: evaluado como no recomendable hoy sin operación de rotación; queda decisión de producto.
5. **Bajo — eliminación completa de cuenta (T-D4)**: hoy solo UX honesta; la eliminación real (datos + dependencias backend) **está pendiente de aprobación y de contrato**; no existe endpoint.
6. **Bajo — artefactos de build sin ignorar** en `.gitignore` (riesgo de commit accidental).

### 9.7 Evaluación CodeQL / Kotlin SAST (T-E3)

- **Opción A — CodeQL GitHub (gratis para repos públicos/privados con Actions)**: config pura (workflow `codeql.yml` con `languages: kotlin`); **declarada NO ejecutada** hasta que Actions corra. Riesgo de config: requiere `security-events: write` (permiso adicional al `contents: read` actual).
- **Opción B — detekt/ktlint como SAST ligero**: **descartada** por ahora: añadiría dependencias nuevas (constitución §A.13, cero deps sin aprobación).
- **Decisión**: no se añade workflow de CodeQL en este slice (evita ampliar permisos sin revisión de seguridad); queda como pendiente de aprobación con la opción A. El Lint actual + suite de seguridad cubren lo verificable localmente.

## 10. Verificación FT-11 (2026-12-03) — flujo repartidor + sync + notificaciones

Auditoría de verificación del slice FT-11 (`specs/FT-11-flujo-repartidor-sync-devsecops/`). No cambia la fórmula §0.1 ni la métrica §9 (siguen vigentes: **69,4 %**); añade evidencia de ejecución y actualiza el pendiente §9.6-3.

### 10.1 Gates ejecutados (evidencia real)

| Comando | Resultado |
|---|---|
| `.\gradlew.bat :app:compileDebugKotlin` | **EXIT=0** |
| `.\gradlew.bat :app:testDebugUnitTest` | **284 tests, 41 suites, 0 fallos** (+46 vs cierre FT-10: 238) |
| `.\gradlew.bat :app:assembleDebug` | **EXIT=0** |
| `.\gradlew.bat :app:lintDebug` | **0 errores, 38 warnings, 1 hint** (idéntico al cierre FT-10: sin regresiones nuevas) |
| `.\gradlew.bat :app:connectedDebugAndroidTest` | **EXIT=0 — 1 test, 0 fallos en `SM-S926B` (Android 17)**: 1ª ejecución instrumentada real del proyecto (pasa el pendiente §9.6-3; el test es `ExampleInstrumentedTest`, la verificación manual de permisos M1 sigue pendiente) |
| `adb devices -l` | **1 dispositivo: `R5CY20EEL7V` (SM-S926B)** |

### 10.2 Escaneos de cierre (FT-11)

| Escaneo | Resultado |
|---|---|
| Secretos en archivos nuevos FT-11 (API keys/tokens/passwords) | **0** (única coincidencia = comentario «sin secretos» en `SolicitudNotifier.kt`) |
| `Log.*`/`println` en archivos FT-11 | **0** |
| URLs externas nuevas en UI rescuer (fuera de CAPEND) | **0** |
| Dependencias nuevas/actualizadas en FT-11 | **0** (sin tocar `libs.versions.toml` ni versiones del stack) |
| Permisos nuevos | Solo `POST_NOTIFICATIONS` declarado en el Manifest (requerido por las notificaciones DEMO locales; request runtime en el switch «En guardia», API 33+) |

### 10.3 Nota sobre alcance DevSecOps de FT-11

- FT-11 **no** añade SCA/SAST/pinning/R8: esos pendientes de §9.6 siguen abiertos con la misma condición (autorización humana / ejecución en Actions).
- Las notificaciones son **locales del sistema** (sin FCM, sin tokens, sin red): el riesgo de exposición de datos queda en `NotificationManager` local; sin PII en el texto de la notificación («Nueva solicitud disponible (DEMO)»).
- El repositorio DEMO comparte estado en memoria entre roles (mismo proceso): es el mecanismo de «sync» verificable hoy; **no** se afirma sincronización entre dispositivos (sin backend).

---

## 11. Auditoría 3ª — Metodología ponderada por nivel de evidencia (2026-12-07)

> Sustituye a la fórmula §0.1 para las mediciones nuevas. Las cifras §9.2 (69,4 %) se conservan como historial y **no** son comparables con esta escala.

### 11.1 Por qué se reemplaza la fórmula §0.1

1. **Confundía configurado con verificado**: §9.1 marca «CI gates» y «suite de seguridad» como `implementado-verificado` mientras dice «ejecución pendiente hasta Actions».
2. **No exigía código versionado**: el 2026-12-07 había 86 archivos de `app/src/main` y 48 de pruebas sin versionar (`git status`); la CI nunca podía haberlos verificado.
3. **Filas obsoletas**: §1 afirma «sin NSC» y «`startDestination = WELCOME`», contradichos por el código actual.
4. **Sin ponderación** y **sin la superficie nueva** (Media, push, ubicación, datos bancarios).
5. Contaba un **SCA ficticio** como `parcial` (el plugin no existía y el paso terminaba en `|| true`).

### 11.2 Escala de evidencia (fija; no se cambia tras medir)

| Nivel | Significado | Valor |
|---|---|---|
| 0 | Ausente | 0,00 |
| 1 | Implementado en código/archivo, sin ejecución | 0,25 |
| 2 | Configurado (pipeline/build) y presente en el árbol de trabajo, sin evidencia de ejecución | 0,50 |
| 3 | Ejecutado correctamente en local con evidencia archivada (XML, reporte, salida) | 0,75 |
| 4 | Ejecutado en CI sobre código versionado **o** verificado en dispositivo físico, con evidencia enlazable | 1,00 |
| E | Pendiente de validación externa (Backend/operación): se queda en el nivel alcanzado y se reporta aparte | — |

`cumplimiento (%) = Σ(peso × valor) / Σ(peso) × 100`. Pesos: **3** = un fallo compromete cuenta, sesión o integridad del código; **2** = expone datos o debilita la detección; **1** = endurecimiento/higiene. **28 controles, Σ pesos = 58.** Prohibido quitar filas o cambiar pesos entre mediciones.

### 11.3 Medición inicial (2026-12-07, antes de cualquier cambio)

| # | Control | Peso | Nivel | Puntos | Evidencia |
|---|---|---|---|---|---|
| 1 | Código y pruebas versionados | 3 | 1 | 0,75 | `git status`: 86 + 48 archivos `??` |
| 2 | CI válida ejecutándose en PR | 3 | 2 | 1,50 | `ci.yml` de HEAD válido; sin evidencia de ejecuciones |
| 3 | Detección de secretos | 2 | 2 | 1,00 | grep en `ci.yml` |
| 4 | SAST | 3 | 0 | 0 | — |
| 5 | SCA real | 3 | 0 | 0 | paso ficticio; `dependabot.yml` sin versionar |
| 6 | Lint con umbral | 1 | 3 | 0,75 | `lintDebug` local: 0 errores |
| 7 | Pruebas unitarias/integración | 2 | 3 | 1,50 | 659/0 fallos en local |
| 8 | Suite de seguridad | 2 | 3 | 1,50 | 64/0 fallos en local |
| 9 | Token cifrado | 3 | 3 | 2,25 | `KeystoreTokenStorage` + pruebas JVM |
| 10 | HTTPS + NSC | 3 | 3 | 2,25 | `network_security_config.xml`, `SecurityRedTest` |
| 11 | Pinning o riesgo aceptado formalmente | 2 | 0 | 0 | — |
| 12 | Respaldos | 2 | 2 | 1,00 | exclusiones sin verificar en dispositivo |
| 13 | R8/ofuscación | 2 | 0 | 0 | `optimization.enable = false` |
| 14 | Logs sin PII y suprimidos en release | 2 | 2 | 1,00 | contenido limpio; `Log.d` activo en release |
| 15 | Sesión (expiración, 401, logout servidor) | 3 | 3 | 2,25 | `SessionManagerTest`, `SecuritySesionTest` |
| 16 | Aislamiento cuentas/roles (cliente) | 3 | 3 (E) | 2,25 | `AislamientoPorUsuarioTest`, `SecurityAislamientoTest` |
| 17 | Validación de entradas y moderación de texto | 2 | 3 | 1,50 | `ModeracionTextoTest`, `SecurityEntradasTest` |
| 18 | Carga/recuperación de imágenes | 2 | 2 (E) | 1,00 | subida real con 503; recuperación no implementada |
| 19 | Componentes exportados y deep links | 2 | 3 | 1,50 | `AvisoPedidoEventoTest` |
| 20 | Permisos mínimos en tiempo de ejecución | 2 | 2 | 1,00 | sin verificación en dispositivo |
| 21 | FLAG_SECURE en datos sensibles | 1 | 0 | 0 | — |
| 22 | Integridad/root | 1 | 0 | 0 | — |
| 23 | Análisis del APK (MobSF) | 1 | 0 | 0 | — |
| 24 | UI instrumentada en dispositivo | 2 | 1 | 0,50 | 1 prueba trivial ejecutada |
| 25 | Integridad wrapper/actions | 1 | 1 | 0,25 | sin `distributionSha256Sum`; actions por etiqueta |
| 26 | CD seguro (artefacto, SBOM, sin publicar) | 1 | 0 | 0 | — |
| 27 | Eliminación de cuenta | 2 | 3 | 1,50 | `SecurityEliminarCuentaTest` |
| 28 | Secretos fuera del repositorio | 2 | 4 | 2,00 | `git check-ignore`, `git ls-files` |
| | **Total** | **58** | | **27,25 → 47,0 %** | |

Línea base de ejecución (2026-12-07, `--rerun`): `assembleDebug` OK · `testDebugUnitTest` **659 pruebas / 78 clases / 0 fallos / 0 errores** · `lintDebug` 0 errores, 60 avisos, 2 hints.

### 11.4 Cambios de la Fase 1 (2026-12-07)

- `ci.yml`: eliminada la clave duplicada `contents: read`; eliminado el paso SCA ficticio; corregidos comentarios con codificación dañada.
- `.gitignore`: se ignoran las salidas temporales de la raíz (`/*.txt`, `/parse_xml.py`, `/org/`). No se borró ningún archivo.
- Se trabaja en la rama `chore/devsecops-hardening`. **El versionado (commit/push) queda pendiente de autorización específica del propietario.**

## 12. Auditoría 3ª — Fases 2-6 y medición final (2026-12-07)

Rama `chore/devsecops-hardening`, PR #9 (https://github.com/enverdelivery/ENVER-Movil/pull/9). **No fusionado.** Misma metodología, controles y pesos de §11 (Σ = 58).

### 12.1 Qué se hizo por fase

| Fase | Cambio | Evidencia |
|---|---|---|
| 2 | CI real: Gitleaks (historial), OSV-Scanner (lockfile), Semgrep CE, CodeQL `security-extended`, lint, R8; actions fijadas por SHA; imágenes Docker fijadas por digest | CI run 47780413010 ✅ · CodeQL run 47780413205 ✅ (commit `3190658`) |
| 2 | R8 en release + `Log.d/v/i` eliminados + enums persistidos conservados | `dexdump`: 0 invocaciones `Log.d/v/i` de ENVER; en el teléfono, 0 líneas `D/I/V Enver*` |
| 3 | **H20 corregido**: moderación evadible con Unicode (ancho completo, alfanuméricos matemáticos, homoglifos cirílicos/griegos) → NFKC + tabla de homoglifos | `SecurityModeracionEvasionTest`: 3/5 fallaban antes, 5/5 después |
| 3 | Robustez de `JsonLite`: 20 000 entradas aleatorias con semillas fijas, casos malformados, 20 000 niveles de anidamiento, inyección de claves | `SecurityJsonRobustezTest` 4/4; sin defectos |
| 4 | 11 pruebas instrumentadas nuevas en el OPPO CPH2205 (Android 13): Keystore real, foto sin GPS/EXIF, deep links manipulados | 12/12 en el dispositivo (11 nuevas + 1 existente) |
| 4 | `KeystoreTokenStorage(context, fileName, keyAlias)`: parámetros con los valores de siempre por defecto, solo para que las pruebas no toquen la sesión real | Suite JVM 677/0; la app usa los valores por defecto |
| 4 | `release-build.yml` (solo `workflow_dispatch`): APK sin firmar + SBOM CycloneDX + SHA-256; **mapping.txt nunca se sube** (guardia que falla si aparece) | actionlint 0; Syft local: SBOM CycloneDX 1.6 con 166 componentes |
| 4 | `distributionSha256Sum` en el wrapper (suma oficial de `gradle-9.4.1-bin.zip`); `gradle-wrapper.jar` verificado = oficial de Gradle 9.1.0 | services.gradle.org; la CI descarga y verifica la suma |
| 4 | MobSF (local, Docker, solo 127.0.0.1) sobre los APK release y debug | §12.3 |

### 12.2 Pruebas en el dispositivo físico (OPPO CPH2205, Android 13, API 33)

| Prueba | Resultado |
|---|---|
| `adb devices` autorizado; la firma instalada coincide con la del keystore de depuración local | ✅ comprobado antes de instalar |
| `connectedDebugAndroidTest` (12 pruebas) sin desinstalar (`leaveApksInstalledAfterRun`) | ✅ 12/12; datos de la app conservados |
| Arranque debug / login con credenciales ficticias | ✅ sin cierres; 503 del Backend → «El servidor no está disponible…»; correo inválido → validación local |
| Navegación login → registro → atrás | ✅ |
| «¿Olvidaste tu contraseña?» | Sin acción **por diseño previo** (`AppNavHost.kt:69`, «futura pantalla»); no es regresión |
| **Release R8** (firmado con la clave de **depuración** local, nunca una de producción): arranque en frío 770 ms; `run-as` rechazado (no depurable) | ✅ |
| Release: login con credenciales ficticias → «Correo o contraseña incorrectos.» (HTTPS + deserialización de ProblemDetails tras R8) | ✅; 0 logs `D/I/V` de ENVER; ningún cierre |
| Permisos runtime = declarados (cámara, ubicación, notificaciones); los de instalación son de nivel normal (red, Wi‑Fi, WAKE_LOCK, c2dm) | ✅ |
| Restauración: build debug reinstalado con `-r`; datos intactos; APK del *test runner* desinstalado | ✅ |
| Pedidos, activación de repartidor, mapa con datos, notificaciones push, subida de foto | **No ejecutado**: Backend `/api/v1/*` intermitente (503 `temporarily_unavailable` / 401) y sin cuenta de pruebas; no se crearon cuentas en el dominio real |

Observación: el archivo de sesión real pasó de 943 a 281 bytes al abrir la app. **No lo causaron las pruebas** (usan archivo y alias propios): `SessionManager.sesionActual()` borra el token caducado (TTL 900 s) y conserva la identidad. Es el comportamiento esperado.

### 12.3 MobSF (triaje)

Puntuación del APK release sin firmar: **52/100**, 0 rastreadores. La puntuación penaliza aspectos del empaquetado y de bibliotecas. Atribución hecha con el APK debug, sin ofuscar:

| Hallazgo | Origen | Decisión |
|---|---|---|
| Sin certificado de firma (alto) | APK release sin firmar a propósito | Firma de producción fuera del repositorio (Play App Signing) |
| minSdk 24 (alto) | Decisión de producto | Subir minSdk excluye dispositivos; requiere decisión humana |
| allowBackup=true (aviso) | Manifest | Mitigado: sesión y repartidor excluidos (`SecurityBackupTest`). Ver H21 |
| Receptores exportados de Firebase/ProfileInstaller | Bibliotecas, protegidos por permisos de firma | Aceptado |
| Random inseguro, SHA-1, SQL crudo, archivo temporal, almacenamiento externo, «hardcoded» | **Bibliotecas** (0 en código de ENVER) | Fuera del control de la app; vigilado por OSV/Dependabot |
| «Secretos» (~200) | Símbolos C++ de MapLibre y alfabetos hexadecimales | Falsos positivos |
| Divulgación de IP | `127.0.0.1` en la validación de loopback de pruebas | Falso positivo |
| Portapapeles (`PagoScreen`, «Copiar CLABE») | Función del flujo de pago | Recomendado (no aplicado: cambia el comportamiento): `ClipDescription.EXTRA_IS_SENSITIVE` en API 33+ |
| Logging (`AuthGraphKt`) | `registroDiagnostico` | Solo en debug; eliminado en release (verificado) |

### 12.4 Hallazgos nuevos

| ID | Severidad | Estado |
|---|---|---|
| H20 | Baja-media | **Corregido** (Fase 3) |
| H21 | Baja | **Corregido** (§13.1): `enver_fcm_token` excluido del respaldo con autorización del propietario |

### 12.5 Decisiones documentadas sin aplicar

- **Pinning (control 11)**: no se activa. CloudFront rota certificados de ACM sin aviso y no hay pin de respaldo, procedimiento de recuperación ni fecha de caducidad acordados con Backend. Un pin a ciegas puede dejar sin conexión a todos los usuarios. Propuesta: `<pin-set expiration>` con la clave pública de la **CA intermedia** de Amazon + un pin de respaldo de otra CA raíz de Amazon, tras confirmar con Backend el dominio propio y la política de rotación. Requiere aceptación formal humana del riesgo actual.
- **FLAG_SECURE (control 21)**: no se aplica. Bloquear capturas en la CLABE y el pago cambia la experiencia (el usuario no podría compartir la captura del pago). Requiere decisión de producto.
- **Integridad/root (control 22)**: Play Integrity necesita validación en servidor (Backend); una comprobación solo local es evadible. Pendiente de Backend.

### 12.6 Medición final

| # | Control | Peso | Nivel | Puntos | Evidencia |
|---|---|---|---|---|---|
| 1 | Código y pruebas versionados | 3 | 4 | 3,00 | Commits `b9c355d`…; la CI se ejecuta sobre ellos |
| 2 | CI válida en PR | 3 | 4 | 3,00 | Run 47780413010 ✅ |
| 3 | Detección de secretos | 2 | 4 | 2,00 | Gitleaks en la CI (historial completo) |
| 4 | SAST | 3 | 4 | 3,00 | Semgrep + CodeQL en la CI |
| 5 | SCA real | 3 | 4 | 3,00 | OSV-Scanner en la CI; canario validado |
| 6 | Lint con umbral | 1 | 4 | 1,00 | `lintDebug` en la CI |
| 7 | Pruebas unitarias/integración | 2 | 4 | 2,00 | 677/0 en local; suite en la CI |
| 8 | Suite de seguridad | 2 | 4 | 2,00 | Paso dedicado en la CI |
| 9 | Token cifrado | 3 | 4 | 3,00 | Keystore real en el dispositivo (6 pruebas) |
| 10 | HTTPS + NSC | 3 | 4 | 3,00 | `SecurityBackupTest`/`SecurityRedTest` en la CI; HTTPS real en el teléfono |
| 11 | Pinning o riesgo aceptado formalmente | 2 | 2 | 1,00 | Evaluación §12.5; falta aceptación humana |
| 12 | Respaldos | 2 | 4 | 2,00 | `SecurityBackupTest` en la CI (ver nota) |
| 13 | R8 | 2 | 4 | 2,00 | `assembleRelease` en la CI + release en el teléfono |
| 14 | Logs | 2 | 4 | 2,00 | dexdump + logcat del release en el teléfono |
| 15 | Sesión | 3 | 4 | 3,00 | `SessionManagerTest`/`SecuritySesionTest` en la CI |
| 16 | Aislamiento (cliente) | 3 | 4 (E) | 3,00 | Pruebas en la CI; la autorización real depende de Backend |
| 17 | Entradas y moderación | 2 | 4 | 2,00 | H20 + pruebas en la CI |
| 18 | Imágenes | 2 | 3 (E) | 1,50 | Preparación verificada en el dispositivo; subida y recuperación dependen de Backend |
| 19 | Componentes exportados | 2 | 4 | 2,00 | `SecurityExportadosTest` en la CI + deep links en el dispositivo |
| 20 | Permisos | 2 | 3 | 1,50 | Estado verificado en el dispositivo; flujo de solicitud no automatizado |
| 21 | FLAG_SECURE | 1 | 0 | 0 | Decisión de producto pendiente |
| 22 | Integridad/root | 1 | 0 (E) | 0 | Pendiente de Backend |
| 23 | MobSF | 1 | 3 | 0,75 | Ejecutado en local, con triaje |
| 24 | UI instrumentada | 2 | 3 | 1,50 | Ejecutada en el dispositivo, pero solo 2 pruebas de UI: nivel 3 por cobertura insuficiente |
| 25 | Integridad del wrapper/actions | 1 | 4 | 1,00 | SHA de actions + `distributionSha256Sum` (verificado por la CI al descargar) |
| 26 | CD seguro | 1 | 2 | 0,50 | Workflow configurado; `workflow_dispatch` solo funciona desde `main`, sin ejecutar |
| 27 | Eliminación de cuenta | 2 | 4 | 2,00 | `SecurityEliminarCuentaTest` en la CI |
| 28 | Secretos fuera del repositorio | 2 | 4 | 2,00 | Gitleaks + `.gitignore` |
| | **Total** | **58** | | **52,75** | **90,9 %** |

**Inicial 27,25/58 = 47,0 % → final 52,75/58 = 90,9 %.** Margen estrecho sobre el 90 %: los controles 1-8, 17 y 25 valen el nivel 4 solo si la CI de los últimos commits termina en verde (comprobado en §12.7).

**Nota sobre el control 12.** En §11.3 se puntuó con nivel 2 («sin verificar en el dispositivo»), pero `SecurityBackupTest` ya verificaba las exclusiones y su ejecución en la CI corresponde al nivel 4 según la escala §11.2. No es una mejora de esta auditoría, sino la corrección de una infravaloración. Sin ella, el resultado sería 51,75/58 = 89,2 %.

Dependencias externas (E), fuera del porcentaje: autorización y aislamiento reales en el servidor, moderación de texto e imágenes en servidor, subida de fotos (503), push FCM, Play Integrity, pinning (requiere dominio y política de Backend), eliminación de cuenta en servidor.

### 12.7 Resultado de la CI sobre los commits finales

| Commit | Workflow | Resultado |
|---|---|---|
| `3190658` (Fase 2) | CI · CodeQL | ✅ success · ✅ success (runs 47780413010 / 47780413205) |
| `2291bc5` (Fases 3-4) | CI · CodeQL | ✅ success · ✅ success (runs 47786152482 / 47786152495) |

Con la CI en verde sobre `2291bc5` (incluidos H20, la suite de seguridad y la descarga de Gradle con `distributionSha256Sum`), se confirma la medición final de §12.6: **52,75/58 = 90,9 %**. PR #9 sin fusionar: la integración en `main` requiere revisión y aprobación humana.

## 13. Decisiones del propietario y cambios derivados (2026-12-07)

Decisiones recibidas por escrito el 2026-12-07. Solo se aplican los cambios autorizados (H21 y la CLABE). Lo demás queda documentado.

### 13.1 H21 — Token FCM excluido de los respaldos ✅ aplicado

- Cambio: `<exclude domain="sharedpref" path="enver_fcm_token.xml" />` en `backup_rules.xml` (1) y en `data_extraction_rules.xml` (`cloud-backup` y `device-transfer`). No se tocó nada más.
- Por qué: un token FCM restaurado en otro equipo sería un token obsoleto ligado al dispositivo original. Al no restaurarse, la app obtiene uno nuevo.
- El resto de los datos se sigue respaldando: `SecurityBackupTest` verifica que las exclusiones son **exactamente** `enver_session_secure`, `enver_rescuer_secure` y `enver_fcm_token`, y que no hay ningún `<include>`, que limitaría el respaldo. También comprueba que el nombre del archivo en `FcmTokenStore` sigue coincidiendo con la regla.
- No verificado en el dispositivo: ejecutar `bmgr` o `adb backup` exige cambiar el transporte de respaldo del teléfono o confirmar en pantalla. No se hizo para no alterar la configuración del teléfono.

### 13.2 CLABE copiada como dato sensible ✅ aplicado

- Cambio: `data/seguridad/PortapapelesSensible.kt` crea el `ClipData` y, solo en API ≥ 33, añade `ClipDescription.EXTRA_IS_SENSITIVE = true` a `description.extras`. En `PagoScreen.kt` se sustituyeron 4 líneas por la llamada al helper. El botón, el texto, la etiqueta («CLABE») y el aviso «copiado» no cambian.
- El «Concepto» **no** se marca: no es un dato bancario y la autorización era solo para la CLABE.
- Compatibilidad: `ClipDescription.setExtras` existe desde API 24 (= minSdk). La marca solo se añade en Android 13+, porque antes no existía. En versiones anteriores el comportamiento es idéntico al de antes.
- Efecto en Android 13+: el sistema oculta el contenido en la vista previa del portapapeles. **Pegar funciona igual.**
- Verificado en el OPPO (Android 13, API 33) con `PortapapelesDispositivoTest`: el texto y la etiqueta se conservan y la marca está presente. La prueba no escribe en el portapapeles del usuario.

### 13.3 Certificate pinning — NO activado; riesgo actual y plan con Backend

**Riesgo actual (bajo).** La app solo confía en las CA del sistema (`network_security_config`, sin CA de usuario) y prohíbe el tráfico en claro. Un atacante necesitaría un certificado mal emitido por una CA pública o un dispositivo rooteado con una CA instalada en el sistema. No hay pinning: si una CA pública fuera comprometida, la sesión (JWT de 15 minutos) podría interceptarse.

**Condiciones del propietario para activarlo** (todas obligatorias):

| # | Condición | Detalle / pregunta a Backend |
|---|---|---|
| 1 | Dominio propio | Hoy el host es `*.cloudfront.net`, compartido por todos los clientes de CloudFront. Se necesita un dominio de ENVER (p. ej. `api.<dominio>`) con un certificado propio en CloudFront |
| 2 | Pin principal | SPKI SHA-256 de la CA que emite el certificado del dominio (con ACM: CA intermedia de Amazon), no de la hoja, que ACM rota sin aviso |
| 3 | Pin de respaldo | Al menos uno de otra CA independiente (p. ej. otra raíz de Amazon Trust Services) o de una clave de reserva que Backend guarde fuera de línea |
| 4 | Rotación | Backend avisa cualquier cambio de CA o de clave con **al menos una versión de la app de antelación**. La app publica el pin nuevo antes de que el servidor lo use |
| 5 | Recuperación | `<pin-set expiration="…">` a 6-12 meses: al caducar, Android deja de exigir los pines (falla en abierto) y una app antigua no queda bloqueada para siempre. Además, mensaje claro de «actualiza la app» y despliegue gradual en Play |
| 6 | Verificación | Prueba instrumentada: conexión con el certificado real ✅ y con un proxy de interceptación ❌. Medición de fallos de pin (sin datos personales) durante el despliegue |

Hasta cumplir 1-6, el control 11 se queda en nivel 2.

### 13.4 FLAG_SECURE — NO aplicado; riesgo y alternativas

- **Decisión:** se preserva la captura de pantalla en el pago, porque sirve de comprobante.
- **Riesgo que se acepta:** la CLABE y el concepto pueden quedar en capturas, en la miniatura de «Recientes» y al alcance de apps con permiso de grabar la pantalla. El usuario ve su propia información de pago y la CLABE es la del repartidor, que se comparte a propósito para la transferencia.
- **Alternativas, todas sin aplicar y con necesidad de aprobación:**
  1. `Activity.setRecentsScreenshotEnabled(false)` (API 33+): oculta solo la miniatura de «Recientes». **No bloquea las capturas.** Es la de menor impacto.
  2. FLAG_SECURE solo en las pantallas donde el usuario **escribe** sus propios datos bancarios (alta del repartidor), no en la de pago.
  3. Mostrar la CLABE enmascarada con un botón «ver». Cambia el diseño, así que no se recomienda sin decisión de UX.

### 13.5 minSdk — sin cambios

- **minSdk 24 (Android 7.0) se mantiene.** Ninguna medida de seguridad actual lo exige: AES-GCM con AndroidKeyStore funciona desde API 23, `network_security_config` desde API 24 y `setExtras` del portapapeles desde API 24.
- El aviso de MobSF («instalable en versiones sin parches») es genérico.
- Subirlo solo se justificaría si una medida concreta lo exigiera (p. ej. Play Integrity con requisitos de nivel de API, o mitigaciones de API 26+), tras revisar en Play Console qué porcentaje de usuarios reales quedaría fuera.

### 13.6 Pendientes de Backend (no simulados; contratos HTTP sin cambios)

| Tema | Estado observado | Lo que se necesita de Backend |
|---|---|---|
| Intermitencia de la API | `/health` → 200, pero `/api/v1/*` alterna **503 `temporarily_unavailable`** y 401 (2026-12-07, ~08:35 UTC, `traceId` 82f25372fb0541dcdf3eaa9032da4f5b) | Causa raíz (¿base de datos? ¿dependencia?), SLA y página de estado; que `/health` refleje las dependencias |
| Subida de fotos | `PUT /media/{id}/upload` → 503 tras reservar con 201 | Causa con el `traceId`; límites reales de tamaño y tipo |
| FCM / push | Sin `google-services.json` ni endpoint para registrar el token; sin emisor | Endpoint de registro y borrado del token, emisor de notificaciones y proyecto Firebase |
| Moderación | Solo local (texto); imágenes sin moderar | Moderación autoritativa de texto e imágenes en el servidor y códigos de error en el contrato |
| Play Integrity | Sin verificación | Endpoint que valide el veredicto de integridad en el servidor (una comprobación solo local es evadible) |
| Cuenta de pruebas | No existe | Cuenta institucional de QA (solicitante + repartidor) en un entorno no productivo, para probar los flujos completos en el teléfono |
| Pinning | §13.3 | Dominio propio y política de rotación de certificados |

### 13.7 Medición

Sin cambio en el porcentaje: **52,75/58 = 90,9 %**.
- H21 y la CLABE refuerzan los controles 12 y 18, que ya estaban en su nivel.
- Las decisiones sobre pinning (11) y FLAG_SECURE (21) quedan formalizadas, pero no se suben de nivel porque no hay implementación ni evidencia nueva.

## 14. Cierre técnico autónomo (2026-12-07)

Alcance: la app Android y su seguridad del lado del cliente. Sin preguntas a Backend, sin merge, sin publicaciones.

### 14.1 Hallazgo nuevo H22 — inyección de códigos MMI/USSD en el marcador ✅ corregido (latente)

- **Causa:** `llamarConMarcador` exigía ≥ 8 dígitos, pero pasaba al marcador la cadena **original** con `Uri.parse("tel:$telefono")`. El teléfono del repartidor lo escribe otro usuario en su perfil. Un valor como `*21*666 12345678` pasaba la validación y precargaba un código MMI/USSD (p. ej. desvío de llamadas); `#` truncaba el resto como fragmento. `ACTION_DIAL` no marca solo: hace falta que la víctima pulse «llamar». Severidad: **baja-media si fuera alcanzable** (CWE-20 / CWE-74).
- **Alcance real hoy: latente.** La API actual no rellena `telefonoRepartidor` (solo lo hace `DemoPedidoRepository`), así que R8 elimina el marcador del APK release: en `dexdump` no hay `ACTION_DIAL`. Se corrige de forma preventiva para cuando el contrato incluya el teléfono.
- **Corrección mínima:** `numeroMarcable()` conserva solo un `+` inicial y los dígitos, y construye la URI con `Uri.fromParts("tel", …)`. La regla de ≥ 8 dígitos no cambia. Un número legítimo como «+52 771 123 4567» llega al marcador como `+527711234567`, el mismo número sin espacios.
- **Prueba:** `SecurityMarcadorTest` (3 pruebas). Comprueba números legítimos conservados, 7 cargas MMI/USSD neutralizadas y la regla de longitud intacta.

### 14.2 Revisión de clases de vulnerabilidad Android (sin hallazgos adicionales)

| Clase | Resultado |
|---|---|
| `PendingIntent` mutable / implícito | Ambos (`SolicitudNotifier`, `PushNotifier`) son **explícitos** a `MainActivity` e **inmutables** (`FLAG_IMMUTABLE`) |
| WebView / `addJavascriptInterface` | No hay WebView |
| Secretos / claves en código | No hay. Las URLs son todas HTTPS: CloudFront, OpenFreeMap (sin clave) y el aviso de privacidad |
| Redirecciones con `Authorization` | `instanceFollowRedirects = false` en los tres clientes HTTP |
| TLS personalizado (`TrustManager`, `HostnameVerifier`) | No hay; anclas de confianza solo del sistema |
| Logs `Log.w/e` en código propio | Ninguno; `Log.d` solo vía `registroDiagnostico` (eliminado en release) |
| Intents implícitos | Aviso de privacidad (URL constante, con selector) y marcador (H22, corregido) |
| Lectura de cuerpos HTTP sin límite (`readBytes`) | **Riesgo residual bajo:** una respuesta enorme podría agotar memoria. Requiere un servidor comprometido o MITM, que TLS ya mitiga. No se cambia para no arriesgar regresiones de red |
| Tapjacking | Residual bajo: Android 12+ bloquea toques a través de superposiciones no confiables. No se añade `filterTouchesWhenObscured`, que cambiaría el comportamiento |
| StrandHogg (`taskAffinity`) | Residual bajo en Android 7-10 (minSdk 24); corregido por el sistema en Android 11+ |

No se encontraron más vulnerabilidades demostrables en el alcance analizado. Esto **no** demuestra que no existan otras.

### 14.3 Pruebas de regresión en el dispositivo (OPPO CPH2205, Android 13)

`RegresionPantallasUiTest` (4 pruebas Compose, sin red ni cuentas):
- El login valida en local (correo inválido, contraseña vacía) y no navega.
- El registro muestra el paso 1 y el aviso de privacidad.
- El pago sin CLABE no ofrece «Copiar CLABE», pero sí «Copiar concepto».
- El pago con CLABE: copia, etiqueta «CLABE», marca sensible en API 33 y **restauración del portapapeles previo**.

Suite instrumentada completa: **17/17** con el teléfono bloqueado (bloqueo seguro; no se introdujeron credenciales). Datos de la app intactos; APK de pruebas desinstalado; pantalla apagada de nuevo.

La primera ejecución dio 2 fallos **de la prueba, no de la app**: había dos botones «Copiar». Se corrigió localizándolos por su descripción de accesibilidad («Copiar CLABE» / «Copiar concepto»), sin relajar aserciones.

### 14.4 Verificación del APK release (dexdump sobre los `classes*.dex` extraídos)

- 0 invocaciones `Log.d/v/i`. Hay 244 `Log.w/e`, todos de bibliotecas.
- Solo conservan su nombre las 3 clases que exige el Manifest: `EnverApp`, `MainActivity` y `EnverFirebaseMessagingService`.
- **La rama «Copiar CLABE» no existe en el release.** `ApiPedidoSolicitanteRepository.datosBancariosRepartidor()` devuelve `null` siempre, ya desde antes de esta auditoría (`b9c355d`): el contrato no incluye datos bancarios. R8 elimina la rama inalcanzable. Lo mismo ocurre con el marcador (H22). En release solo existe «Copiar concepto», que no se marca, como se decidió. Por eso la marca de la CLABE se verificó en debug: con `PortapapelesDispositivoTest` y la prueba Compose `pago_copia_la_clabe…` en el OPPO.
- MobSF sobre este release: 52/100, mismos hallazgos que en §12.3 y ninguno nuevo.

### 14.5 Workflow de release

`release-build.yml` solo se ejecuta con `workflow_dispatch`, y GitHub solo permite lanzarlo manualmente si el workflow existe en la rama por defecto (`main`). **Se ejecutará después de una futura integración autorizada del PR #9.** Mientras tanto, en esta rama se ejecutaron las comprobaciones equivalentes:
- `assembleRelease` con R8 (local y en cada CI).
- SBOM con Syft (CycloneDX 1.6, 166 componentes).
- Checksums.
- MobSF sobre el APK release.

### 14.6 Resultados finales (estado de la rama a 2026-12-07)

| Comprobación | Resultado |
|---|---|
| Pruebas unitarias (JVM) | **682 ejecutadas · 682 aprobadas · 0 fallidas · 0 bloqueadas** (83 clases) |
| — de ellas, suite de seguridad (`app/src/test/.../security`) | 83 en 14 clases, 0 fallos |
| Pruebas instrumentadas (OPPO CPH2205, Android 13) | **17 ejecutadas · 17 aprobadas · 0 fallidas** (11 de seguridad, 5 de UI/regresión, 1 de contexto) |
| `assembleDebug` / `assembleRelease` (R8) | ✅ / ✅ |
| `lintDebug` | 0 errores · 56 avisos · 2 sugerencias (ninguno en archivos cambiados) |
| Semgrep CE 1.140.0 (parámetros de CI) | 0 hallazgos (88 reglas, 165 archivos) |
| CodeQL `security-extended` (GitHub) | 0 alertas abiertas, descartadas o corregidas; 120 reglas por análisis |
| Gitleaks 8.30.1 (historial y árbol) | 0 secretos |
| OSV-Scanner 2.3.0 | 165 paquetes, 0 vulnerabilidades |
| actionlint 1.7.7 (3 workflows) | 0 errores |
| MobSF (release) | 52/100; sin hallazgos atribuibles a ENVER (§12.3) |

**Medición:** sin cambios de nivel en ningún control → **52,75/58 = 90,9 %**, con la misma tabla de §12.6.
- H22 refuerza el control 17, que ya estaba en el nivel 4.
- Las 4 pruebas nuevas de UI no suben el control 24 al nivel 4: los flujos de pedidos siguen sin cobertura en el dispositivo por falta de cuenta y por el Backend intermitente.
