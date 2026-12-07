# ENVER — Causa raíz del alta de repartidor que no se activa

**Fecha:** 2026-12-05 · **Rama:** `feat/rescuer-profile-flow` (HEAD `6767222`) · **Tipo:** solo auditoría.

**No se hizo:** cambios de código, recursos o configuración; Gradle; APK nuevo o instalación; peticiones a DEV; cuentas; operaciones de escritura en Git. Se inspeccionaron el árbol local, los XML de resultados ya existentes y el APK ya generado (`aapt2 dump resources`). `adb devices` no mostró ningún dispositivo.

Prefijos: `M/` = `app/src/main/java/com/uttt.enverdelivery/app/` · `T/` = `app/src/test/java/com/uttt.enverdelivery/app/` · `C2` = `DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md`.

---

## 1. Resumen ejecutivo

- **Causa demostrada del mensaje:** la app no tiene texto ni versión de reglas. `app/src/main/res/values/rescuer_rules.xml:11-12` define ambas cadenas **vacías**, y el APK local (SHA-256 `A8A7FDCDE6F1…`, 2026-12-05 13:37) las contiene vacías. Sin ese par, pulsar cualquiera de los dos botones finales devuelve el aviso **sin enviar nada**.
- **No es un fallo de la API en ese momento:** al pulsar no hay ninguna petición.
- **Las 551 pruebas aprobadas no lo contradicen:** las que envían el alta inyectan un par sintético. Ninguna comprueba que el APK lleve reglas configuradas. La fase anterior ya declaró que ese APK no podía inscribir.
- **Puede haber una segunda barrera en el servidor:** el 2026-12-04, otro APK obtuvo tres `503` en el `POST` de alta. Causa sin determinar. Con la app actual no puede saberse si persiste, porque no llega a enviar.
- **Qué falta:** la versión exacta que acepta el backend DEV, su texto aprobado y la confirmación de que el alta está habilitada (`RescuerEnrollment.Enabled`). No están en el repositorio ni hay endpoint que los entregue.
- **Cambio mínimo propuesto:** rellenar esos dos recursos solo para la variante `debug` con los valores que entregue el responsable. Sin cambios de Kotlin ni de pantallas.

---

## 2. Estado del árbol

- `git status --short --untracked-files=all`: 244 entradas, idéntico al cierre de la fase anterior. 39 archivos seguidos modificados (+3847/−733) más los sin seguimiento. Sin stash.
- Todo el código de repartidor está **sin seguimiento**: no hay historial Git que permita reconstruir versiones anteriores. Una búsqueda de `rulesVersion` y `academic-v1` en las referencias confirmadas no devolvió archivos.
- Después del informe de implementación solo cambió `Memoria.md`.

---

## 3. Recorrido desde la interfaz hasta el servidor

