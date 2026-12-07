# ENVER — Fase 1: auditoría forense del flujo «Ser repartidor»

**Fecha:** 2026-12-05 · **Rama:** `feat/rescuer-profile-flow` (árbol con cambios sin commit) · **Tipo:** diagnóstico estático de solo lectura. No se corrigió nada.

**No se ejecutó:** Gradle, pruebas, instalación de APK, ADB, llamadas a DEV ni a ningún backend, altas, cuentas, pedidos ni operaciones de escritura en Git. `Memoria.md` no se modificó porque el encargo lo prohíbe (`AGENTS.md` §6 pide actualizarlo: queda pendiente).

**Este informe no afirma** que el perfil se haya activado, que DEV funcione ni que los 503 estén resueltos.

## Convenciones

| Etiqueta | Significado |
|---|---|
| **DEMOSTRADO EN CÓDIGO** | Se lee en el árbol actual (o en un contrato versionado en el repositorio), con ruta y línea. No equivale a comportamiento observado en un teléfono. |
| **DEMOSTRADO POR PRUEBA EXISTENTE** | Hay una prueba y un resultado XML local ya generado. No se reejecutó. |
| **EVIDENCIA HISTÓRICA DE DEV** | Observación registrada antes en la documentación del proyecto. |
| **HIPÓTESIS** | Explicación posible o efecto en ejecución deducido, no observado. |
| **PENDIENTE DE CONFIRMACIÓN** | Depende de Producto, Backend, Infra, QA o un dispositivo. |

| Abreviatura | Ruta |
|---|---|
| `M/` | `app/src/main/java/com/uttt.enverdelivery/app/` |
| `T/` | `app/src/test/java/com/uttt.enverdelivery/app/` |
| `C1` | `DocumentacionActualizada/backend-api-contract.md` |
| `C2` | `DocumentacionActualizada/DocumentacionActualizada2.0/backend-api-contract.md` |
| `HANDOFF` | `DocumentacionActualizada/DocumentacionActualizada2.0/ENVER_BACKEND_MOBILE_HANDOFF.md` |
| `INTEG` | `docs/INTEGRACION_BACKEND_AUDIT.md` |

En la app el acceso se llama **«Quiero repartir»**; no se encontró ningún control con el texto «Ser repartidor». Este informe trata ambos como el mismo recorrido.

---

## 1. Resumen ejecutivo

1. **La app actual no puede inscribir a nadie.** En producción no existe proveedor del par texto/versión de reglas ni un cliente autorizado para enviar el `POST` de alta. Al terminar el paso 2 se muestra «La inscripción aún no está disponible. Tu perfil no se activó.» y **no sale ningún `POST`**. Es un bloqueo local y deliberado mientras la decisión D2 siga abierta. **DEMOSTRADO EN CÓDIGO** (§3).
2. **Quitar ese bloqueo no basta.** Hay un segundo bloqueo independiente para cuentas sin teléfono: el alta lo exige, el registro lo deja opcional y **no existe interfaz para añadirlo después**; «Ir a Perfil» no lleva a ninguna edición. **DEMOSTRADO EN CÓDIGO**.
3. **Falta información externa que el código no puede suplir:** texto y versión de reglas autorizados, forma de entrega a la app, y estado del flag `RescuerEnrollment.Enabled` en DEV. **PENDIENTE DE CONFIRMACIÓN**.
4. **Los tres 503 del 2026-12-04 son otro asunto.** Salieron de un APK distinto, que sí enviaba el `POST`. Su causa no está determinada. **EVIDENCIA HISTÓRICA DE DEV**.
5. **Defectos adicionales:** una marca local `activado` puede mostrar a la persona como repartidor sin confirmación del servidor; una sesión expirada deja el flujo sin salida propia; Perfil consulta la red en el hilo principal; la aceptación de reglas no se registra aunque la interfaz habla de versiones; los registros de diagnóstico no permiten correlacionar fallos.
6. **Riesgo de proceso:** todo el código del flujo de repartidor está **sin seguimiento en Git** (`??`). Solo existe en este árbol local. **DEMOSTRADO** (`git status`).
7. **P0:** no se encontró ninguno. `accept` sigue condicionado a una lectura fresca del servidor.

**Lo que hace bien y debe conservarse** (**DEMOSTRADO EN CÓDIGO**): no hay `activado` nuevo sin `GET rescuer-status` con `true`; el `POST` no se repite automáticamente; el parser de elegibilidad es estricto; se respeta `Retry-After` numérico; hay doble guarda contra doble toque; solo un 401 de la sesión vigente la cierra.

---

## 2. Diagrama textual del flujo actual

```
[Inicio] «Quiero repartir»                         HomeScreen.kt:229-251
   └─ modoInicio = REPARTIDOR                      MainScaffold.kt:278
      └─ RescuerFlowHost (sin fixture)             MainScaffold.kt:286-297
         altaDeSesion = AuthGraph.altaRescatista   MainScaffold.kt:104; AuthGraph.kt:143-147
         │
         ├─ carga estado local cifrado             RescuerFlowHost.kt:255-257
         └─ ejecutar(): GET rescuer-status         RescuerFlowHost.kt:135-147
              │
              ├─ true  → guarda activado=true → HOME                    :185-198
              ├─ false → HOME si activado local; si no PRIMERA_VISITA   :199, :211
              ├─ desconocido/error → HOME o PRIMERA_VISITA + «Verificar elegibilidad»
              ├─ 401 → cierra sesión → Login                            :174-180
              └─ sesión no vigente → «Vuelve a iniciar sesión…» (sin acción)  :137-141, :263

[PRIMERA_VISITA] (solo con elegibilidad == false)  «Quiero repartir»
   └─ abrirReglas(): mostrarReglas(null, null)     :228-236
[REGLAS 1/2] tres tarjetas fijas + casilla         RescuerRulesScreen.kt:175-228
   └─ «Comenzar» (habilitado solo si marcada)      :232-250
[DATOS BANCARIOS 2/2]                              RescuerBankScreen.kt
   ├─ «Completar tu perfil de repartidor» (valida) :271-278
   └─ «Omitir por ahora»                           :294-301
        └─ completar()                             RescuerFlowHost.kt:288-295
             autorizar = fixture?.let{…}  → null en producción
             prepararFinalizacionAlta(true, null) → InscripcionNoDisponible   :55-60
             ══► FIN: mensaje local, sin botón de acción, cero POST

Rama que solo existe con fixture de pruebas (loopback):
   decidirConsentimiento → ejecutar(true)
     GET rescuer-status (false) → GET users/me (id + teléfono E.164)
     → POST rescuer-enrollment → [200/5xx/red: espera si aplica] GET rescuer-status
     → solo true: activado=true local → BIENVENIDA → «Ir al Home» → HOME
```

### Los 15 pasos pedidos

| # | Paso | Cuenta nueva | Cuenta existente |
|---|---|---|---|
| 1 | Acceso | «Quiero repartir» en Inicio | igual |
| 2 | Contenedor | Cambia `modoInicio` dentro de Inicio; no hay ruta nueva | igual |
| 3 | Reglas | Llega desde PRIMERA_VISITA | Con `activado` local va directo a HOME; a reglas solo con «Reintentar inscripción» y elegibilidad `false` |
| 4 | Casilla / «Comenzar» | Estado en memoria; sin marca no avanza | igual |
| 5 | Paso 2 | `pasoTrasAceptarReglas` (`RescuerFlowHost.kt:52-53`) | igual |
| 6 | Banco | Validación local; omitir permitido | igual |
| 7 | Finalizar | Ambos botones llaman a `completar` | igual |
| 8 | Preparación | Retorno silencioso si `ocupado/telefono/renovar/verificar` (`:289`); si no, `prepararFinalizacionAlta` | igual |
| 9 | Origen de texto y versión | Ninguno | igual |
| 10 | Inyección | `UsersApi` normal, `admiteAltaFixture=false` | igual |
| 11 | Envío | **No ocurre** | **No ocurre** |
| 12 | Respuesta | No aplica | No aplica |
| 13 | Consulta posterior | No ocurre | No ocurre |
| 14 | Persistencia / UI | Nada se guarda; los datos bancarios tecleados no se persisten | La marca local previa permanece |
| 15 | Cerrar y reabrir | Vuelve a Inicio/Solicitante; al entrar, `GET rescuer-status` | Si hay `activado` local: HOME aunque el servidor diga `false` o no responda |

