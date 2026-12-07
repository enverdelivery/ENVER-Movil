# Especificación — FT-08 Flujo de repartidor (activación, home demo, perfil)

> Reglas de uso (AGENTS.md §3): spec antes del plan. Formato canónico `specs/_template.md` (7 secciones + Aprobación).
> Rector: `.specify/memory/constitution.md` + `AGENTS.md` + `Memoria.md`.
> Fuentes: encargo de producto del propietario (conversación 2026-11-28); diseños `NewFrames/` (212/207/208/214/213); matriz FT-07; baseline UI; código actual de sesión/identidad.

---

## 1. Contexto y objetivo

- **Problema**: no existe flujo de repartidor en la app. El switch «Quiero repartir» del Home solo cambia `selectedTab` (`HomeScreen.kt:59,159`); Perfil muestra tarjeta estática «Próximamente»; no hay activación, reglas, datos bancarios, home de repartidor ni En guardia.
- **Objetivo**: implementar el flujo completo de producto (primera visita → reglas → datos bancarios opcionales → bienvenida → home repartidor activo) con **modo demo honesto**, persistencia provisional **aislada por cuenta**, preparación de repositorios para API futura, y entradas de Perfil — **sin** invocar endpoints bloqueados.
- **Fuera de alcance**: `POST /users/me/rescuer-enrollment` (pendiente módulo 010); transiciones delivery (accept/start/arrive/…); `GET rescuer-status`/`orders`/`orders/{id}` reales (CAPEND); rediseño del Home solicitante, navbar, header global, tema, manifest de permisos; pushes/PRs/merges; firma de Fase C del CHECKLIST de FT-07.

## 2. Requisitos funcionales

| ID | Requisito |
|---|---|
| R1 | **Preservación visual dura**: no alterar navbar (4 tabs), `EnverGlobalHeader`, tema global, navegación principal, ni el Home del solicitante (incluidos «Necesito algo»/«Quiero repartir» como controles del Home solicitante y sus secciones: más solicitado, recientes, calculadora, cartulina/plumón, emergencia, pedidos activos). El subflujo repartidor vive **dentro de Inicio**, sin duplicar header ni bottom bar. |
| R2 | Primera visita (perfil no activado): «Quiero repartir» → **Frame212** adaptado. CTA «Activar perfil de repartidor» → **Frame207**. |
| R3 | Frame207: reglas obligatorias; «Comenzar» solo con checkbox marcado; sin aceptar no se avanza; «No aceptar» vuelve sin activar. |
| R4 | Frame208: titular + cuenta **opcionales**; «Completar» (datos válidos) u «Omitir por ahora» → **Frame214**. |
| R5 | Frame214: «Ir al Home y explorar pedidos» **solo entonces** persiste `activado=true` (+ fecha y versión de reglas) y abre **Frame213**. Retroceso/cancelación previa **no** deja activado. |
| R6 | Usuario ya activado: «Quiero repartir» → **Frame213** directo; no repite cuestionario. «Necesito algo» (desde el flujo repartidor) vuelve al Home solicitante existente sin cambios. |
| R7 | Identidad: saludos/nombre/correo con `UsuarioUi` + sesión real; sin «Mateo» ni datos hardcodeados. En pantallas nuevas: **UTTT · Campus Central Tula-Tepeji · Rol Repartidor · Nivel 1**; sin «Rescatista» como rol en pantallas nuevas; sin Tec Monterrey. |
| R8 | Persistencia provisional por cuenta cifrada (patrón Keystore existente): activado, fecha/reglas versionadas, En guardia, bancos opcionales. Clave de cuenta = `sub` del JWT si es accesible, si no email estable — **nunca** solo nombre visible. Logout **no** borra este estado; cambio de cuenta no filtra estado. Sin CLABE/plaintext en logs, errores, docs de prueba. |
| R9 | Validación bancaria pura y testeable (`ValidacionBancaria`): longitudes del frame (10/16/18 dígitos; nombre con tope); sin afirmar titularidad real; sin NIP/CVV/contraseña bancaria. |
| R10 | Frame213: interruptor **En guardia** funcional en demo, persistido por cuenta, separado de `activado`. Apagado = UI de no disponible (demo, sin claims AWS). |
| R11 | Desactivar perfil ≠ En guardia. UI de desactivación con confirmación; **efectiva bloqueada** mientras no exista fuente fiable de «cero entregas activas» (hoy CAPEND). Etiqueta honesta. |
| R12 | Feed repartidor: modelo propio, repo con contrato, implementación **demo** marcada «DEMO · Datos locales», toggle demo/real visible; real sin API = estado vacío/error honesto **sin** mezclar fixtures; sin invocar CAPEND. |
| R13 | Detalle de pedido **propio** del repartidor (mismo modelo que la lista); estados solo los oficiales FT-07 (Publicado→…→Completado); sin acciones de transición reales hasta contrato. |
| R14 | Filtros Todos/Urgentes/Cercanos sobre dataset demo; si «Cercanos» no tiene dato geográfico real en modelos futuros, documentar (no simular precisión). Banner de ruta solo con datos válidos del dataset o identificado como demo. |
| R15 | Perfil: consultar reglas (post-activación, sin re-ejecutar flujo), gestionar bancos opcionales, ver estado del perfil, solicitar desactivación con confirmación. Diseño de Perfil existente conservado. |
| R16 | Arquitectura demo/API separada: modelos tipados, interfaz de repositorio, demo local, stub API honesto, selección de origen de datos; sin capas ceremoniales ni dependencias nuevas. |
| R17 | Cero dependencias nuevas; cero cambios Gradle/Kotlin/AGP/Compose; sin permisos nuevos. |
| R18 | Verificación por bloque: `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug` al cierre; greps anti-CAPEND y anti-sensibles. |

