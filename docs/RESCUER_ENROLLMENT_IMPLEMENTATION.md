# ENVER — Fase 2: implementación de la inscripción de repartidor

**Fecha:** 2026-12-05 · **Rama:** `feat/rescuer-profile-flow` · Sin commits, push ni PR.
**Base:** `docs/RESCUER_ENROLLMENT_AUDIT.md` (hallazgos RE-xx). Las dos auditorías anteriores no se modificaron.

## 0. Estado en una línea

**La inscripción quedó implementada en el cliente y verificada solo con dobles y servidor local. No está validada en DEV ni en un dispositivo físico, y hoy sigue sin enviarse en un APK construido de este árbol porque faltan el texto y la versión de reglas autorizados.**

## 1. Bloqueo externo que impide completar los criterios de aceptación

No hay en el repositorio un texto de reglas ni una versión autorizados. El contrato vigente (`backend-api-contract.md` 2.0, §Incorporarse como rescatista) declara que no hay catálogo de reglas y que `academic-v1` es un ejemplo. No se inventó ningún valor ni endpoint.

Se añadió la entrada de producción, **vacía**: `app/src/main/res/values/rescuer_rules.xml`.

| Recurso | Contenido que debe entregar Producto/Backend |
|---|---|
| `enver_rescuer_rules_version` | Versión exacta que acepta el backend del entorno (1–64 ASCII, empieza alfanumérico, admite `.` `_` `-`) |
| `enver_rescuer_rules_text` | Texto canónico que corresponde a esa versión |

Con ambos valores válidos, el paso 1 muestra ese texto y el alta envía esa versión. Con cualquiera vacío o inválido: mensaje «La inscripción aún no está disponible. Tu perfil no se activó.», cero `POST` y una línea de diagnóstico `bloqueo=reglas_no_configuradas`.

**Pendiente de confirmar:** que un recurso empaquetado sea un mecanismo de entrega aceptable (decisión D2). Implica publicar un APK nuevo en cada cambio de versión.

## 2. Qué se corrigió

| Hallazgo | Corrección | Estado |
|---|---|---|
| RE-01 Sin ruta de envío | El cliente de producción envía el alta cuando hay par autorizado; se eliminó la dependencia del cliente de pruebas | Implementado; inactivo hasta §1 |
| RE-02 Reglas sin fuente | Par inseparable `ReglasAlta`; solo se registra consentimiento sobre el par autorizado | Mecanismo listo; **datos pendientes** |
| RE-03 Teléfono sin edición | Diálogo «Editar teléfono» desde el alta y desde la fila «Datos Personales y WhatsApp» | Implementado; `PATCH` sin probar en Android |
| RE-04 Red en hilo principal | Perfil lee en `Dispatchers.IO` | Implementado |
| RE-05 Activo por marca local | Perfil muestra «Activo» y opciones solo con `rescuer-status = true`; la guardia solo se activa con esa confirmación | Implementado con la salvedad de §4 |
| RE-06 Sesión expirada | El alta, el diálogo y Perfil usan la recuperación existente hacia Login | Implementado |
| RE-08 Diagnóstico | Etiqueta `EnverAlta`: fase, código HTTP, categoría y conflicto; sin cuerpos, credenciales ni identidad | Implementado (sin correlación, D4) |
| RE-11 / RE-12 Consentimiento y borrador | Tras un fallo recuperable la casilla y los datos del paso 2 se conservan; cada envío requiere otra pulsación | Implementado dentro del flujo |
| Sincronización | Alta y Perfil releen al volver a primer plano (solo lecturas) | Implementado; sin prueba de interfaz |

### Comportamiento resultante

1. Paso 1: casilla desmarcada al iniciar; sin marca no avanza; marcar no envía nada.
2. Paso 2: «Completar tu perfil de repartidor» y «Omitir por ahora» convergen en la misma finalización.
3. Secuencia con par autorizado: `GET rescuer-status` → `GET users/me` → `POST rescuer-enrollment` → `GET rescuer-status`. Solo ese `true` activa.
4. Cuerpo: `{"acceptedRules":true,"rulesVersion":"…"}`. **Los datos bancarios no se envían**: el contrato del alta no los admite. Se guardan cifrados en el dispositivo solo tras la confirmación, como antes. No se integró `PUT rescuer-payment-details`.
5. Sin teléfono E.164: no hay `POST`; se ofrece editarlo sin salir del paso 2. Guardarlo no envía el alta.
6. Consentimiento: se descarta con éxito, conflicto de versión, pérdida de sesión, «No aceptar» o salir de las reglas.