### Estados que no deben confundirse

| Concepto | Dónde vive | Quién lo cambia | ¿Concede permisos? |
|---|---|---|---|
| Usuario/sesión | `SessionManager`, token cifrado | Login, expiración, 401 | Autentica |
| Modo seleccionado en UI | `modoInicio` (`MainScaffold.kt:91`), solo memoria | Toques | No |
| `activeRole` del servidor | Perfil | `PUT active-role`, **sin llamadores en la app** | No (C2:1107) |
| Consentimiento de reglas | `reglasMarcadas` + `AltaRescatista.consentido`, memoria | Casilla; se descarta al salir o enviar | No |
| Elegibilidad del servidor | `elegibilidad: Boolean?`, memoria | Solo `GET rescuer-status` | **Sí** |
| `activado` local | `KeystoreRescuerStore` | `Resultado.Habilitado`; nunca vuelve a `false` | No, pero gobierna la navegación y Perfil |
| `enGuardia` | Mismo almacén | Interruptor en HOME | No; activa avisos locales |

---

## 3. Causa raíz demostrada del bloqueo

**Mensaje:** «La inscripción aún no está disponible. Tu perfil no se activó.» (`M/ui/screens/rescuer/RescuerFlowHost.kt:80`).

**Condición exacta** (**DEMOSTRADO EN CÓDIGO**, `RescuerFlowHost.kt:55-60`):

```
marcado == true  Y  autorizarEnvio == null  →  Resultado.InscripcionNoDisponible
```

**Cadena causal:**

1. `MainScaffold.kt:286-297` crea `RescuerFlowHost` **sin** `fixture` (por defecto `null`, `RescuerFlowHost.kt:108`).
2. Por eso `autorizar = fixture?.let {…}` es `null` (`:290-292`).
3. `AuthGraph.kt:143-147` construye `AltaRescatista` con el `UsersApi` normal; el comentario dice `D2 pendiente: deliberadamente usa el cliente normal, sin par de reglas ni POST de alta`.

**Hay tres cerrojos, no uno** (**DEMOSTRADO EN CÓDIGO**):

| Cerrojo | Ubicación | Efecto |
|---|---|---|
| a. Sin par texto/versión en producción | `RescuerFlowHost.kt:41-47, 108, 290-293` | Resultado local `InscripcionNoDisponible` |
| b. El cliente normal no admite consentimiento | `M/data/rescuer/AltaRescatista.kt:62-68` | `mostrarReglas` deja el par en `null` |
| c. El único envío usado por el flujo exige cliente de fixture | `M/data/remote/UsersApi.kt:114-118`; la fábrica `paraAltaFixture` (`:253-258`) solo admite `http://127.0.0.1` | `require` falla con cliente normal |

Pasar un `fixture` desde `MainScaffold` no resolvería nada: haría falta diseñar un proveedor de reglas de producción y habilitar el envío en el cliente.

**Preguntas sobre las reglas:**

| Pregunta | Respuesta |
|---|---|
| ¿Quién crea/inyecta `AltaRescatista`? | `AuthGraph.altaRescatista` → `MainScaffold.kt:104`. |
| ¿Se pasa alguna fuente válida de reglas? | No. **DEMOSTRADO EN CÓDIGO** |
| ¿Hay fixtures o implementaciones alternativas? | `ReglasAltaFixture` no se instancia en `app/src/main`; solo `UsersApi.paraAltaFixture`, usado en pruebas (`T/AltaRescatistaTest.kt:348`). |
| ¿Mecanismo real de configuración de versión? | No se encontró (ni `BuildConfig`, ni recurso, ni endpoint). |
| ¿El texto mostrado coincide con el que acepta el backend? | No se puede saber: el backend no publica texto. La app muestra tres tarjetas fijas (`RescuerRulesScreen.kt:178-203`). |
| ¿`academic-v1` es válido en DEV? | **No demostrado.** C2:1212 y HANDOFF:802: «ejemplo del checkout, no un valor DEV garantizado». |
| ¿Endpoint oficial de reglas? | No existe (C2:1212: «No hay catálogo de reglas»). |
| ¿Se distingue configuración de error del servidor? | Solo por redacción: «aún no está disponible. Tu perfil no se activó» (local) frente a «El servicio no está disponible en este momento» (503, `M/data/remote/ProblemasHttp.kt:188`). El bloqueo local no deja registro. |

### Cómo identificar qué bloqueo ve una persona

| Texto en pantalla | Origen según el árbol actual |
|---|---|
| «La inscripción aún no está disponible. Tu perfil no se activó.» | Local; no hubo `POST` |
| «El servicio no está disponible en este momento.» (con o sin «Espera N s…») | 503 real del servidor o del borde |
| «Tu cuenta necesita un teléfono válido para completar el alta.» | Perfil sin E.164 o 409 `rescuer_phone_required`. Inalcanzable hoy en producción |
| «No pudimos confirmar tu elegibilidad.» | `GET rescuer-status` ilegible o sin dato |
| «Vuelve a iniciar sesión para continuar.» | Sesión expirada o 401 |

Un APK distinto del árbol actual puede mostrar otros textos. **PENDIENTE DE CONFIRMACIÓN:** qué APK (SHA-256) tiene hoy el teléfono y qué texto exacto muestra.

---

## 4. Problemas independientes y causas aún desconocidas

### Bloqueos independientes (cada uno impide el alta por sí solo)

| # | Bloqueo | Afecta a | Estado |
|---|---|---|---|
| B1 | Sin ruta de envío en producción (§3) | Todas las cuentas | **DEMOSTRADO EN CÓDIGO** |
| B2 | Sin texto/versión autorizados ni mecanismo de entrega | Todas | **PENDIENTE DE CONFIRMACIÓN** (D2) |
| B3 | Cuenta sin teléfono y sin forma de añadirlo | Cuentas sin teléfono | **DEMOSTRADO EN CÓDIGO** |
| B4 | Disponibilidad del alta en DEV (flag, versión, dependencias) | Todas, tras resolver B1 y B2 | **PENDIENTE DE CONFIRMACIÓN**; antecedente de 503 |

### Causas desconocidas

- Origen y causa de los tres 503 (§9).
- Valor actual de `RescuerEnrollment.Enabled` y de la versión efectiva en cada instancia.
- Si la cuenta de prueba está activa, es institucional, tiene teléfono E.164 o un grant previo o revocado (HANDOFF:723: un grant revocado no se reactiva desde móvil; `false/null` no distingue falta de grant de flag apagado).
- APK instalado actualmente en cada dispositivo. El APK local existente tiene SHA-256 con prefijo `b9a778a696f3` (2026-12-05 12:37, hora del PC); no coincide con los prefijos documentados `599ADCB5` (INTEG:532), `B81C29D5` (INTEG:509), `0a4f2874` ni `351ce365` (INTEG:400).
- Orden en que el backend evalúa flag, cuenta, teléfono y versión.

---

## 5. Tabla de hallazgos P0–P3

**Criterio:** P0 riesgo crítico de seguridad/integridad · P1 bloquea el flujo principal · P2 defecto funcional relevante · P3 mejora o problema menor. **No hay P0.**