### Matriz de endpoints (estado)

| Endpoint | Estado | Uso en FT-08 |
|---|---|---|
| `POST /auth/*` | implementado (ya en app) | identidad de cuenta para clave local |
| `POST /api/v1/orders` | implementable + infra 503 | **no tocado** (flujo solicitante) |
| `GET /api/v1/users/me/rescuer-status` | **bloqueado contrato** | no invocado; estado local provisional |
| `POST /api/v1/users/me/rescuer-enrollment` | **pendiente aprobación 010** | **prohibido** invocar/en UI activa |
| `GET /api/v1/orders` · `GET /api/v1/orders/{id}` | **bloqueado contrato** | stub API honesto sin red |
| `GET /orders/assigned-to-me` + 5 transiciones | **bloqueado contrato** | sin acciones reales; desactivación bloqueada |
| Reglas / bancos / En guardia | **sin endpoint** | solo local provisional documentado |

## 3. Requisitos no funcionales

- Preservación visual según `docs/ENVER_UI_BASELINE.md` §1.5–1.6 (navbar 4 tabs, header único, Home solicitante).
- Sin PII/tokens/CLABE en logs (mismo patrón `AuthApi` diagnóstico op/etapa/http).
- Build verde; tests JVM proporcionales a lógica nueva.
- Stack sin cambios: Kotlin 2.2.10 / AGP 9.2.1 / Compose BOM 2026.02.01 / maps-compose 6.12.2.

## 4. Arquitectura y contratos internos

```
data/rescuer/
  RescuerModels.kt           // EstadoPerfilRepartidor, PasoActivacon, PedidoRepartidor, FuentePedidos
  RescuerAccountKey.kt       // sub JWT (parse local, solo keying) o email → clave estable
  RescuerStateStore.kt       // interfaz load/save por accountKey (NO se limpia en logout)
  KeystoreRescuerStore.kt    // prefs cifradas AES/GCM Keystore (patrón KeystoreTokenStorage)
  RescuerRepository.kt       // interfaz feed; DemoRescuerRepository; ApiRescuerRepository (sin red CAPEND)
  ValidacionBancaria.kt      // pura, JVM-testable
ui/screens/rescuer/
  RescuerFlowHost.kt         // máquina de pasos interna (sin NavRoutes nuevas)
  RescuerFirstVisitScreen.kt // 212
  RescuerRulesScreen.kt      // 207 (también consulta desde Perfil)
  RescuerBankScreen.kt       // 208
  RescuerWelcomeScreen.kt    // 214
  RescuerHomeScreen.kt       // 213 + toggle demo/real + En guardia
  RescuerOrderDetailScreen.kt
  RescuerFeedFilter.kt       // puro
```