| # | Paso | Código | Qué ocurre |
|---|---|---|---|
| 0 | Construcción | `M/ui/components/navigation/MainScaffold.kt:104-106, 289-295`; `M/data/AuthGraph.kt:147-160` | `reglasAlta()` lee los dos recursos; `ReglasAlta.desde` (`M/data/rescuer/ReglasAlta.kt:15-19`) devuelve `null` si están vacíos |
| 1 | Entrada | `M/ui/screens/rescuer/RescuerFlowHost.kt:283-286, 157` | `GET rescuer-status` |
| 2 | Abrir reglas | `RescuerFlowHost.kt:246-254, 298-299` | Solo con `elegibilidad == false`, es decir, tras un `200` con `rescuerEnabled:false` |
| 3 | Reglas visibles | `M/ui/screens/rescuer/RescuerRulesScreen.kt:175-205` | Sin par configurado: tres tarjetas fijas escritas en la app |
| 4 | Casilla | `RescuerRulesScreen.kt:213-227`; `RescuerFlowHost.kt:313-314` | Estado en memoria `reglasMarcadas`; no hay red |
| 5 | «Comenzar» | `RescuerRulesScreen.kt:233-248`; `RescuerFlowHost.kt:306-309, 46-47` | Habilitado solo si está marcada; pasa al paso 2; no hay red |
| 6 | «Completar tu perfil…» | `RescuerBankScreen.kt:280-286` | Valida titular y cuenta; si son válidos llama `onCompletar`. Con campos vacíos o inválidos solo marca errores de campo |
| 7 | «Omitir por ahora» | `RescuerBankScreen.kt:303-304` | Llama `onOmitir` |
| 8 | Finalización común | `RescuerFlowHost.kt:319-331, 334-335` | Ambos botones llaman `completar(...)` |
| 9 | **Bloqueo actual** | `RescuerFlowHost.kt:325-330, 49-54, 79` | `reglas == null` → `autorizar == null` → `InscripcionNoDisponible`. **Termina aquí** |
| 10 | Envío (solo con par) | `RescuerFlowHost.kt:145-163, 43-44` | `ejecutar(true, bancos)`: `verificar()` y, si es `NoHabilitado`, `inscribir()` en `Dispatchers.IO` |
| 11 | Alta | `M/data/rescuer/AltaRescatista.kt:95-139` | `GET users/me` (`:104`), teléfono E.164 (`:112-115, 212`), `POST` (`:123`) |
| 12 | Serialización | `M/data/remote/UsersApi.kt:112-116` | Ruta y cuerpo del §5 |
| 13 | Transporte | `M/data/remote/EnverHttp.kt:123-129, 204-237` | `HttpURLConnection`, base `EnverApiV1.kt:116`, sin interceptores ni redirecciones |
| 14 | Confirmación | `AltaRescatista.kt:141-167`; `UsersApi.kt:121-136` | `GET rescuer-status`; solo un `200` con booleano estricto |
| 15 | Estado e interfaz | `RescuerFlowHost.kt:193-234` | `Habilitado` → `activado=true`, guardado local y Bienvenida/HOME |

### Respuestas directas

1. **Condición exacta del mensaje:** casilla marcada **y** `reglas == null` (`RescuerFlowHost.kt:51`). Es el único origen del texto en `app/src/main` (`:79`).
2. **Momento:** antes de cualquier petición. Las únicas llamadas previas son lecturas de estado.
3. **¿Ejecuta el `POST`?** No, con la configuración actual. La línea 330 asigna el bloqueo y no llama `ejecutar`; `inscribir()` solo se invoca desde la línea 162.
4. **¿Los dos botones terminan en la misma función?** Sí, `completar`. «Completar» exige además campos bancarios válidos.
5. **¿Se envía `acceptedRules=true`?** Hoy no se envía nada. Con par configurado va como literal `true` (`UsersApi.kt:115`), tras exigir consentimiento (`AltaRescatista.kt:73-81, 101, 118`).
6. **¿`rulesVersion`?** Hoy no. Su único origen es el recurso `enver_rescuer_rules_version` → `AuthGraph.kt:147-150` → `par.version` (`AltaRescatista.kt:123`).
7. **Datos bancarios:** no se envían a ningún endpoint. Tras una confirmación se guardan cifrados en el teléfono (`RescuerFlowHost.kt:199-204, 233`). C2:43-46 define `rescuer-payment-details`, no integrado.
8. **Teléfono:** requerido por el contrato para un alta nueva. La app lee `phone` de `GET users/me` y exige `\+[1-9][0-9]{1,14}`. Hoy **no llega a comprobarlo**. La edición solo se da por guardada si un `200` devuelve el mismo valor (`M/data/rescuer/TelefonoPerfil.kt`). El `PATCH` nunca se ha demostrado desde Android.
9. **Respuestas del `POST`:** ver §5.
10. **Confirmación:** `GET rescuer-status`. La bienvenida solo aparece tras `Habilitado`. Salvedad: quien conserve la marca local `activado` puede ver HOME aunque el servidor no confirme (`RescuerFlowHost.kt:169, 226, 268`), con elegibilidad indicada como deshabilitada o desconocida y guardia apagada (`RescuerHomeScreen.kt:119-120, 381`).
11. **¿Segunda condición local tras activarse en servidor?** No se encontró ninguna que impida entrar:
    - Si el servidor ya responde `true`, al abrir se va directo a HOME sin pasar por las reglas (`RescuerFlowHost.kt:195-207, 56-57`).
    - `activeRole` es preferencia: `UsersApi.activarRol` no tiene llamadores en la interfaz y no participa en el flujo.
    - `requiereNuevasReglas()` no tiene llamadores.
    - La clave local de cuenta (`RescuerAccountKey.from`) solo condiciona que la marca se **persista** (`:232-233`).
    - La guardia y `accept` exigen confirmación del servidor; es la autorización real, no un bloqueo extra.