| ID | P | Hallazgo | Evidencia |
|---|---|---|---|
| RE-01 | P1 | No hay ruta de inscripción en producción | CÓDIGO |
| RE-02 | P1 | Reglas sin fuente autorizada; lo mostrado no está ligado a ninguna versión del servidor | CÓDIGO + PENDIENTE |
| RE-03 | P1 | Teléfono obligatorio sin forma de añadirlo; «Ir a Perfil» sin salida | CÓDIGO |
| RE-04 | P2 | Perfil llama `GET users/me` en el hilo principal | CÓDIGO (llamada) + HIPÓTESIS (efecto) |
| RE-05 | P2 | La marca local `activado` presenta como repartidor sin confirmación | CÓDIGO |
| RE-06 | P2 | Sesión expirada: el flujo queda sin acción ni redirección | CÓDIGO |
| RE-07 | P2 | La aceptación nunca se registra; Perfil describe una versión y una reaceptación inexistentes | CÓDIGO |
| RE-08 | P2 | Diagnóstico insuficiente para atribuir fallos | CÓDIGO |
| RE-09 | P2 | Flujo completo sin seguimiento en Git | `git status` |
| RE-10 | P3 | El bloqueo aparece al final, sin acción y ocultando el requisito de teléfono | CÓDIGO |
| RE-11 | P3 | Toques ignorados en silencio y botones activos durante la espera | CÓDIGO |
| RE-12 | P3 | Pérdida de datos y estado al navegar o recrear | CÓDIGO + HIPÓTESIS |
| RE-13 | P3 | `PATCH` por reflexión sin verificar en Android (riesgo para corregir RE-03) | HIPÓTESIS |
| RE-14 | P3 | Pruebas y métodos heredados que dan una cobertura engañosa | CÓDIGO |
| RE-15 | P3 | Normalización de 10 dígitos a `+521…` sin confirmar | PENDIENTE |
| RE-16 | P3 | Fallo del almacén cifrado al guardar sin captura | HIPÓTESIS |

### RE-01 · P1 · Sin ruta de inscripción en producción
- **Justificación:** bloquea el flujo principal para todas las cuentas.
- **Síntoma:** mensaje de inscripción no disponible al finalizar el paso 2.
- **Causa:** los tres cerrojos de §3. **DEMOSTRADO EN CÓDIGO**
- **Ubicación:** `RescuerFlowHost.completar` (`:288-295`), `AuthGraph.altaRescatista` (`:143-147`), `AltaRescatista.mostrarReglas` (`:62-68`), `UsersApi.enviarAltaFixture` (`:114-118`).
- **Evidencia:** `T/AltaRescatistaTest.kt:34` y `:57-65` fijan este comportamiento (**DEMOSTRADO POR PRUEBA EXISTENTE**).
- **Reproducción:** cuenta con elegibilidad `false` → «Quiero repartir» → aceptar → «Comenzar» → cualquiera de los dos botones.
- **Consecuencia:** nadie puede activarse; sin elegibilidad no se puede aceptar pedidos.
- **Dependencias:** RE-02; flag DEV.
- **Corrección funcional:** proveedor de producción del par autorizado y envío habilitado solo con ese par, conservando consentimiento ligado a texto y versión, verificación previa y confirmación por `GET`.
- **Riesgo de regresión:** enviar con versión no autorizada; habilitar sin confirmación; duplicar `POST`.
- **Pruebas:** matriz §10, casos 3, 4, 13, 14, 15, 17.
- **A modificar:** `AuthGraph.kt`, `RescuerFlowHost.kt`, `AltaRescatista.kt`, `UsersApi.kt`, `MainScaffold.kt`.
- **Conservar:** sin `academic-v1` por defecto; sin reintento de `POST`; mensaje actual cuando no haya par válido.

### RE-02 · P1 · Reglas sin fuente autorizada
- **Justificación:** sin ellas no hay alta legítima; enviar una versión supuesta registraría una aceptación falsa.
- **Síntoma:** la persona marca la casilla sobre un texto que no está asociado a ninguna versión del backend.
- **Causa:** no hay catálogo ni par autorizado (D2). La casilla menciona «amonestaciones y suspensión del perfil» (`RescuerReglas.TEXTO_ACEPTACION`, `M/data/rescuer/RescuerModels.kt:17-21`) y las tres tarjetas no describen suspensión.
- **Ubicación:** `RescuerRulesScreen.kt:175-228`; `RescuerFlowHost.kt:281`.
- **Evidencia:** C2:1212, 1242, 1260; HANDOFF:723, 807; `specs/FT-13-backend-20/spec.md:43` (R3).
- **Reproducción:** abrir la pantalla de reglas en cualquier build de producción.
- **Consecuencia:** imposible demostrar qué aceptó la persona.
- **Dependencias:** Producto y Backend (texto canónico, versión, entrega, cambios de versión).
- **Corrección funcional:** mostrar exactamente el texto autorizado y enviar su versión emparejada. No validar menos ni inventar versión.
- **Riesgo:** desajuste texto/versión; tras 409 hay que obtener un par nuevo, no probar valores.
- **Pruebas:** casos 3, 4, 5, 10.
- **A modificar:** el proveedor nuevo, `RescuerFlowHost.kt`; `RescuerRulesScreen.kt` solo para mostrar el texto autorizado (ya acepta `textoReglasFixture`).
- **Conservar:** diseño de Frame207. Sustituir las tarjetas por texto plano sería un cambio visual que requiere aprobación (§14).

### RE-03 · P1 · Teléfono obligatorio sin forma de añadirlo
- **Justificación:** bloquea por completo el flujo para las cuentas sin teléfono.
- **Síntoma esperado tras resolver RE-01:** «Tu cuenta necesita un teléfono válido…» + «Ir a Perfil», y en Perfil no se puede editar.
- **Causa:** registro opcional; `UsersApi.actualizarPerfil` (`:60-84`) sin llamadores de producción; la fila «Datos Personales y WhatsApp» no tiene `onClick` (`M/ui/screens/perfil/PerfilScreen.kt:794-799`). **DEMOSTRADO EN CÓDIGO**
- **Evidencia:** INTEG:376 y `specs/FT-12-integracion-backend/tasks.md:105` registran la edición como pendiente; `specs/FT-13-backend-20/spec.md:41-42` (R1, R2) la especifica.
- **Reproducción:** registrar sin teléfono; hoy RE-01 impide llegar al aviso.
- **Consecuencia:** cuenta permanentemente no inscribible desde la app.
- **Dependencias:** D1 (transporte `PATCH`).
- **Corrección funcional:** edición mínima del teléfono en Perfil según R1/R2, con relectura tras resultado incierto y retorno al alta sin enviar nada.
- **Riesgo:** inferir prefijos; borrar el teléfono; dar por guardado un `PATCH` incierto.
- **Pruebas:** casos 1, 2; `PATCH` real en Android.
- **A modificar:** `PerfilScreen.kt`, `MainScaffold.kt`, `RescuerFlowHost.kt`, `UsersApi.kt`, `EnverHttp.kt`.
- **Conservar:** diseño de Perfil; texto exacto de la fila salvo aprobación.

### RE-04 · P2 · `GET users/me` en el hilo principal desde Perfil
- **Justificación:** la pantalla a la que remite el alta probablemente no muestra datos del servidor.
- **Síntoma esperado:** «Sin teléfono registrado» y «Revisa tu conexión para actualizar el perfil.» aunque haya red.
- **Causa:** `LaunchedEffect` llama `usersApi.me(token)`, bloqueante, sin `Dispatchers.IO` (`PerfilScreen.kt:192-204`) (**DEMOSTRADO EN CÓDIGO**). Que Android lance `NetworkOnMainThreadException` y `EnverHttp.kt:281-282` la convierta en fallo de red es **HIPÓTESIS** de ejecución (no se encontró configuración de `StrictMode` que lo altere; no se observó en dispositivo).
- **Reproducción:** abrir Perfil con una cuenta que tenga teléfono.
- **Consecuencia:** la persona no puede comprobar si tiene teléfono.
- **Dependencias:** ninguna.
- **Corrección:** ejecutar la lectura en IO y aplicar solo si la sesión sigue vigente.
- **Riesgo:** aplicar respuesta de una cuenta anterior.
- **Pruebas:** verificación en dispositivo; prueba de que el despacho no usa el hilo principal.
- **A modificar:** `PerfilScreen.kt`. **Conservar:** mensajes y diseño.

