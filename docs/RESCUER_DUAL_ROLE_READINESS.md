# ENVER — Alta de repartidor con doble rol: estado y preparación para DEV

**Fecha:** 2026-12-05 · **Rama:** `feat/rescuer-profile-flow` · Sin peticiones a DEV o producción, instalaciones, commits, push ni PR.
**Estado: el alta NO está validada de extremo a extremo** y sigue bloqueada porque `enver_rescuer_rules_version` está vacía.

Prefijo: `M/` = `app/src/main/java/com/uttt.enverdelivery/app/`.

## 1. Doble rol

| Aspecto | Demostrado en Android | Falta confirmar en backend |
|---|---|---|
| Rol normal | No es un campo local: toda sesión autenticada opera como solicitante (`M/data/session/Session.kt`) | Que una cuenta habilitada conserve crear, listar, cancelar y confirmar pedidos |
| Rol repartidor | `rescuerEnabled` leído de `rescuer-status` (`M/data/rescuer/AltaRescatista.kt`); marca local `activado` por cuenta (`EstadoPerfilRepartidor`) | Que el alta cree un permiso adicional |
| Coexistencia | La marca es adicional; `home`, `createorder`, `pedido` y `pedidos` no la leen (`ReglasCoherenciaTest`) | Idem |
| ¿El alta reemplaza el rol? | Solo envía `acceptedRules` y `rulesVersion`; nadie llama a `activarRol` (`M/data/remote/UsersApi.kt:84`) | El contrato no dice expresamente que `activeRole` quede igual |
| Sesión tras el éxito | Mismo token; no hay relogin ni cambio de identidad (`AltaRescatistaTest`) | Que el permiso aplique al JWT vigente |
| Volver al modo normal | `RescuerHomeScreen.kt` «Necesito algo» → `MainScaffold.kt:290`; barra inferior disponible en ambos modos | — |
| Entrar como repartidor | «Quiero repartir» (`HomeScreen.kt:229-230`) → `MainScaffold.kt:280` | — |
| Persistencia del modo | `ModoInicio` en memoria (`MainScaffold.kt:72, 91`): al reabrir se empieza como solicitante | — |

Respaldo documental, no verificado en DEV (`backend-api-contract.md` 2.0): `active-role` es preferencia y no concede permisos (§Seleccionar modo, ~1104-1107); el JWT no lleva roles (línea 63); crear pedido exige «Cuenta activa» (~551); aceptar exige rescatista elegible distinto del solicitante (~774).

Textos que pueden sugerir sustitución de rol (sin cambios; decisión de Producto): bienvenida «Rol Inicial: Repartidor» (`RescuerWelcomeScreen.kt` ~192-200) y la etiqueta fija «Modo Solicitante» de Perfil (`PerfilScreen.kt` ~410).

## 2. Activación, errores y 503

- Único punto que escribe `activado = true`: `estadoTrasAltaConfirmada` (`RescuerFlowHost.kt`), llamado solo con `Habilitado`, que exige un `GET rescuer-status` `200` con booleano `true`.
- `POST` 200, 201, 5xx o sin respuesta: no basta. Espera (`Retry-After` o 5 s), un `GET` diferido y ningún `POST` automático. `GET` fallido → estado desconocido y «Verificar elegibilidad».
- `POST` 400/401/403/409/429: no activa ni registra aceptación. 401 lleva a Login.
- Repetir tras un 503 requiere otra pulsación; según el contrato, repetir el alta habilitada con la misma versión puede devolver 200.
- Si la app se cierra durante la conciliación, al volver solo se consulta el estado; la aceptación local de ese envío se pierde.
- Tres `503` del 2026-12-04 (~14:34-14:36, hora del dispositivo): **causa no confirmada**. No se conservan cuerpo, `code` ni `traceId`; procedían de otro APK (`351ce365`).

Salvedades conocidas:

- Marcas `activado` creadas por versiones anteriores siguen abriendo HOME sin confirmación; la guardia y `accept` exigen `true` del servidor. Análisis completo en §8.1.
- `UsersApi.inscribirRescatista` era un envío heredado sin llamadores. **Retirado** en el cierre (§8.2).