**Inferencia útil:** como la persona llega a las reglas, el `GET rescuer-status` de esa cuenta respondió `200 false` en ese momento (paso 2), siempre que el teléfono ejecute este flujo. Según C2, `false` no distingue falta de alta de función apagada.

---

## 4. Condición exacta del mensaje actual

```
reglasMarcadas == true
Y reglas == null
      ⇐ ReglasAlta.desde("", "") == null
      ⇐ res/values/rescuer_rules.xml con ambas cadenas vacías
→ Resultado.InscripcionNoDisponible
→ «La inscripción aún no está disponible. Tu perfil no se activó.»
→ Logcat: EnverAlta «alta fase=local bloqueo=reglas_no_configuradas envio=no»
```

La línea de Logcat solo existe en APK construidos desde la fase 2. El árbol anterior producía el mismo texto por otra vía (no existía proveedor del par) y sin registro. **No se sabe qué APK tiene hoy el teléfono.**

---

## 5. Contrato, cuerpo y respuestas

`POST https://d3htt8nzgp6ksn.cloudfront.net/api/v1/users/me/rescuer-enrollment`
Cabeceras: `Authorization: Bearer …`, `Content-Type: application/json; charset=utf-8`, `Accept: application/json`.
Cuerpo: `{"acceptedRules":true,"rulesVersion":"<versión>"}`

Verificado contra C2 (§Incorporarse como rescatista, líneas ~1209-1265): ruta, método, Bearer, los dos campos, formato de versión, éxito `200`, requisitos (cuenta activa, correo institucional, teléfono, versión autorizada), flag apagado → `503` en el alta y `false` en el estado. No se encontró discrepancia entre este contrato y la serialización actual.

| Respuesta al `POST` | Comportamiento actual (`AltaRescatista.kt:125-139`) |
|---|---|
| 200 | No basta: se concilia con `GET`. `true` → activado; `false` → «Tu cuenta todavía no está habilitada…»; ilegible → estado desconocido |
| 400 | «Revisa los datos e inténtalo de nuevo.»; sin reintento |
| 401 | Cierra la sesión vigente → Login |
| 403 | «Tu cuenta no está habilitada para esta acción.»; conserva sesión |
| 409 `rescuer_phone_required` | Pide teléfono y ofrece editarlo |
| 409 `rescuer_rules_version_conflict` | Bloquea esa versión durante la sesión del flujo |
| 429 | Espera `Retry-After` (5 s si falta, `ProblemasHttp.kt:241`); sin escritura automática |
| 500 / 503 / sin respuesta / 201 | Resultado incierto: espera, un `GET` diferido y nunca otro `POST`. Con `503` y `false`: «El servicio no está disponible en este momento.» |

### Origen de las reglas

| Pregunta | Resultado |
|---|---|
| ¿Texto/versión en otro módulo, archivo o configuración? | No. `local.properties` y `gradle.properties` no tienen claves relacionadas (solo se contaron coincidencias); `app/src/debug` y `app/src/release` no tienen recursos |
| ¿Endpoint de reglas, versión o configuración? | No. C2:55 y C2:1212: «No hay catálogo de reglas» |
| ¿Algún campo de perfil o estado la entrega? | No: `RescuerStatus` es `rescuerEnabled` y `rescuerLevel` |
| ¿`academic-v1` es válida en DEV? | **No demostrado.** C2:1212: «ejemplo del checkout, no un valor DEV garantizado»; C2:1260: «Obtén la versión autorizada de producto; no pruebes valores» |
| ¿El backend puede habilitar el alta en DEV? | Existe el flag `RescuerEnrollment.Enabled`; su valor es desconocido (`READY_WITH_CONDITION`) |
| ¿Cómo debe obtenerse? | Handoff 2.0, §Incorporarse: «confirma flag y reglas autorizadas **fuera de API**» |
| ¿Coincide el texto visible con el esperado? | No se puede saber: el backend no publica texto |