### Errores

| Caso | Comportamiento |
|---|---|
| Sin reglas configuradas | Mensaje local; cero `POST` |
| 400 | «Revisa los datos…»; sin reintento |
| 401 / expiración local | Login |
| 403 | Conserva la sesión; «Tu cuenta no está habilitada para esta acción.» |
| 409 `rescuer_phone_required` o teléfono ausente | «Editar teléfono» |
| 409 `rescuer_rules_version_conflict` | Bloquea esa versión; «Revisar reglas». Con el mismo recurso no se resuelve: requiere una versión nueva |
| 429 / `Retry-After` | Espera; sin escritura automática |
| 500 / 503 / sin respuesta | Concilia con `GET`; nunca repite el `POST` |
| `POST` correcto y `GET` fallido | Estado desconocido; «Verificar elegibilidad» |

### Guardado del teléfono

`GET users/me` → `PATCH users/me` solo con `phone` → se da por guardado únicamente si un 200 del titular devuelve ese valor. Si el resultado es incierto se respeta la espera (`Retry-After` o 5 s) y el siguiente intento relee antes de escribir. Formato: `+`, dígito 1–9 y hasta 14 dígitos más; no se añaden prefijos; no se puede borrar el teléfono.

## 3. Archivos

**Nuevos**

- `app/src/main/java/com/uttt.enverdelivery/app/data/rescuer/ReglasAlta.kt`
- `…/data/rescuer/TelefonoPerfil.kt`
- `…/data/rescuer/LecturaPerfil.kt`
- `…/ui/screens/rescuer/DialogoTelefono.kt`
- `…/ui/components/AlReanudar.kt`
- `app/src/main/res/values/rescuer_rules.xml`
- `app/src/test/java/com/uttt.enverdelivery/app/PerfilRecuperacionTest.kt`
- `docs/RESCUER_ENROLLMENT_IMPLEMENTATION.md`

**Modificados**

- `…/data/AuthGraph.kt`, `…/data/rescuer/AltaRescatista.kt`, `…/data/remote/UsersApi.kt`
- `…/ui/screens/rescuer/RescuerFlowHost.kt`, `RescuerBankScreen.kt`, `RescuerHomeScreen.kt`
- `…/ui/screens/perfil/PerfilScreen.kt`, `…/ui/components/navigation/MainScaffold.kt`
- `AltaRescatistaTest.kt`, `UsersApiContractTest.kt`
- `Memoria.md`

Sin cambios en Gradle, dependencias, manifest, tema, registro, creación de pedidos ni cancelación.

### Cambios visibles (requieren aceptación humana)

| Cambio | Detalle |
|---|---|
| Diálogo nuevo | `AlertDialog` como los ya existentes en Perfil, con un campo. Textos «Editar teléfono», «Guardar teléfono», «Volver al alta» y el de formato son los propuestos en FT-13 §R2, pendientes de Producto. «Guardando…» e «Incluye el código de país, empezando con +.» son nuevos |
| Fila de teléfono en Perfil | Ahora abre el diálogo y ya no lleva la insignia «Próximamente» |
| Paso 2 | La acción «Ir a Perfil» pasa a «Editar teléfono» |
| Interruptor de guardia | Deshabilitado y apagado sin elegibilidad confirmada |
| Tarjeta de repartidor en Perfil | Sin confirmación usa la variante no activada ya existente (incluye «Próximamente») |

No se tomaron capturas ni se compararon visualmente las pantallas.

### Desviaciones respecto de FT-13