## 3. Cambios de esta tarea

| Archivo | Cambio |
|---|---|
| `M/ui/screens/perfil/PerfilScreen.kt` | Diálogo de reglas: «Versión vigente del catálogo: 1. Si cambia, volverás a aceptar al entrar al flujo.» → «La versión aceptada es un registro de este dispositivo, no una constancia del servidor.» Mismo elemento y estilo |
| `M/data/rescuer/AltaRescatista.kt` | El registro de aceptación no se entrega si la sesión ya no es la que envió |
| `M/data/rescuer/RescuerModels.kt` | Solo comentario |
| `AltaRescatistaTest.kt`, `ReglasCoherenciaTest.kt` | Tres pruebas nuevas |
| `Memoria.md`, `specs/FT-13-backend-20/tasks.md`, este informe | Registro |

## 4. Verificación

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --max-workers=2` → BUILD SUCCESSFUL (5m 28s).

- **Ejecutado:** 563 pruebas JVM / 61 suites / 0 fallos / 0 omitidas; incluye cancelación (`CancelacionRepartidorTest` 7, `LogicaCancelacionTest` 4). Lint: 0 errores, 54 advertencias.
- **Solo compilado:** `ReglasRepartidorUiTest`.
- **Pendiente:** `.\gradlew.bat :app:connectedDebugAndroidTest`; integración con DEV; comparación visual; dos teléfonos.
- APK local `6F44AEA23B8F`, versión vacía; no instalado.

## 5. Bloqueos

**Backend**

1. Valor exacto y autorizado de `rulesVersion` para DEV.
2. Estado efectivo de `RescuerEnrollment.Enabled` en cada instancia.
3. Los tres `503` del 2026-12-04: zona horaria confirmada, componente que respondió, `code` y causa.
4. Requisitos de la cuenta de prueba (activa, institucional, teléfono; ¿verificado?; sin alta revocada).
5. Que el alta añade el permiso sin quitar capacidades de solicitante ni cambiar `activeRole`.
6. Recuperación esperada si la respuesta del `POST` es ambigua (¿cuánto esperar, es seguro repetir?).
7. Entorno del único origen que usa la app: `debug` y `release` comparten la misma URL (`AuthApi.AUTH_BASE_URL`), la misma que el contrato llama «Origen público oficial».
8. Qué significa `rescuerEnabled=false` para quien ya tiene una entrega asignada (revocación frente a flag apagado) y si puede terminarla o cancelarla.

**Producto**

1. Aprobar las tres tarjetas y el texto completo de consentimiento, incluido «calidad, amonestaciones y suspensión», no desarrollados en las tarjetas.
2. Confirmar que la versión de Backend corresponde exactamente a ese texto.
3. Aprobar la nueva frase del diálogo de Perfil.
4. Decidir sobre las etiquetas de rol (§8.4).
5. Decidir si HOME debe cerrarse con elegibilidad `false` (§8.1).

## 6. Mensaje para ambos equipos

> **ENVER · Alta de repartidor en DEV: necesitamos confirmaciones antes de habilitarla**
>
> La app tiene el flujo implementado y probado solo en local. No envía el alta porque no tenemos la versión de reglas.
>
> **Backend**
> 1. Valor exacto de `rulesVersion` que acepta DEV (evidencia: configuración efectiva en cada instancia).
> 2. ¿`RescuerEnrollment.Enabled` está activo en todas las instancias?
> 3. Diagnóstico de tres `POST /api/v1/users/me/rescuer-enrollment` con 503 el 2026-12-04, ~14:34–14:36 hora del dispositivo (zona por confirmar): componente que respondió, `code` y causa.
> 4. Requisitos de la cuenta de prueba (¿teléfono verificado?, alta no revocada) y una cuenta autorizada, por canal seguro.
> 5. Confirmar que el alta añade el permiso de repartidor sin cambiar `activeRole` ni quitar funciones de solicitante.
> 6. Si el `POST` queda sin respuesta clara o devuelve 503: ¿cómo debemos recuperarnos y cuándo es seguro repetirlo?
> 7. La app usa una sola URL en depuración y publicación: ¿es DEV o producción?
> 8. Si `rescuerEnabled` es `false` (revocación o flag apagado), ¿puede esa persona terminar o cancelar una entrega ya asignada?
>
> **Producto**
> 1. ¿Aprueban como texto oficial «Entrega responsable», «Mantén actualizado el pedido» y «Cancela responsablemente», con sus descripciones actuales, y la casilla «Acepto las reglas de entrega, calidad, cancelaciones, amonestaciones y suspensión del perfil de repartidor.»? La casilla menciona temas que las tarjetas no desarrollan.
> 2. ¿La versión que dé Backend corresponde exactamente a ese texto?
> 3. ¿Aprueban la frase de Perfil «La versión aceptada es un registro de este dispositivo, no una constancia del servidor.»?
> 4. La bienvenida dice «Rol Inicial: Repartidor» a una cuenta que ya era solicitante. ¿Cambiamos la etiqueta a «Nuevo rol»?
> 5. Quien ya fue repartidor en este teléfono sigue entrando a su pantalla aunque el servidor responda `false` (sin poder aceptar ni ponerse en guardia). ¿Se mantiene?

## 7. Al recibir las respuestas

1. Registrar quién autorizó la versión, la fecha, el entorno y el texto exacto al que corresponde.
2. Si Producto cambia el texto: editar `RescuerReglas`/`ReglaRepartidor` en una tarea aprobada; la huella de `ReglasCoherenciaTest` obliga a reconfirmar.
3. Configurar `enver_rescuer_rules_version`: si es solo DEV, en `app/src/debug/res/values/rescuer_rules.xml` (nuevo, sobrescribe `main`); `main` queda vacío para que `release` no la incluya. `ReglasCoherenciaTest` revisa solo `main`: comprobar el valor de `debug` en el APK. Como ambas variantes usan la misma URL, confirmar antes el entorno (§5, Backend 7).
4. Ejecutar el comando del §4 y comprobar el valor dentro del APK; anotar su SHA-256.
5. Con autorización: instalar y ejecutar `connectedDebugAndroidTest`.
6. Una sola alta con la cuenta autorizada, capturando `adb logcat -s EnverAlta EnverUsers`: `POST` 200 y `GET` posterior `true`.
7. Doble rol, con la misma sesión: `GET users/me` (`rescuerEnabled` y `activeRole`), crear y cancelar un pedido propio, volver a «Quiero repartir», reabrir la app y repetir; con la segunda cuenta, publicar un pedido y aceptarlo.
8. Si hay 503, 409 o resultado ambiguo: seguir lo que apruebe Backend; sin esa respuesta, consultar solo el estado, no repetir el envío y enviar hora y códigos.

## 8. Cierre de pendientes internos (2026-12-05)

### 8.1 Marca local heredada

Se guarda cifrada por cuenta (`sub` del JWT o, si falta, correo; `RescuerAccountKey`). `activado` solo se escribe tras confirmación del servidor en el código actual, pero una instalación actualizada conserva marcas anteriores.

| Lectura | Efecto sin confirmación | Decisión |
|---|---|---|
| `RescuerFlowHost` (`activado`) | Abre HOME, incluso con `false` o sin respuesta | **Se conserva**: el plan FT-13 v1 aprobado (línea 40) lo permite sin confirmar alta ni habilitar `accept` |
| `RescuerHomeScreen` (`enGuardia`) | Ninguno: interruptor y avisos exigen `true` | Sin cambio |
| `RescuerPedidoFlowHost` / detalle | `accept` consulta el estado y exige `true` | Sin cambio |
| `PerfilScreen` | Opciones solo con `true` | Sin cambio |
| `MainScaffold`, aviso tras publicar un pedido (`enGuardia`) | **Defecto:** emitía «Nueva solicitud disponible» solo con la marca | **Corregido:** `AltaRescatista.guardiaConfirmada` exige además `true` confirmado en la sesión; sin peticiones nuevas |

Efecto del cambio: tras reabrir la app, ese aviso no aparece hasta haber consultado la sección de repartidor. La publicación del pedido no cambia.

Con marca y sin elegibilidad, HOME permite ver pedidos publicados (el contrato los abre a cualquier cuenta activa) y entregas ya asignadas, cuyas acciones valida el servidor. Muestra la etiqueta fija «Nivel 1 · Repartidor» junto a «Elegibilidad: deshabilitada/desconocida». Cerrar HOME con `false` no se puede hacer con seguridad desde Android: con el flag apagado el estado devuelve `false` (contrato, §Consultar elegibilidad) y podría cortar el acceso a una entrega en curso. Requiere Backend 8 y Producto 5.

### 8.2 `inscribirRescatista`

Sin llamadores en producción (solo dos pruebas). Retirado; las pruebas pasan a `enviarAlta`. La etiqueta de registro `"inscribirRescatista"` se mantiene. Una prueba nueva exige un único envío al endpoint, llamado solo desde `AltaRescatista`.

### 8.3 Errores y doble rol (pruebas JVM)

Versión vacía o inválida, rechazo, 503/red, ausencia de reenvío, registro tras confirmación y cambio de cuenta: cubiertos en `AltaRescatistaTest`, `ReglasCoherenciaTest` y `RescuerAislamientoCuentaTest`. El doble rol sigue **sin comprobar en backend**.

### 8.4 Etiquetas de rol (sin cambios)

- «Rol Inicial: Repartidor» (`RescuerWelcomeScreen`): engañosa para una cuenta existente, cuyo rol inicial fue solicitante. Propuesta: «Nuevo rol». Requiere Producto.
- «Modo Solicitante» (`PerfilScreen`): etiqueta fija, sin acción; no afirma que sea el único rol, pero no cambia para un repartidor. Propuesta: mantenerla salvo que Producto quiera reflejar ambos. El comentario de código contiguo («sólo existe el rol Solicitante») está desfasado.

### 8.5 Verificación del cierre

- La prueba del aviso se ejecutó antes de corregir y **falló** (9 pruebas, 1 fallo).
- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --max-workers=2` → BUILD SUCCESSFUL (5m 26s): **566 pruebas JVM / 61 suites / 0 fallos**; lint 0 errores, 54 advertencias.
- APK local `CDB3A606F172`, versión vacía comprobada con `aapt2`; no instalado. Sustituye al `6F44AEA23B8F` del §4.
- Solo compilado: pruebas instrumentadas. Pendiente: dispositivo, DEV, comparación visual.
- Archivos: `AltaRescatista.kt`, `MainScaffold.kt`, `UsersApi.kt`, `AltaRescatistaTest.kt`, `ReglasCoherenciaTest.kt`, `UsersApiContractTest.kt`, `Memoria.md`, `tasks.md` de FT-13 y este informe.