- Wiring: `MainScaffold` sección INICIO alterna `HomeScreen` ⇄ `RescuerFlowHost` (sin 5º tab, sin NavHost nuevo).
- `HomeScreen`: callback `onQuieroRepartir`; «Necesito algo» del Home solicitante **sin cambio de comportamiento visible** (sigue filtrando contenido solicitante).
- Activación in-memory hasta CTA de 214; luego `RescuerStateStore.save`.
- `AuthGraph` expone fábrica del store/repositorio (patrón existente, sin DI framework).

## 5. Criterios de aceptación

| # | Criterio |
|---|---|
| CA1 | Dado perfil no activado, al pulsar «Quiero repartir» se muestra 212; 207 sin checkbox no habilita Comenzar; aceptar → 208; completar u omitir → 214; CTA 214 → estado `activado=true` + 213. |
| CA2 | Dado activado, «Quiero repartir» → 213 directo; «Necesito algo» → Home solicitante con secciones intactas. |
| CA3 | Cerrar sesión y re-login misma cuenta → estado repartidor recuperado; otra cuenta → sin estado de la anterior. |
| CA4 | En guardia on/off cambia UI de disponibilidad demo sin invocar red; persiste por cuenta. |
| CA5 | Desactivar con entregas no verificables → operación no efectiva + mensaje honesto. |
| CA6 | Toggle demo muestra fixtures + etiqueta DEMO; toggle real sin API = empty/error honesto; listas no mezcladas. |
| CA7 | Grep `rescuer-enrollment` en `src/main` == 0; sin rutas CAPEND invocadas en código de producción. |
| CA8 | Diff sin alterar navbar/header/tema/Home-solicitante más allá del callback mínimo de «Quiero repartir». |
| CA9 | Tests nuevos verdes + baseline ≥ 94; `assembleDebug`/`lintDebug` OK. |

## 6. Plan de pruebas

- Unit: `ValidacionBancaria`; transición de pasos; aislamiento por cuenta (store en memoria); filtros feed; cuenta key; sin CLABE en mensajes de error de test.
- Greps cierre: `rescuer-enrollment` == 0; `Mateo|Tec Monterrey|Rescatista` en `ui/screens/rescuer` == 0 (salvo baseline solicitante intacto).
- Device/emulador: **PENDIENTE** (sin dispositivo autorizado) — no se afirma verificación visual on-device.
- Comandos cierre bloque: los 4 de §R18.

## 7. Riesgos, límites y deuda

- Estado local **no** garantiza unicidad global de activación (autoridad = backend cuando exista contrato).
- `sub` JWT parseado **sin verificación de firma** solo como clave de aislamiento local (no como auth).
- CLABE: solo formato/checksum; **no** afirma titularidad real.
- Campus/rol nuevos en pantallas FT-08; textos antiguos fuera de alcance (deuda de unificación terminológica #10).
- Frame208 del diseño declara callbacks muertos (`onCompleteClick`/`onSkipClick`) — se corrige al portar.
- Sin capturas en dispositivo en esta entrega.
- Fase C CHECKLIST global **no** se firma por esta feature.

## Aprobación

| Estado | Revisor | Fecha | Evidencia |
|---|---|---|---|
| **Aprobada (Fase A — autorización de producto)** | Usuario propietario (conversación de encargo 2026-11-28; no es revisión externa de seguridad) | 2026-11-28 | Mensaje de encargo con decisiones de producto §0–§16 de la conversación; CHECKLIST ítems 1.1/4.3-A/5.2-A |