Discrepancias locales a resolver con Producto:

- La casilla (`RescuerReglas.TEXTO_ACEPTACION`) habla de «amonestaciones y suspensión», que las tres tarjetas no describen.
- Al configurar un texto, este sustituye las tarjetas, pero la etiqueta de la casilla se mantiene.
- La vista de solo lectura muestra «Versión de reglas: 1», una constante local sin relación con `rulesVersion` (`RescuerRulesScreen.kt:265`).

**¿El bloqueo preventivo impide indebidamente el funcionamiento?** No es indebido: sin versión no puede formarse una petición válida. Quitarlo obligaría a inventar el valor o a registrar la aceptación de un texto no aprobado. Lo que impide funcionar es la ausencia del dato.

---

## 6. Los tres 503 anteriores

Fuente: `docs/INTEGRACION_BACKEND_AUDIT.md` §12 (E1, E2) y «Reporte para Backend/Infra».

| Dato | Estado |
|---|---|
| Fecha y equipo | 2026-12-04, Oppo CPH2205, app 1.0/1; zona horaria sin confirmar |
| Secuencia | `GET rescuer-status` 200 (14:34:25.611); tres pares `GET users/me` 200 → `POST rescuer-enrollment` **503** (14:34:29.692, 14:34:33.021, 14:36:09.845) |
| Endpoint | Conocido por el registro |
| Cuerpo, cabeceras, `code`, respuesta | **No conservados** |
| Correlación / `traceId` | **No hay** |
| Logs del backend | **No hay en el repositorio** |
| APK | Prefijo `351ce365`, distinto del local de entonces (`0a4f2874`) y de los posteriores documentados |
| ¿Versión de la app actual? | **No.** El árbol anterior a la fase 2 no podía emitir ese `POST`, y el actual no puede sin par. La auditoría de entonces describe un código que enviaba `academic-v1`, pero **no está demostrado** qué envió ese APK |
| ¿Infraestructura, flag, dependencia o negocio? | **Sin determinar** |

Lo que el contrato permite razonar (inferencia, no prueba):

- Las lecturas respondieron 200 segundos antes: no era una caída total en ese instante.
- Flag apagado → `503` y es coherente con un estado `false`; el cuerpo de ese estado no se conservó.
- Una versión incorrecta está documentada como `409`, no como `503`. No se conoce el orden de las comprobaciones, así que no se descarta que la versión nunca llegara a evaluarse.

---

## 7. Hipótesis

| | Hipótesis | A favor | En contra | Certeza | Prueba mínima |
|---|---|---|---|---|---|
| A | El cliente bloquea por falta de `rulesVersion` y texto | Código (§4); recursos vacíos en fuente y APK local; el mensaje coincide literalmente | Falta identificar el APK del teléfono | **Demostrada** para el árbol y APK locales; alta para el teléfono | Hash del APK instalado y Logcat `EnverAlta` al pulsar «Omitir por ahora» (ver advertencia en §11) |
| B | URL, cuerpo o cabeceras mal construidos | `PATCH` sin demostrar en Android | Serialización coincide con C2; pruebas de loopback con el cliente de producción | Baja para el `POST` | Alta autorizada con cuenta de prueba observando el código HTTP |
| C | Petición válida rechazada por el backend | Tres `503` históricos; flag DEV sin confirmar | Otro APK, cuerpo desconocido; las lecturas funcionaban | **Sin determinar**; riesgo real | Backend confirma flag y versión en `api-a` y `api-b` y revisa las tres ventanas |
| D | Respuesta correcta mal interpretada | El analizador es estricto: un cuerpo distinto del contrato quedaría «desconocido» | `200`+`true` cubierto en loopback; nunca se ha observado un `200` real | Baja | E2E autorizado: `POST` 200 y `GET` posterior |
| E | Servidor habilita pero la app bloquea | La marca local puede divergir | Con `true` se salta las reglas y va a HOME; la persona sigue viendo las reglas | **Descartada para el síntoma actual** | Observar `GET rescuer-status` al abrir |
| F | Varias causas | A demostrada y C posible en serie | C no demostrada hoy | A ahora; C aún por comprobar | Resolver A y repetir una vez |