### RE-05 · P2 · La marca local presenta como repartidor sin confirmación
- **Justificación:** estado de UI incoherente con el servidor. No es P0: `accept` hace `GET rescuer-status` y exige `true` (`M/data/pedido/ApiPedidoSolicitanteRepository.kt:541-549`).
- **Síntoma:** HOME de repartidor y en Perfil «Activo», «Rol Repartidor» aunque el servidor diga `false`, no responda o no se haya consultado.
- **Causa:** `RescuerFlowHost.kt:159, 211, 240` navegan por `estado.activado`; ninguna ruta lo vuelve `false`; Perfil solo lee el almacén (`PerfilScreen.kt:220-230, 723-785`); la nota dice «Tu activación y datos se conservan cifrados en este dispositivo» (`:993`). En HOME, «Nivel 1 · Repartidor» es fijo (`M/ui/screens/rescuer/RescuerHomeScreen.kt:409`) y el interruptor «En guardia» funciona sin elegibilidad (`:374-395`). La primera visita también muestra un nivel (`RescuerFirstVisitScreen`). **DEMOSTRADO EN CÓDIGO**
- **Atenuante:** HOME muestra «Elegibilidad: deshabilitada/desconocida» (`:416-431`).
- **Reproducción:** dispositivo con marca `activado` previa y servidor que devuelve `false`. Que existan instalaciones con marcas creadas sin servidor por la versión FT-08 (`specs/FT-08-flujo-repartidor/spec.md:23, 87`) es **HIPÓTESIS**.
- **Consecuencia:** la persona cree estar activada y descubre lo contrario al aceptar.
- **Dependencias:** decisión de Producto sobre qué mostrar con `false` y con desconocido.
- **Corrección:** que «activo» dependa de la elegibilidad del servidor; la marca local solo como caché sin afirmaciones.
- **Riesgo:** expulsar de HOME con una entrega en curso ante un fallo transitorio; perder datos bancarios locales.
- **Pruebas:** caso 17 y persistencia con `false`/desconocido.
- **A modificar:** `RescuerFlowHost.kt`, `PerfilScreen.kt`, `RescuerHomeScreen.kt`. **Conservar:** `false` ≠ desconocido; datos locales.

### RE-06 · P2 · Sesión expirada sin salida propia
- **Justificación:** el token dura 900 s sin renovación (C2:160); es una situación normal.
- **Síntoma:** «Vuelve a iniciar sesión para continuar.» sin botón y sin ir a Login.
- **Causa:** expiración local → `esVigente` falso → `SesionNoVigente` (`RescuerFlowHost.kt:137-141, 213-216`); `verificar` excluye ese resultado (`:263`); `onSesionRechazada` solo se llama ante 401 (`:174-180`). `altaRescatista` se captura una vez (`MainScaffold.kt:104`). **DEMOSTRADO EN CÓDIGO**
- **Atenuante:** reiniciar la app o cerrar sesión desde Perfil permite recuperarse (`M/navigation/AppNavHost.kt:55`). En HOME el efecto visible depende del estado previo.
- **Reproducción:** permanecer en la app más de la vigencia y entrar al flujo.
- **Dependencias:** decisión UX de redirección.
- **Corrección:** usar la recuperación existente (`AppNavHost.kt:99-101`) cuando la sesión ya no exista.
- **Riesgo:** cerrar una sesión nueva por un resultado antiguo.
- **Pruebas:** caso 8 con expiración local.
- **A modificar:** `RescuerFlowHost.kt`. **Conservar:** control por generación; 403 no cierra sesión.

### RE-07 · P2 · Aceptación sin registro y texto de versiones engañoso
- **Justificación:** la interfaz afirma un control de versiones que no existe.
- **Síntoma:** «Versión aceptada: —» / «sin registro» y «Versión vigente del catálogo: 1… volverás a aceptar al entrar al flujo».
- **Causa:** `versionReglasAceptada` y `reglasAceptadasEnMillis` solo se escriben al deserializar (`KeystoreRescuerStore.kt:71-72`); el alta confirmada no los asigna (`RescuerFlowHost.kt:189-194`). `requiereNuevasReglas()` (`RescuerModels.kt:35-36`) no tiene llamadores de producción. `RescuerReglas.VERSION = 1` no tiene relación con `rulesVersion`. Textos en `PerfilScreen.kt:761, 895-908`. **DEMOSTRADO EN CÓDIGO**
- **Reproducción:** perfil con marca `activado` → «Reglas del repartidor».
- **Dependencias:** D2; decidir si la versión aceptada se guarda localmente (un `true` del servidor no prueba qué se consintió, `spec.md:44`).
- **Corrección:** registrar el par solo cuando la aceptación propia se confirme; no anunciar reaceptación sin mecanismo.
- **Riesgo:** atribuir una versión a un grant previo.
- **Pruebas:** guardado tras confirmación propia; no guardado en recuperación por `GET`.
- **A modificar:** `RescuerModels.kt`, `KeystoreRescuerStore.kt`, `RescuerFlowHost.kt`, `PerfilScreen.kt`. **Conservar:** formato legible de entradas ya guardadas.

### RE-08 · P2 · Diagnóstico insuficiente
- **Justificación:** impide resolver un nuevo 503 con evidencia.
- **Síntoma:** `EnverUsers` registra `op=GET|POST`, no la operación ni la ruta.
- **Causa:** `EnverHttp.kt:196, 277` interpolan el método; correlación `DESACTIVADO` (`ProblemasHttp.kt:269-278`, D4); no se conserva `traceId` ni el `code` salvo en conflictos 409 (`:130-133`); el bloqueo local no registra nada. **DEMOSTRADO EN CÓDIGO**
- **Reproducción:** cualquier llamada con el APK del árbol actual.
- **Consecuencia:** un log nuevo sería menos identificable que la evidencia histórica, que sí mostraba rutas (INTEG:401).
- **Dependencias:** D4 (formato y canal de correlación).
- **Corrección:** registrar nombre de operación y `code` acotado a una lista conocida; correlación tras D4.
- **Riesgo:** filtrar cuerpos, tokens o datos personales.
- **Pruebas:** ampliar `SecurityLogsTest` y `EnverHttpWireTest`.
- **A modificar:** `EnverHttp.kt`, `ProblemasHttp.kt`. **Conservar:** nunca cuerpo ni credenciales.

### RE-09 · P2 · Flujo sin seguimiento en Git
- **Justificación:** riesgo de pérdida y de que revisión o CI no vean el código analizado.
- **Evidencia:** `git status --short --untracked-files=all` marca `??` en `M/data/rescuer/*`, `M/ui/screens/rescuer/*`, `UsersApi.kt`, `ProblemasHttp.kt`, `AltaRescatistaTest.kt`, `UsersApiContractTest.kt`, `ProblemasHttpTest.kt`, `Rescuer*Test.kt`, entre otros.
- **Reproducción:** ejecutar el comando.
- **Consecuencia:** no hay historial ni punto de retorno; `git log` de esos archivos está vacío.
- **Dependencias:** autorización humana para commit y PR.
- **Corrección:** versionar el árbol revisado (con escaneo de secretos) antes de implementar la Fase 2.
- **Riesgo:** incluir archivos locales o secretos.
- **Pruebas:** CI sobre la rama. **A modificar:** ninguno. **Conservar:** todos los cambios locales; no usar `git clean` ni `reset`.

### RE-10 · P3 · Bloqueo tardío y poco informativo
- **Justificación:** agrava la experiencia de RE-01; no es causa propia.
- **Síntoma:** se puede teclear titular y CLABE y después se informa que no hay inscripción; no hay botón de acción; no se advierte que también faltará teléfono.
- **Causa:** la comprobación ocurre solo al finalizar (`:288-295`) y antes de cualquier lectura de perfil; `AvisoAlta` no ofrece acción para ese resultado (`:302-307`). **DEMOSTRADO EN CÓDIGO**
- **Reproducción:** §3.
- **Dependencias:** Producto (si se adelanta el aviso). La spec vigente decidió que finalizar el paso 2 es la acción de alta (INTEG:540).
- **Corrección:** distinguir en diagnóstico «sin configuración» de «error del servidor»; cualquier aviso adelantado se propone aparte.
- **Riesgo:** contradecir la decisión firmada. **Pruebas:** UI del paso 2.
- **A modificar:** `RescuerFlowHost.kt`. **Conservar:** textos y pantallas.