## 9. Registro con teléfono obligatorio e integración con DEV (2026-12-06)

**Pruebas contra DEV: NO realizadas.** El encargo habla de una cuenta de prueba «proporcionada en el contexto», pero el mensaje no incluía ninguna credencial. No se buscaron otras cuentas, no se registró ninguna y no se hizo ninguna petición de red. Prefijo `C2` = `DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md`.

### 9.1 Entorno

La URL base de la app (`AuthApi.AUTH_BASE_URL`, única para `debug` y `release`) **coincide con la «Base URL DEV» de `ENVER_BACKEND_MOBILE_HANDOFF.md` (línea 5)**. Por tanto el origen es DEV según la documentación; no se verificó con el servidor. No existe un origen de producción separado en el código.

### 9.2 ¿Existe una API para crear repartidores?

Solo `POST /api/v1/users/me/rescuer-enrollment` (C2:1209). `PUT /users/me/active-role` es una preferencia que «no concede el grant» (C2:1104-1107). No hay `create-rescuer` ni administración de grants (C2:1212). Android nunca llama a `active-role` (`UsersApi.activarRol` sin llamadores).

### 9.3 Contrato y estado en Android

| Operación | Android envía | Contrato devuelve | Android |
|---|---|---|---|
| `POST /auth/register` (sin Bearer) | `{"fullName","email","password","phone"}`; `phone` E.164 (`+521` + 10 dígitos). **Ahora obligatorio** | 201 `{id,fullName,email}` sin JWT; 400, 409 `registration_conflict`, 413, 415, 429, 503 (el alta pudo persistir) | Coincide. 5xx ya no dice «falló»: pide iniciar sesión antes de repetir |
| `POST /auth/login` | `{"email","password"}` | 200 `{accessToken,tokenType,expiresIn:900}` | Coincide; token cifrado en Keystore |
| `GET /users/me` | Bearer, sin cuerpo | 200 `{id,fullName,email,phone,activeRole,rescuerEnabled,rescuerLevel,rating}` | Coincide; `phone` leído para el alta |
| `PATCH /users/me` | `{"phone":"+..."}` solo si falta | 200 `ProfileResponse` | Implementado; sin prueba real |
| `GET /users/me/rescuer-status` | Bearer | 200 `{rescuerEnabled,rescuerLevel}`; flag apagado → `false`/`null` | Solo un `true` activa |
| `POST /users/me/rescuer-enrollment` | `{"acceptedRules":true,"rulesVersion":"<v>"}` | 200 `{rescuerEnabled:true,rescuerLevel:null}`; 400, 401, 403, 409 `rescuer_phone_required` / `rescuer_rules_version_conflict`, 413, 415, 429, 500, 503 | Coincide; `GET` posterior obligatorio; sin reenvío automático |
| `PUT /users/me/active-role` | Nada | `{"activeRole":"Solicitante"\|"Rescatista"}` | No usado: no hace falta para habilitar |
| `POST /orders/{id}/accept` | Sin cuerpo, solo con `rescuer-status=true` fresco | Rescatista elegible distinto del solicitante | Sin cambios |