---

## 8. Cobertura y brechas

Recuentos de los XML de la ejecución anterior (551 pruebas, 60 suites, 0 fallos). No se reejecutó nada.

| Categoría | Probado | Solo simulado | Sin probar |
|---|---|---|---|
| Unitarias | Consentimiento, condición de bloqueo (`prepararFinalizacionAlta(true, null)`), `ReglasAlta`, conservación del consentimiento, esperas (`AltaRescatistaTest` 24, `RescuerEstadoTest` 10, `RescuerAislamientoCuentaTest` 12) | Par de reglas siempre sintético | **Que los recursos empaquetados formen un par válido** |
| Integración HTTP | Secuencia `GET→GET→POST→GET`, cuerpo y errores en loopback (`AltaRescatistaTest`); transporte (`EnverHttpWireTest` 28); contrato (`UsersApiContractTest` 22); `ProblemasHttpTest` 19 | Teléfono y lectura de Perfil con transporte doble (`PerfilRecuperacionTest` 10) | `PATCH` real en Android; TLS y CDN; **cualquier cosa contra DEV** |
| Instrumentadas / UI | Nada del alta. El único XML (`SM-S926B`, 2026-12-02) es `ExampleInstrumentedTest.useAppContext` | — | Casilla, «Comenzar», ambos botones, navegación, diálogo de teléfono, reapertura |
| Seguridad (JVM) | Registros, sesión, red, almacenamiento y copias (`security/*`); sin éxito falso en la lógica | Respuestas del servidor | Autorización real del backend; datos en dispositivo |

Una prueba con dobles o servidor local no acredita la configuración de DEV.

---

## 9. Solución mínima recomendada

**Requisito previo:** recibir los datos del §11. Sin ellos no hay solución de cliente legítima.

1. Crear `app/src/debug/res/values/rescuer_rules.xml` con las dos cadenas entregadas. La variante `debug` sobrescribe a `main`; `release` queda vacía. Sin cambios de Kotlin, Gradle ni pantallas.
   - Escribir los saltos de línea como `\n` y escapar comillas y apóstrofos: Android altera el espaciado de los recursos.
2. Comprobar el par dentro del APK (`aapt2 dump resources`) antes de instalar.
3. Hacer **una** alta autorizada con cuenta de prueba, capturando `EnverAlta` y `EnverUsers`.
4. Según el resultado: `200`+`true` → resuelto en DEV; `503` → Backend (barrera C); `409` versión → corregir el valor entregado; `409` teléfono → validar el perfil y el `PATCH`.

**Si la versión de DEV resulta ser `academic-v1`**, es válida solo porque el responsable la confirme para ese entorno, junto con su texto. Probar valores por cuenta propia está desaconsejado por el contrato y registraría una aceptación sin texto aprobado.

**A medio plazo:** un endpoint que entregue texto y versión evitaría publicar un APK en cada cambio. No existe; es trabajo y decisión de Backend/Producto.

**Descartado:** forzar `rescuerEnabled`, simular `200`, omitir la lectura posterior o relajar validaciones.

---

## 10. Archivos a tocar en la siguiente fase