### RE-11 · P3 · Toques ignorados
- **Síntoma:** botones del paso 2 que parecen no hacer nada.
- **Causa:** `completar` retorna sin aviso nuevo (`:289`); `RescuerBankScreen` no recibe estado de ocupado y sus botones siguen habilitados (`:271-301`); `mensajeError` no se usa desde el host (`:71, 109-117`). Además, tras un rechazo la marca de reglas se descarta (`RescuerFlowHost.kt:220`) y se ofrece «Revisar reglas». **DEMOSTRADO EN CÓDIGO**
- **Justificación:** sí hay un mensaje visible debajo; menor.
- **Reproducción:** con fixture, tocar durante la espera de `Retry-After`. **Dependencias:** ninguna.
- **Corrección:** reflejar ocupado/espera usando estados existentes (propuesta mínima, requiere aprobación visual).
- **Riesgo:** bloquear permanentemente si no se libera. **Pruebas:** UI, caso 15.
- **A modificar:** `RescuerFlowHost.kt`, `RescuerBankScreen.kt`. **Conservar:** guardas actuales.

### RE-12 · P3 · Pérdida de datos y estado
- **Demostrable** (**DEMOSTRADO EN CÓDIGO**): campos bancarios en `remember` simple (`RescuerBankScreen.kt:74-77`), se pierden al volver; `selectedSection`/`modoInicio` no son `saveable` (`MainScaffold.kt:90-91`); si se omite o no se confirma el alta, los datos bancarios tecleados no se guardan. INTEG:542 registra como decidido que el borrador no se conserve entre pantallas.
- **Potencial** (**HIPÓTESIS**): al recrear la actividad se crea otro `AltaRescatista` y se pierden espera, conciliación pendiente y versiones rechazadas; al salir de la pestaña con un `POST` en vuelo, el host pierde el resultado y los datos bancarios, y al volver puede ver `EnCurso` sin texto, recuperable con «Verificar elegibilidad». No permite un `POST` sin nuevo `GET` y consentimiento.
- **Justificación:** el servidor sigue siendo recuperable.
- **Reproducción:** navegar o recrear en cada paso. **Dependencias:** decisión de conservación.
- **Corrección:** conservar solo lo aprobado; no persistir consentimiento ni CLABE en estado guardado sin cifrar.
- **Riesgo:** persistir datos sensibles. **Pruebas:** caso 16, recreación.
- **A modificar:** `MainScaffold.kt`, `RescuerFlowHost.kt`. **Conservar:** consentimiento no persistido.

### RE-13 · P3 · `PATCH` sin verificar en Android
- **Causa posible** (**HIPÓTESIS**): `HttpURLConnection` rechaza `PATCH`; se intenta reflexión sobre el campo `method` (`EnverHttp.kt:305-335`). El propio comentario dice que la escritura en red queda pendiente de verificación en dispositivo. Si fallara, el cliente lo reporta como fallo de red, no como éxito.
- **Justificación:** hoy no tiene consumidores; pasa a ser crítico al corregir RE-03.
- **Reproducción:** no disponible sin dispositivo y fixture. **Consecuencia:** el teléfono podría no guardarse.
- **Dependencias:** D1; aprobación de cualquier dependencia nueva.
- **Corrección:** probar el wire en Android o adoptar un transporte aprobado.
- **Riesgo:** cambiar el transporte común. **Pruebas:** instrumentada con servidor local.
- **A modificar:** `EnverHttp.kt` / transporte de perfil. **Conservar:** no seguir redirecciones.

### RE-14 · P3 · Cobertura engañosa
- `T/RescuerEstadoTest.kt:138` reimplementa en la propia prueba la regla `activado → HOME`; no ejercita `RescuerFlowHost` y consolida el comportamiento local de RE-05.
- `UsersApi.rescuerStatus` (`:104`) e `inscribirRescatista` (`:166`) usan mapeo tolerante y no tienen consumidores en el flujo; `UsersApiContractTest` los cubre, no el recorrido real.
- Las pruebas de alta usan `paraAltaFixture`: validan una configuración que producción no tiene.
- **DEMOSTRADO EN CÓDIGO.** **Justificación:** riesgo de interpretar verde como flujo operativo. **Corrección:** pruebas sobre las funciones reales y de UI; retirar o señalar lo heredado en un slice aprobado. **Riesgo:** bajo. **A modificar:** pruebas citadas, `UsersApi.kt`.

### RE-15 · P3 · Prefijo `+521`
- `M/data/AuthRepository.kt:254-264` convierte 10 dígitos en `+521` + número. Pasa la validación E.164 del contrato; **PENDIENTE DE CONFIRMACIÓN** que sea el número correcto para WhatsApp y backend. La spec de edición prohíbe inferir prefijos (`spec.md:41`). **Reproducción:** registrar con 10 dígitos. **Consecuencia posible:** teléfono aceptado pero erróneo. **Corrección:** decisión de Producto. **Riesgo:** datos existentes. **Pruebas:** `AuthRegistroTelefonoTest`.

### RE-16 · P3 · Excepción del almacén al guardar
- `RescuerFlowHost.kt:145-224` tiene `try/finally` sin `catch`; `KeystoreRescuerStore.save` (`:41-48`) cifra y hace `commit()` en el hilo principal sin captura (el interruptor de guardia hace lo mismo, `RescuerHomeScreen.kt:379`). Un fallo de Keystore podría cerrar la app. **HIPÓTESIS**, no observado. **Corrección:** capturar y mantener la verdad del servidor. **Pruebas:** almacén que lanza al guardar.

---

## 6. Matriz de archivos, funciones y responsabilidades

| Archivo | Símbolos | Responsabilidad | Hallazgos |
|---|---|---|---|
| `M/ui/components/navigation/MainScaffold.kt` | `altaRescatista` (104), `modoInicio` (91), host (286-297) | Contenedor e inyección | RE-01, 06, 12 |
| `M/data/AuthGraph.kt` | `altaRescatista` (143-147), `inicializar` (170-195) | Composición de dependencias | RE-01 |
| `M/ui/screens/rescuer/RescuerFlowHost.kt` | `prepararFinalizacionAlta` (55-60), `ejecutar` (135-226), `completar` (288-295), `mensajeAlta` (71-85) | Máquina de pasos | RE-01, 05, 06, 07, 10, 11, 12, 16 |
| `M/ui/screens/rescuer/RescuerRulesScreen.kt` | `RescuerRulesScreen` (57-272) | Paso 1 | RE-02 |
| `M/ui/screens/rescuer/RescuerBankScreen.kt` | campos (74-77), botones (271-301) | Paso 2 | RE-11, 12 |
| `M/data/rescuer/AltaRescatista.kt` | `mostrarReglas`, `decidirConsentimiento`, `inscribir`, `leer`, `operar` | Orquestación y guardas | RE-01 |
| `M/data/remote/UsersApi.kt` | `me`, `actualizarPerfil`, `activarRol`, `leerElegibilidadAlta`, `enviarAltaFixture` | Cliente de usuarios | RE-01, 03, 14 |
| `M/data/remote/EnverHttp.kt` | petición, `fijarMetodo` | Transporte | RE-08, 13 |
| `M/data/remote/ProblemasHttp.kt` | `de`, `ConflictoHttp`, `RecuperacionHttp` | Errores y esperas | RE-08 |
| `M/data/session/SessionManager.kt` | `capturarOperacion`, `sesionActual` (150-160), `invalidarPorHttp` | Sesión y generaciones | RE-06 |
| `M/data/rescuer/RescuerModels.kt` | `RescuerReglas`, `EstadoPerfilRepartidor` | Modelo local | RE-07 |
| `M/data/rescuer/KeystoreRescuerStore.kt` | `load`, `save` | Persistencia cifrada por cuenta; no se borra al cerrar sesión | RE-05, 07, 16 |
| `M/ui/screens/rescuer/RescuerHomeScreen.kt` | guardia, nivel, elegibilidad | HOME de repartidor | RE-05 |
| `M/ui/screens/perfil/PerfilScreen.kt` | lectura de perfil, tarjeta, filas, diálogos | Perfil | RE-03, 04, 05, 07 |
| `M/data/pedido/ApiPedidoSolicitanteRepository.kt` | `verificarParaAccept` (449-) | Gate de `accept` por servidor | — (conservar) |
| `M/navigation/AppNavHost.kt` | inicio por sesión, `onSesionAltaRechazada` | Navegación | RE-06 |
| `M/ui/screens/auth/RegisterScreen.kt`, `M/data/remote/AuthApi.kt`, `M/data/AuthRepository.kt` | teléfono opcional | Registro | RE-03, 15 |