### 9.4 Teléfono en el registro

- **Antes:** etiqueta «(opcional)»; con campo vacío se omitía `phone`; el dato sí se serializaba cuando se capturaba (`AuthApi.registrar`, `AuthRepositoryApi.normalizarTelefono`).
- **Ahora:** «(obligatorio)»; vacío → «El teléfono es obligatorio para crear tu cuenta.»; distinto de 10 dígitos → «Escribe un teléfono de 10 dígitos.» El repositorio repite la regla (sin red) para que ninguna otra pantalla la eluda. El diseño no cambia.
- **Persistencia:** no demostrable sin DEV (`GET users/me` tras el registro). Si faltara, el alta ofrece «Editar teléfono» con `PATCH`.
- **Observación abierta:** Android antepone `+521` (convención de la guía §7.1: `+5215512345678`), mientras el contrato ejemplifica `+525512345678`. Ambos cumplen la regla E.164 del contrato. No se cambió; decide Backend/Producto.

### 9.5 Versión de reglas

`academic-v1` (comunicada por Backend, transmitida por el propietario) está **solo en `app/src/debug/res/values/rescuer_rules.xml`**; `main` y `release` siguen vacías (prueba nueva). No está verificada en DEV: el contrato la llama «ejemplo» (C2:1212) y exige que coincida con el texto mostrado. Falta que Producto apruebe que el texto de `RescuerReglas` corresponde a esa versión. Si DEV responde 409 de versión, la app la bloquea; no se prueba otro valor. `academic-policy-v1` no figura en el contrato ni se envía.

