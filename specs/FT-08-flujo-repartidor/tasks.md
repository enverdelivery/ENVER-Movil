# Tasks — FT-08 Flujo de repartidor

> Checklist plano con verificación real por tarea. Formato: `[x]` solo con `verif:` ejecutado.
> Aprobación de tareas: autorización de producto 2026-11-28 (encargo). **No** inventa revisores.

## Bloque 1 — Preparación SDD
- [x] T1.1 Inspección git/constitución/memoria/skills; rama `feat/rescuer-profile-flow` desde `origin/main` @ `6767222`; NewFrames untracked intactos. verif: `git status --short --branch` + `git log -1`
- [x] T1.2 Spec FT-08 (7 secciones + matriz endpoints + CA). verif: archivo `specs/FT-08-flujo-repartidor/spec.md`
- [x] T1.3 Plan FT-08 (archivos afectados/protegidos, wiring, stack). verif: `plan.md`
- [x] T1.4 Tasks FT-08. verif: este archivo
- [x] T1.5 Memoria: decisiones de producto (confirmadas vs pendientes backend). verif: entrada 2026-11-28
- [x] T1.6 README specs + CHECKLIST trazabilidad Fase A/B FT-08. verif: grep FT-08 en `specs/README.md` y `CHECKLIST_PR.md` §12

## Bloque 2 — Estructura (modelos, store, validación, 212/207/208/214)
- [x] T2.1 `RescuerModels` + `RescuerAccountKey` + tests clave. verif: `RescuerEstadoTest`/`RescuerAislamientoCuentaTest` (JVM, sin android.util.Base64)
- [x] T2.2 `RescuerStateStore` interfaz + `KeystoreRescuerStore` (cifrado, no clear en logout) + doble en memoria para tests. verif: tests aislamiento (132/0)
- [x] T2.3 `ValidacionBancaria` pura + `ValidacionBancariaTest`. verif: suite (checksum CLABE + trim)
- [x] T2.4 Pantallas 212/207/208/214 adaptadas (paleta ENVER, identidad real, UTTT/Tula-Tepeji, Nivel 1, sin Mateo/Tec). verif: compile OK 2026-11-28
- [x] T2.5 `RescuerFlowHost` máquina de pasos; activado solo en CTA 214. verif: `RescuerEstadoTest` transiciones
- [x] T2.6 Wiring `MainScaffold` + callback `HomeScreen.onQuieroRepartir` (visual intacto). verif: compile + diff Home/navbar
- [x] T2.7 `AuthGraph` fábricas store/repo. verif: compile
- [x] T2.8 Gates Bloque 2. verif: `compileDebugKotlin` BUILD SUCCESSFUL + `testDebugUnitTest` 132/0 (era 94)

## Bloque 3 — Home repartidor (213) + detalle
- [x] T3.1 Modelos `PedidoRepartidor` + `RescuerFeedFilter` + tests. verif: `RescuerFeedFilterTest`
- [x] T3.2 `RescuerRepository` demo (fixtures frame, etiqueta DEMO) + API stub sin red CAPEND. verif: tests repo
- [x] T3.3 `RescuerHomeScreen` (213): filtros, empty/loading/error, toggle demo/real, En guardia, sin header/navbar duplicados. verif: compile + tests lógica
- [x] T3.4 `RescuerOrderDetailScreen` propio; sin acciones de transición. verif: compile + `EstadosDeliveryOficiales` test
- [x] T3.5 Gates Bloque 3. verif: `compileDebugKotlin` + `testDebugUnitTest` 132/0

## Bloque 4 — Perfil + desactivación + seguridad acotada
- [x] T4.1 Perfil: entradas reglas/bancos/estado/desactivar (patrón existente). verif: compile OK 2026-11-28
- [x] T4.2 Desactivación: confirmación + **no efectiva** mientras entregas CAPEND. verif: `RescuerDesactivacion` + test en `RescuerEstadoTest`
- [x] T4.3 Consulta de reglas versionadas desde Perfil. verif: diálogo + `RescuerReglas.VERSION` test
- [x] T4.4 Bancos desde Perfil (cifrado, sin plaintext). verif: diálogo enmascarado + store Keystore
- [x] T4.5 Backup rules: excluir prefs sesión+repartidor de extracción (control DEVSECOPS allowBackup). verif: `backup_rules.xml` + `data_extraction_rules.xml`
- [x] T4.6 Tests aislamiento/logout/cambio cuenta. verif: `RescuerAislamientoCuentaTest`

## Bloque 5 — Verificación y documentación
- [x] T5.1 `compileDebugKotlin` · `testDebugUnitTest` · `assembleDebug` · `lintDebug`. verif: 2026-11-28 — compile OK; tests **133/0** (base 94 + 39); assembleDebug OK; lintDebug **0 errores / 34 warnings / 1 hint** (baseline previa 0/28; +6 warnings de iconos deprecated en pantallas nuevas, sin error)
- [x] T5.2 Greps: `rescuer-enrollment`==0; sin CAPEND invocado; sin CLABE en logs/tests; sin Mateo/Tec/Rescatista en `ui/screens/rescuer`. verif: greps 2026-11-28 (todos exit=1/vacío o solo comentarios)
- [x] T5.3 Diff global: navbar/header/tema/Home solicitante preservados. verif: `git diff` — Home solo +callback; MainScaffold solo rama INICIO alterna; sin 5º tab; Perfil solo sección repartidor+diálogos
- [x] T5.4 Memoria + spec/tasks conciliados + CHECKLIST sin falsos ✅ de Fase C FT-07. verif: docs
- [x] T5.5 Informe por bloques (formato encargo §16). verif: respuesta al usuario

## Matriz trazabilidad (resumen)

| Spec | Tasks | Archivos principales | Tests |
|---|---|---|---|
| R1 | T2.6, T5.3 | MainScaffold, HomeScreen (callback) | diff/grep |
| R2–R5 | T2.4–T2.5 | 212/207/208/214, FlowHost | RescuerEstadoTest |
| R6 | T2.6, T3.3 | FlowHost, RescuerHome | EstadoTest |
| R7 | T2.4, T3.3 | pantallas nuevas | grep textos |
| R8 | T2.1–T2.2, T4.6 | AccountKey, Store | AislamientoCuenta |
| R9 | T2.3 | ValidacionBancaria | BancariaTest |
| R10–R11 | T3.3, T4.2 | RescuerHome, Perfil | Estado/desactivación |
| R12–R14 | T3.1–T3.4 | Feed/detalle/filtros | FeedFilterTest |
| R15 | T4.1–T4.4 | PerfilScreen | compile+tests |
| R16–R18 | T2.8, T3.5, T5.* | gates | salidas gradle |