---

## 7. Tabla de contratos HTTP y diferencias

**Precedencia:** C2 (commit `65301218…`) es el vigente según INTEG:386-396; C1 (`95ee6f11…`) y `GuiaEnver/` son antecedentes. En las secciones Markdown de estas cuatro operaciones y de `GET users/me`, la comparación C1→C2 solo mostró cambios en la línea de estado (p. ej. enrollment: «IMPLEMENTED · Listo para móvil: No» → «READY_WITH_CONDITION · FLAG_Y_DISPONIBILIDAD_GENERAL_NO_CONFIRMADOS»). Los JSON de ambas versiones no se compararon campo a campo. Ningún estado «READY» significa verificado en DEV (`NO_E2E_DEV_VERIFICADO`).

Origen en la app: el HTTPS de DEV que C2:3 declara como origen público oficial. Cabeceras: `Content-Type: application/json; charset=utf-8`, `Accept: application/json`, `Authorization: Bearer …` (`EnverHttp.kt:221-229`). Conexión y lectura 10 s (`:213-214, 347`). Sin redirecciones automáticas (`:217`).

| Operación | Body / obligatorios | Éxito contractual | Errores contractuales | Uso en la app | Reintentos | Efecto local |
|---|---|---|---|---|---|---|
| `GET /api/v1/users/me` (C2:254) | sin body | 200 `ProfileResponse` (`phone` nullable) | 400, 401, 403, 500, 503 | Preflight del alta (`UsersApi.kt:111`); Perfil; hidratación | Ninguno automático | Vincula el ID del perfil a la sesión |
| `PATCH /api/v1/users/me` (C2:302) | ≤4096 B; al menos un campo; `phone` E.164, `null` borra | 200 `ProfileResponse` | 400, 401, 403, 413, 415, 500, 503 | **Sin llamadores** (`UsersApi.kt:60-84`); no valida formato localmente | — | — |
| `GET /api/v1/users/me/rescuer-status` (C2:1167) | sin body | 200 `{rescuerEnabled, rescuerLevel}`; flag apagado → `false`/`null` | 400, 401, 403, 500, 503 | Al entrar, antes y después del alta, antes de `accept` | Un `GET` diferido tras `POST` incierto; después manual | `true` → `activado` local; `false`/desconocido solo en memoria |
| `POST /api/v1/users/me/rescuer-enrollment` (C2:1209) | ≤4096 B; `acceptedRules:true`, `rulesVersion` 1–64 ASCII | 200 `RescuerStatus` | ver tabla siguiente | **Solo con fixture** (`UsersApi.kt:114-118`) | **Nunca automático** | Ninguno sin `GET` posterior `true` |
| `PUT /api/v1/users/me/active-role` (C2:1104) | `activeRole` = `Solicitante`\|`Rescatista` | 200 `ProfileResponse` | 400, 401, 403, 413, 415, 500, 503 | **Sin llamadores** (`UsersApi.kt:88-101`) | — | — |

`active-role` es preferencia de interfaz y **no concede** permiso de repartidor (C2:1107): no es un bloqueador del alta.

### Errores del alta (rama alcanzable solo con fixture)

El contrato usa `authentication_failed`; **no** se encontró un código `unauthorized`.

| HTTP / `code` | Tratamiento en la app (**DEMOSTRADO EN CÓDIGO**) | Mensaje / acción | Observación |
|---|---|---|---|
| 400 `validation_failed` | `Rechazado` por HTTP | «Revisa los datos…» | `code` no se interpreta; no hay campo que corregir en el alta |
| 401 `authentication_failed` | Cierra la sesión vigente | Va a Login | Correcto |
| 403 `forbidden` | Conserva sesión | «Tu cuenta no está habilitada para esta acción.» | No explica cuenta inactiva o no institucional |
| 409 `rescuer_phone_required` | Reconocido por `code` | Mensaje de teléfono + «Ir a Perfil» | Salida inexistente (RE-03) |
| 409 `rescuer_rules_version_conflict` | Reconocido; bloquea esa versión en la instancia | «Revisar reglas» | Sin forma de obtener otro par |
| 413 / 415 | Validación | Mensajes de tamaño/formato | — |
| 429 `rate_limited` | Espera `Retry-After` numérico o 5 s (D3); sin `POST` posterior | «Espera N s…» | Cabecera no numérica → 5 s |
| 500 / 503 `temporarily_unavailable` | Resultado incierto: espera y `GET` | Si `false`: mensaje del fallo; si `GET` falla: desconocido | Correcto |
| Sin respuesta / 201 / cuerpo ilegible | Igual que incierto | «No pudimos confirmar la respuesta…» u otro | 201 no cuenta como éxito |

| Capacidad pedida | Estado |
|---|---|
| Distinguir configuración local, validación, autenticación, conflicto y disponibilidad | Sí, por resultado interno; la diferencia local/servidor es solo de redacción (§3) |
| Respetar `Retry-After` | Sí, solo segundos numéricos (`EnverHttp.kt:245-250`); la espera vive en memoria |
| No reintentar escrituras | Sí en la lógica de la app |
| Confirmar por `GET` | Sí (`AltaRescatista.kt:123-133`) |
| `POST` correcto y `GET` fallido | Queda desconocido; solo permite verificar |
| Éxito sin confirmación | No se concede alta nueva; la marca local anterior sí persiste (RE-05) |

### Diferencias entre contrato, documentación y app

- Teléfono: obligatorio para el alta (C2:1212); opcional en registro; sin edición.
- Reglas: el contrato exige `rulesVersion` coincidente con el runtime; no existe fuente.
- Notas históricas (`Memoria.md:224`) describen `RescuerFlowHost.enviarInscripcion()`; ese símbolo ya no existe. Son historia, no el estado actual.
- No se detectó discrepancia de método, ruta o nombres de campo entre `UsersApi` y C2 en estas operaciones.

---

## 8. Análisis de reglas y teléfono obligatorio

### Reglas

- Hoy coexisten tres cosas sin relación: tarjetas fijas en pantalla, constante local `VERSION = 1` y `rulesVersion` del servidor.
- Un producto mínimo viable necesita **un solo par** (texto canónico, versión) por entorno, aprobado, y un mecanismo de entrega. Opciones a decidir (no existe ninguna hoy): configuración de build por entorno con texto versionado en la app, o un servicio de reglas que Backend tendría que definir. No se propone ni se inventa ninguna ruta.
- No se debe retirar la validación, inventar versión ni afirmar una aceptación sobre un texto distinto del enviado.

### Teléfono

| Pregunta | Respuesta | Etiqueta |
|---|---|---|
| ¿Obligatorio al registrarse? | No; campo opcional (`RegisterScreen.kt:544-545, 556-563`; se omite si está vacío) | CÓDIGO / PRUEBA (`T/AuthRegistroTelefonoTest.kt:133, 147`) |
| Validación en la app | Hasta 10 dígitos en el campo (`RegisterScreen.kt:367-370`); 10 dígitos → `+521…`, o `+` con 2–15 dígitos (`AuthRepository.kt:254-264`) | CÓDIGO |
| Formato del contrato | E.164: `+`, primer dígito 1–9, 3–16 caracteres (C2:334) | CÓDIGO |
| Validación en el alta | `\+[1-9][0-9]{1,14}`, sin normalizar (`AltaRescatista.kt:111, 196`) | PRUEBA (`T/AltaRescatistaTest.kt:272`) |
| ¿Qué se guarda localmente? | La identidad no incluye teléfono (`AuthRepository.kt:170-174`) | CÓDIGO |
| Endpoint de actualización | `PATCH /api/v1/users/me` | CÓDIGO (contrato) |
| ¿Hay interfaz de edición? | No; Perfil solo muestra | CÓDIGO |
| Ausente / inválido / sin sincronizar | Ausente o inválido → `TelefonoInvalido`; lectura fallida → `Rechazado`/`PerfilNoVerificado`, distinto de ausente. No hay copia local que sincronizar | CÓDIGO |
| Omitir banco y no tener teléfono | Hoy: mensaje de inscripción no disponible (el teléfono ni se consulta). Con envío habilitado: se bloquea por teléfono. La CLABE no es requisito (HANDOFF:723) | CÓDIGO |
| `rescuer_phone_required` | Reconocido y explicado, pero la acción no resuelve | CÓDIGO |