- R2 describe ir a Perfil y «Volver al alta»; se editó el teléfono en un diálogo dentro del paso 2 para no perder consentimiento ni borrador. La edición desde Perfil también existe.
- T1.2 esperaba resolver D1 (transporte `PATCH`). Se usó el transporte existente sin dependencias nuevas; la confirmación por lectura evita un éxito falso, pero el envío real desde Android sigue sin probarse.
- No se firmaron ni modificaron spec, plan ni tareas.

## 4. Límites conocidos

- **HOME con marca local:** quien tenga la marca `activado` sigue entrando a HOME aunque el servidor diga `false` o no responda, para no perder el acceso a una entrega en curso. HOME indica «Elegibilidad: deshabilitada/desconocida», la guardia queda apagada y `accept` exige confirmación. La etiqueta fija «Nivel 1 · Repartidor» no se cambió. Producto debe decidir si prefiere expulsar de HOME.
- Perfil sin conexión no muestra las opciones de repartidor (reglas y datos bancarios locales).
- Cambiar de pestaña, recrear la actividad o cerrar la app sigue descartando el consentimiento y el borrador.
- La versión aceptada sigue sin registrarse localmente; el diálogo de reglas de Perfil conserva su texto sobre la constante local (RE-07).
- No se corrigieron RE-09 (código sin seguimiento en Git), RE-15 (prefijo del registro) ni RE-16 (excepción del almacén cifrado).

## 5. Verificación ejecutada

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --max-workers=2` → **BUILD SUCCESSFUL (2m 44s)**.

- Pruebas JVM: **551 en 60 suites, 0 fallos, 0 errores** (antes 536 en 59).
- Lint: **0 errores**, 54 advertencias, 2 sugerencias.
- APK de depuración generado, no instalado. SHA-256 con prefijo `A8A7FDCDE6F1`. **Tiene las reglas vacías: no puede inscribir.**
- Un intento intermedio falló al compilar las pruebas (aún usaban la API anterior); quedó corregido antes de la ejecución final.

| Caso pedido | Cobertura | Nivel |
|---|---|---|
| 1–3 Consentimiento | `AltaRescatistaTest` (desmarcado, conservación, descarte por resultado) | Lógica; la conservación al navegar y el abandono no tienen prueba de interfaz |
| 4–5 Banco presente/omitido | El cuerpo contractual no contiene datos bancarios (`UsersApiContractTest`, `AltaRescatistaTest`) | No se ejercitan los dos botones |
| 6–7 Versión presente/ausente | `cliente_de_produccion_envia_el_par_autorizado…`, `sin_par_autorizado…` | Cliente de producción contra loopback, par sintético |
| 8–10 Teléfono | `PerfilRecuperacionTest` | Transporte doble |
| 11–18 Alta y errores | `AltaRescatistaTest` | Loopback |
| 19 Doble pulsación | `AltaRescatistaTest`, `PerfilRecuperacionTest` | Lógica |
| 20 Sin éxito falso | Ambas | Lógica; Perfil y HOME sin prueba de interfaz |
| 21 Fuera del hilo principal | `PerfilRecuperacionTest` (teléfono y lectura de Perfil) | JVM; el alta usa `Dispatchers.IO` en el host, sin prueba de interfaz |

**No ejecutado:** pruebas instrumentadas, E2E, dispositivo físico, cualquier petición a DEV.

## 6. Los tres 503 del 2026-12-04

Siguen sin causa demostrada. Esta fase no los resuelve. La etiqueta `EnverAlta` permitirá distinguir la fase (`perfil`, `envio`, `estado`) y el bloqueo local, pero sin `traceId`. Backend/Infra debe aportar lo listado en la auditoría §9.

## 7. Pendientes

| Responsable | Qué falta |
|---|---|
| Producto + Backend | Texto y versión autorizados; aprobar el mecanismo de entrega (§1) |
| Backend/Infra | Estado de `RescuerEnrollment.Enabled` y versión efectiva por instancia; análisis de los 503; formato de correlación (D4) |
| QA/Propietario | Cuenta institucional de prueba; verificar en dispositivo `PATCH` de teléfono, alta completa, reapertura, sesión expirada y comparación visual |
| Producto | Textos nuevos; comportamiento de HOME con elegibilidad no confirmada |
| Propietario | Autorizar versionado del árbol; aceptación visual |