| Archivo / función | Cambio | Cuándo |
|---|---|---|
| `app/src/debug/res/values/rescuer_rules.xml` (nuevo) | Par autorizado de DEV | Al recibir los datos |
| `app/src/main/res/values/rescuer_rules.xml` | Par de producción | Solo con aprobación para `release` |
| `T/` prueba nueva (opcional) | Fallar si un archivo de reglas tiene solo una de las dos cadenas o una versión inválida | Junto al punto 1 |
| `RescuerRulesScreen.kt` / `RescuerModels.kt` | Alinear etiqueta de casilla y versión mostrada | Solo si Producto lo pide; cambio visible |
| `EnverHttp.kt` | Corregir `PATCH` | Solo si falla en dispositivo |

---

## 11. Dependencias externas

| Responsable | Debe entregar o hacer |
|---|---|
| Backend | Versión exacta que acepta DEV; valor de `RescuerEnrollment.Enabled` y versión efectiva en `api-a` y `api-b` |
| Producto | Texto canónico de esa versión y coherencia con la casilla; aprobar la entrega por recurso (D2) |
| Backend/Infra | Emisor, `code` y causa de los tres `503`; canal de correlación (D4) |
| Backend/QA | Cuenta de prueba institucional activa, con teléfono E.164 y sin alta revocada |
| Propietario | Texto exacto en pantalla y SHA-256 del APK instalado; autorización para escribir en DEV |

Mensaje listo para Backend:

> Para habilitar el alta de repartidor en DEV necesitamos: (1) el valor exacto de `rulesVersion` que acepta cada instancia; (2) si `RescuerEnrollment.Enabled` está activo; (3) una cuenta de prueba habilitable. Además, revisar tres `POST /api/v1/users/me/rescuer-enrollment` con 503 del 2026-12-04 hacia las 14:34–14:36 (hora del dispositivo).

---

## 12. Plan de verificación

1. **Unitarias:** `.\gradlew.bat :app:testDebugUnitTest --max-workers=2`, más la prueba de coherencia del §10.
2. **Integración:** loopback con el cliente de producción (ya existe); añadir el par leído del recurso.
3. **Instrumentadas/UI** (no existen): casilla desmarcada no avanza; ambos botones; aviso sin par; navegación con servidor doble; diálogo de teléfono. `.\gradlew.bat :app:connectedDebugAndroidTest` con dispositivo.
4. **Seguridad:** suite `security/`; revisión de que el diff no introduce secretos; Logcat sin identidad, tokens ni banco; sin activación sin `GET true`.
5. **Manual, primer paso sin escrituras:** conectar el teléfono, obtener la ruta con `adb shell pm path com.uttt.enverdelivery.app`, copiar el APK y calcular su SHA-256.
   - **Advertencia:** si el hash no es de la fase 2, no pulsar los botones finales todavía. El APK `351ce365` sí enviaba el `POST`.
   - Con el APK `A8A7FDCDE6F1`, ejecutar `adb logcat -s EnverAlta EnverUsers` y pulsar «Omitir por ahora»: se espera la línea de bloqueo local y ningún `op=POST`.
6. **Manual en los dos teléfonos** (tras el §9, mismo APK identificado, con autorización):
   - Oppo: alta de la cuenta de prueba, `POST` 200, `GET` `true`, cierre y reapertura.
   - Samsung: pedido de otra cuenta; el Oppo activa guardia y lo acepta.
   - Regresión: cancelación del solicitante sin cambios; sesión expirada lleva a Login; teléfono editado y releído.

---

## 13. Hechos, inferencias y pendientes

**Demostrado**

- El mensaje es local y no hay `POST` con la configuración actual.
- Recursos vacíos en la fuente y en el APK local.
- No hay en el repositorio versión autorizada ni endpoint que la entregue.
- Ambos botones usan la misma finalización.
- Tres `503` registrados el 2026-12-04 desde un APK distinto.

**Inferido**

- El teléfono ejecuta un APK de alguno de los árboles que producen este texto.
- El estado del servidor para esa cuenta es `200 false` cuando se ven las reglas.
- Un `503` por flag apagado es compatible con lo observado; no está probado.

**Sin resolver**

- Hash del APK instalado hoy.
- Versión y texto autorizados.
- Estado del flag y causa de los `503`.
- Si el teléfono de la cuenta cumple el requisito.
- `PATCH` y cualquier `200` de alta reales desde Android.