### 9.6 Verificación

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --max-workers=2 --continue` → BUILD SUCCESSFUL. **568 pruebas JVM / 61 suites / 0 fallos**; lint 0 errores, 54 advertencias. El primer intento falló (1 prueba que asumía el contrato anterior de registro sin teléfono) y se corrigió. APK `E7841FC4949A`, con `academic-v1` comprobado dentro; no instalado. Solo compiladas: pruebas instrumentadas.

### 9.7 Pendiente

1. **QA/propietario:** la cuenta de prueba (correo y contraseña por canal seguro, sin ponerla en archivos) y autorización para llamar a DEV.
2. **Producto:** texto de reglas = `academic-v1`; formato `+52` frente a `+521`.
3. **Backend:** versión efectiva y `RescuerEnrollment.Enabled` verificados con la primera alta; el resto de §5.

## 10. Pruebas reales contra DEV (2026-12-06, 02:45–02:56 hora local; cabecera `Date` 08:47 GMT)

Origen: `https://d3htt8nzgp6ksn.cloudfront.net`, igual a la constante `AuthApi.AUTH_BASE_URL` y a la «Base URL DEV» de `ENVER_BACKEND_MOBILE_HANDOFF.md` (línea 5). Sin variantes ni proxy en el código. Se usaron las tres cuentas autorizadas del encargo; sus credenciales **no** se guardaron en el repositorio, el APK ni los XML de pruebas (comprobado). Se hicieron peticiones con `curl` desde el equipo de desarrollo, **no desde la app**.