**Conclusión:** es un bloqueador independiente. Solución funcional necesaria (sin implementarla): edición de teléfono según R1/R2 de FT-13, lectura de Perfil fuera del hilo principal y regreso al alta sin envío automático.

---

## 9. Análisis de los 503 históricos

### Hechos (**EVIDENCIA HISTÓRICA DE DEV**, INTEG:400-403 y 489)

- Oppo CPH2205, app 1.0/1, APK instalado con prefijo `351ce365`, distinto del local de entonces (`0a4f2874`).
- 2026-12-04, **hora del dispositivo, zona sin confirmar**: `GET rescuer-status` 200 a las 14:34:25.611 (cuerpo no observado).
- Tres veces `GET users/me` 200 seguido de `POST rescuer-enrollment` **503**: 14:34:29.692, 14:34:33.021 y 14:36:09.845.
- Sin cuerpo enviado ni recibido, cabeceras, `code`, `traceId` ni lectura de estado posterior.
- `GET /health` 200 desde un PC: solo prueba que el proceso responde.

En el repositorio no se encontraron otras trazas, logcat ni identificadores que permitan correlacionar.

### Relación con el bloqueo actual

Los 503 son respuestas a un `POST` que el árbol actual **no puede emitir** (RE-01). Son hechos distintos: resolver uno no resuelve el otro, y el aviso local no explica los 503. Una revisión anterior sustituyó el cableado y retiró un valor por defecto `academic-v1` en el método heredado (INTEG:530); **no está demostrado** qué envió el APK `351ce365`.

### Hipótesis (ninguna demostrada)

| H | Hipótesis | A favor | Límite |
|---|---|---|---|
| H1 | `RescuerEnrollment.Enabled` apagado | C2:1212: flag apagado → 503 | No se conoce el valor ni el cuerpo del status 200 |
| H2 | Dependencia o confirmación no disponible | Definición de `temporarily_unavailable` | Sin logs |
| H3 | 503 generado por CDN/ALB/borde | No hay `ProblemDetails` capturado | Los `GET` cercanos respondieron 200 |
| H4 | Configuración o digest distinto entre instancias | Hay dos instancias reportadas (`api-a`/`api-b`) | Tres de tres fallaron |
| H5 | Versión o teléfono incorrectos | — | El contrato asigna 409 a ambos; solo aplicaría si el backend no lo cumple |

Los intervalos (≈3 s y ≈97 s) son compatibles con toques repetidos; no está demostrado.

### Qué deben aportar Backend/Infra (sin secretos ni nuevas escrituras)

1. Zona horaria y desfase del dispositivo frente a los registros (con QA).
2. Para cada ventana: componente que emitió el 503 (CDN, ALB u origen) e instancia.
3. `code` y `traceId`/ID de correlación, por canal restringido.
4. Digest desplegado, valor de `RescuerEnrollment.Enabled` y versión de reglas efectiva en cada instancia, entonces y ahora.
5. Excepciones o fallos de dependencias del servicio de alta en esas ventanas.
6. Estado de la cuenta afectada (activa, institucional, teléfono presente sí/no, grant previo o revocado), sin exponer datos personales.
7. Orden de evaluación de flag, cuenta, teléfono y versión.

---

## 10. Estado real de pruebas y matriz de cobertura faltante

**Procedencia:** XML ya presentes en `app/build/test-results/testDebugUnitTest/`, con marcas 2026-12-05T18:37:40Z–18:38:03Z; total registrado 536 pruebas en 59 suites, 0 fallos. **No se ejecutaron en esta fase** y no prueban funcionamiento en un teléfono.

| Suite | Pruebas / fallos | Nivel |
|---|---|---|
| `AltaRescatistaTest` | 19 / 0 | Lógica + HTTP a loopback con fixture |
| `UsersApiContractTest` | 22 / 0 | Contrato con doble de transporte |
| `EnverHttpWireTest` | 28 / 0 | Wire JVM a loopback |
| `ProblemasHttpTest` | 19 / 0 | Clase aislada |
| `SessionManagerTest` | 23 / 0 | Clase aislada |
| `RescuerEstadoTest` / `RescuerAislamientoCuentaTest` | 10 / 0 · 12 / 0 | Modelo y almacén en memoria |
| `ValidacionBancariaTest` / `ValidacionEntradaTest` | 12 / 0 · 11 / 0 | Clase aislada |
| `AuthRegistroTelefonoTest` | 5 / 0 | Registro con doble |
| `ElegibilidadAceptarTest` | 7 / 0 | Clase aislada |
| `pedido.AcceptConSesionTest` / `pedido.Aceptar403YRecompensaTest` | 14 / 0 · 11 / 0 | Gate de `accept` |

No hay pruebas de interfaz Compose (`createComposeRule` no aparece). El único resultado instrumentado conocido es la plantilla (2026-12-03), ajena a este flujo.

**Ocultamiento por fixtures:** las pruebas de alta construyen `UsersApi.paraAltaFixture` y un par sintético; producción no tiene ninguno de los dos (RE-01, RE-14).

### Matriz futura (ningún caso se declara aprobado para el producto)

| # | Caso | Prueba existente | Demuestra | No demuestra | Prueba adicional |
|---|---|---|---|---|---|
| 1 | Sin teléfono | `AltaRescatistaTest:272`; `AuthRegistroTelefonoTest:133,147` | 0 `POST`; registro omite el campo | Salida para la persona | UI: aviso → editar → volver |
| 2 | Teléfono válido | `AltaRescatistaTest:100`; `AuthRegistroTelefonoTest:108,161` | Preflight pasa con fixture | Teléfono real aceptado; `PATCH` en Android | Wire `PATCH` instrumentado |
| 3 | Sin versión autorizada | `AltaRescatistaTest:28,57` | Cliente normal no envía | Mensaje en pantalla | UI del paso 2 |
| 4 | Con versión autorizada | `AltaRescatistaTest:68,100` (sintética) | Secuencia GET→GET→POST→GET | Par real ni proveedor de producción | Integración con el proveedor futuro |
| 5 | Reglas no aceptadas | `AltaRescatistaTest:28,231` | Sin consentimiento no hay `POST` | Casilla y botón reales | UI |
| 6 | Banco omitido | Sin prueba del callback; `ValidacionBancariaTest` solo valida campos | Validaciones | Que omitir complete el alta | UI + integración |
| 7 | 400 | Sin caso específico en `AltaRescatistaTest`; genérico en `ProblemasHttpTest` | Clasificación | Estado del flujo tras 400 | Caso en alta |
| 8 | Token inválido/expirado | `AltaRescatistaTest:324`; `SessionManagerTest` | 401 cierra sesión | UI ante expiración local (RE-06) | UI con reloj controlado |
| 9 | 403 | `AltaRescatistaTest:324` | Conserva sesión | Mensaje visible | UI |
| 10 | Conflicto de versión | `AltaRescatistaTest:85,251` | Bloquea la versión | Persistencia tras recrear; obtención de otro par | Recreación + proveedor |
| 11 | 429 + `Retry-After` | `AltaRescatistaTest:218` | Respeta plazo, sin `POST` | UI y recreación | UI |
| 12 | 503 | `AltaRescatistaTest:144,175,199` | Concilia sin repetir | Comportamiento de DEV | E2E autorizado |
| 13 | `POST` ok + `GET` confirma | `AltaRescatistaTest:68,100` | Habilita solo tras `GET` | UI de bienvenida real | UI + E2E |
| 14 | `POST` ok + `GET` falla | `AltaRescatistaTest:134,159,199` | Queda sin habilitar | Recuperación visible | UI |
| 15 | Doble toque | `AltaRescatistaTest:291` | `EnCurso`, un `POST` | Doble toque en Compose | UI |
| 16 | Cerrar y reabrir | `AltaRescatistaTest:100` (nueva instancia, misma sesión); aislamiento con almacén en memoria | Recuperación lógica | Muerte de proceso, Keystore real | Instrumentada |
| 17 | No mostrar habilitado sin confirmación | **Ninguna válida**; `RescuerEstadoTest` refleja lo contrario con marca local | — | Todo | UI de FlowHost y Perfil con `false`/desconocido |