| Cuenta | Llamada | HTTP | Resultado |
|---|---|---|---|
| A | `POST /auth/login` (3 intentos en 10 min) | 200, 200, 200 | `accessToken` (JWT de 3 partes), `tokenType: Bearer`, `expiresIn: 900`: coincide con el contrato |
| A | `GET /users/me` (3 intentos) | 503, 503, 503 | `application/problem+json`, `code: temporarily_unavailable` |
| A | `GET /users/me/rescuer-status` (4 intentos) | 503 ×4 | ídem |
| B | `POST /auth/login` (2 intentos) | 503, 503 | `temporarily_unavailable` |
| C | `POST /auth/login` (1 intento) | 503 | `temporarily_unavailable` |

- La respuesta la genera el origen (`Server: Kestrel`) y pasa por CloudFront (`X-Cache: Error from cloudfront`, POP `QRO53-P2`); sin `Retry-After`.
- `traceId` para Backend: `a8aaee3a55df52dfc9fe6259753c5c9c` (`users/me`), `3bb33f4a5df3ab930a71400c35120b4d` (`rescuer-status`), `f0b7c4c8681ad70385e01d62271f6aee` (login B, tercer intento), `4273fbfe12dbdd46b7cb774e48eb2…` (primera lectura de `rescuer-status`, truncado). Corrección del informe previo: `rescuer-status` falló 4 veces, no 3. Detalle completo en [DEV_503_DIAGNOSTICO_BACKEND.md](DEV_503_DIAGNOSTICO_BACKEND.md).
- **Consecuencia:** no se pudo leer teléfono, `activeRole` ni `rescuerEnabled`. Sin esa lectura no se cumplían las condiciones previas, así que **no se envió ninguna inscripción** (ni ninguna escritura). Estado inicial y final de `rescuerEnabled`: desconocidos.
- El patrón (login 200 y lecturas autenticadas 503) coincide con el de los 503 del 2026-12-04 (§2): refuerza la pregunta a Backend sobre la dependencia del perfil/estado. No prueba su causa.
- Sin pedidos creados, aceptados ni cancelados. No se ejecutaron pruebas instrumentales: el único dispositivo conectado tiene ENVER instalado y la ejecución lo desinstalaría con sus datos.

## 11. DEV recuperado, prefijo `+52` y preparación de la prueba en la app (2026-12-06)

### 11.1 Evidencia nueva de DEV (solo lectura, cuenta A)

| Hora local (GMT) | Llamada | HTTP | Resultado |
|---|---|---|---|
| 03:10:06–03:10:08 | login → `GET /users/me` (cabeceras idénticas a las de la app) | 200 → **503** | `temporarily_unavailable`, `traceId b848e35f10ed1edc463d77422d6acc51` |
| 03:12:43–03:12:44 (09:12:44) | login → `GET /users/me` → `GET /users/me/rescuer-status` | 200 → **200** → **200** | Cuenta correcta, `activeRole=Solicitante`, `rescuerEnabled=false`, `rescuerLevel=null`, teléfono presente (13 caracteres, `+52` + 10 dígitos, regla de Backend cumplida) |

La misma petición, sin cambios en Android, dio 503 y 2,5 minutos después 200: **la solicitud de Android no estaba mal construida**. Lo que cambió en el servidor es desconocido (Backend informó que activó la inscripción; no hay evidencia de la causa). No se envió ninguna inscripción: decisión del propietario (opción B), la cuenta A se conserva en `false`. Persistencia del teléfono desde el registro de Android: **sin comprobar** (el valor de la cuenta A tiene origen desconocido).

### 11.2 Cambio de prefijo

`AuthRepository.normalizarTelefono`: 10 dígitos → `+52<número>` (antes `+521`), alineado con el contrato, el ejemplo de Backend y el valor que devuelve DEV. Los valores que el usuario escribe ya con `+` no se modifican. Pruebas actualizadas: `AuthRegistroTelefonoTest` y `AuthApiIntegrationTest` (cuerpo del registro `+525512345678`). Los demás `+5215512345678` de las pruebas son respuestas simuladas o valores ya formados, y no se tocaron. No se migran teléfonos guardados.

### 11.3 APK de depuración preparado (no instalado)

- Ruta: `app/build/outputs/apk/debug/app-debug.apk`; SHA-256 `050FB63A3AE521B25BC160A55A0EA8218D920F113FD6CAD2AAE38252BB6D9D9E` (build de 2026-12-06 03:17). Paquete `com.uttt.enverdelivery.app`, versión 1.0 (1). Contiene `academic-v1` (solo variante de depuración). Firmado con el certificado «Android Debug».
- El teléfono Samsung conectado tiene instalado un build de depuración (`DEBUGGABLE`, `TEST_ONLY`, actualizado el 2026-12-05 15:48). Instalar encima requeriría `adb install -r -t` y conserva los datos solo si la firma coincide; si no, `adb` falla sin desinstalar. **No se instaló nada.**
- Siguen sin ejecutarse las pruebas instrumentadas (`connectedDebugAndroidTest` desinstala la app).

### 11.4 Lista para la prueba con la cuenta nueva

Requisitos previos: cuenta nueva de Backend con `rescuerEnabled=false` y teléfono guardado; un emulador o teléfono sin datos de ENVER (o autorización expresa para el Samsung); confirmación de Backend/Producto de que el texto de las reglas corresponde a `academic-v1` (aún pendiente).

1. Antes: `GET /users/me` y `GET /users/me/rescuer-status` de la cuenta nueva (lectura): esperar 200, `false`, teléfono `+52…`.
2. Instalar el APK con autorización y abrir `adb logcat -s EnverAlta EnverUsers` (sin tokens ni cuerpos).
3. En la app: iniciar sesión → Inicio → «Quiero repartir» → reglas → marcar la casilla → continuar → completar o «Omitir por ahora».
4. Esperado en el registro: `GET rescuer-status` → `GET users/me` → **un** `POST rescuer-enrollment` con `{"acceptedRules":true,"rulesVersion":"academic-v1"}` → `GET rescuer-status` con `rescuerEnabled=true`; solo entonces se abre Home y se activa la guardia.
5. Con 503, tiempo de espera o respuesta ambigua: la app no repite el `POST` y ofrece «Verificar elegibilidad» (solo `GET`). Con 409 de versión: se bloquea y no se prueban otros valores.
6. Después: `GET /users/me` conserva `activeRole`; el usuario sigue pudiendo usar Inicio, Nuevo y Pedidos como solicitante; cerrar sesión e iniciar con otra cuenta no hereda el estado.
7. Sin crear, aceptar ni cancelar pedidos reales salvo un entorno de prueba acordado con Backend.
8. Anotar: código y hora de cada petición, `traceId` si falla, y estado inicial y final de `rescuerEnabled`.