---

## 11. Plan de corrección propuesto, ordenado por dependencias

Propuesta, no autorización. Cada slice requiere el ciclo SDD de `AGENTS.md` §3.

| Orden | Trabajo | Depende de | Hallazgos |
|---|---|---|---|
| 0 | Versionar el árbol actual con revisión de secretos | Autorización humana | RE-09 |
| 1 | Obtener decisiones e información de §12 | Producto, Backend, Infra | B2, B4 |
| 2 | Perfil: lectura en IO | — | RE-04 |
| 3 | Diagnóstico seguro (operación y `code`) | — (correlación: D4) | RE-08 |
| 4 | Coherencia con el servidor, sesión expirada y registro de aceptación | Decisión de Producto | RE-05, 06, 07 |
| 5 | Edición de teléfono y retorno al alta | D1 | RE-03, 13, 15 |
| 6 | Proveedor de reglas y envío en producción | D2 + flag confirmado | RE-01, 02 |
| 7 | Robustez del paso 2 y estado | Aprobación visual si aplica | RE-10, 11, 12, 16 |
| 8 | Pruebas de UI e integración; limpieza aprobada | Pasos 2–7 | RE-14 |
| 9 | Gate (`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`) y una ronda física autorizada con APK identificado | D5, QA | §15 |

Los pasos 2 y 3 no dependen de terceros. El 6 **no** debe adelantarse con un valor supuesto.

---

## 12. Decisiones e información que deben confirmar Producto/Backend

| # | Pregunta | Responsable | Bloquea |
|---|---|---|---|
| 1 | Texto canónico de reglas y su `rulesVersion` para DEV | Producto + Backend | RE-01, 02 |
| 2 | Cómo llega el par a la app y cómo se actualiza | Producto + Backend | RE-01, 02 |
| 3 | ¿`academic-v1` está autorizado en DEV? (hoy: no asumir) | Backend | RE-02 |
| 4 | `RescuerEnrollment.Enabled` y versión efectiva por instancia | Backend/Infra | B4 |
| 5 | Diagnóstico de los tres 503 (§9) | Backend/Infra + QA | B4 |
| 6 | Transporte aprobado para `PATCH` (D1) | Propietario | RE-03, 13 |
| 7 | Regla de prefijo telefónico | Producto + Backend | RE-15 |
| 8 | Qué mostrar con elegibilidad `false`/desconocida si hay marca local o entrega en curso | Producto | RE-05 |
| 9 | Si se conserva localmente la versión aceptada | Producto/Seguridad | RE-07 |
| 10 | Formato y canal de correlación (D4) | Backend + Seguridad | RE-08 |
| 11 | Cuenta de prueba institucional autorizada (activa, con teléfono, sin grant revocado) y APK/equipos para la ronda (D5) | QA/Backend | Verificación |
| 12 | Texto exacto que ve hoy la persona afectada y SHA-256 de su APK | Propietario | Confirmación de §3 |

---

## 13. Archivos que podrían modificarse (en una fase autorizada)

- `M/data/AuthGraph.kt`, `M/data/AuthRepository.kt` (solo RE-15)
- `M/data/rescuer/AltaRescatista.kt`, `RescuerModels.kt`, `KeystoreRescuerStore.kt`; proveedor de reglas nuevo
- `M/data/remote/UsersApi.kt`, `EnverHttp.kt`, `ProblemasHttp.kt`; transporte de `PATCH` según D1
- `M/ui/screens/rescuer/RescuerFlowHost.kt`, `RescuerHomeScreen.kt`; `RescuerRulesScreen.kt` y `RescuerBankScreen.kt` solo en lo funcional aprobado
- `M/ui/screens/perfil/PerfilScreen.kt`, `M/ui/components/navigation/MainScaffold.kt`, `M/navigation/AppNavHost.kt`
- `T/AltaRescatistaTest.kt`, `UsersApiContractTest.kt`, `EnverHttpWireTest.kt`, `RescuerEstadoTest.kt`, `security/SecurityLogsTest.kt`; pruebas nuevas de UI
- `app/build.gradle.kts` / catálogo de versiones **solo** si D1 o D2 lo exigen y se aprueba

## 14. Archivos y aspectos visuales que no deben tocarse

- Tema, colores, tipografía, espaciados, iconos y composición de Frame207, 208, 212, 213, 214 y Perfil (`M/ui/theme/`, `docs/ENVER_UI_BASELINE.md`; este baseline no inventaría los frames de repartidor, INTEG:374: tomar capturas antes de cambiar).
- Barra inferior, encabezado y estructura de navegación; sin rutas ni pestañas nuevas no aprobadas.
- Flujo de cancelación de pedidos (`RescuerCancelar*`), creación de pedido y `CreateOrderUiState`, mapa, cámara, permisos y manifest.
- Contratos y documentación de backend; `docs/CLAUDE_CODE_PROJECT_AUDIT.md`.
- Comportamientos: gate de `accept` por `GET` fresco; sin `POST` automático; parser estricto; guardas de sesión; exclusión del almacén de repartidor en copias de seguridad.

**Propuestas visuales mínimas que requieren aprobación aparte:** estado ocupado en los dos botones del paso 2 (RE-11); control de edición de teléfono (textos ya propuestos y pendientes en `spec.md:51`); presentación del texto autorizado de reglas (RE-02); texto honesto en la tarjeta de Perfil sin confirmación (RE-05, RE-07).

## 15. Criterios verificables de aceptación

1. Sin par autorizado: 0 `POST`, perfil no activado y causa identificable como local.
2. Con par autorizado y casilla marcada: exactamente `GET status` → `GET me` → 1 `POST` → `GET status`; el cuerpo lleva `acceptedRules:true` y la versión del texto mostrado.
3. Sin marcar, o si cambian texto/versión tras aceptar: 0 `POST`.
4. Cuenta sin teléfono: puede añadirlo desde la app; solo un 200 o un `GET` confirmatorio cambia lo mostrado; volver no envía el alta.
5. Perfil muestra el teléfono del servidor en un dispositivo con red.
6. Solo `GET rescuer-status` = `true` muestra bienvenida o «Activo»; con `false` o desconocido ninguna superficie afirma que la cuenta está habilitada, incluso con marca local previa.
7. 400/403: sin reintento ni cierre de sesión; 401 y expiración local: llega a Login sin cerrar sesiones nuevas.
8. 409 de teléfono o versión: la acción ofrecida permite resolverlo.
9. 429/503 con `Retry-After`: no hay petición de escritura antes del plazo ni automática al vencer.
10. `POST` correcto con `GET` fallido: estado desconocido y solo verificación.
11. Doble toque: un `POST`.
12. Cerrar y reabrir: el estado se recupera del servidor.
13. Los registros identifican operación y resultado sin tokens, teléfonos, datos bancarios ni cuerpos.
14. Gate de Gradle ejecutado con salida guardada.
15. E2E autorizado en dispositivo con APK identificado: `POST` 200 y `GET` posterior `true`; `accept` permitido para un pedido de otra cuenta.
16. Comparación visual humana sin cambios no aprobados.

---

## Verificación de esta fase

- Único archivo creado: `docs/RESCUER_ENROLLMENT_AUDIT.md`.
- Ejecutado: lectura de código, contratos, specs y XML existentes; `git status`, `git log`, `git ls-files`; hash del APK local ya existente.
- No ejecutado: compilación, pruebas, lint, dispositivo, red hacia DEV. Pendiente con autorización: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
- Límites: análisis estático; los efectos en ejecución están marcados como HIPÓTESIS; los JSON de contrato no se compararon campo a campo.
