# FIX — Identidad visual, registro, teclado y acceso de prueba (debug)

## 1. Requisitos (instrucción del propietario, 2026-11-11)
1. Icono del launcher con el logo oficial (`logo/logo_enver.xml`, vector no rastreado entregado por el propietario).
2. Encabezado global: logo oficial a la izquierda (solo ese elemento), centro y derecha intactos.
3. Registro: texto oscuro en campos (como login), límites de entrada (nombre ≤50; prefijo de correo ≤20; teléfono exactamente 10 dígitos), quitar 3 textos auxiliares, casilla obligatoria sin auto-marcar.
4. Teclado: `imePadding()` en Login/Registro (edge-to-edge ya activo; `adjustResize` en manifest).
5. Acceso de prueba local SOLO debug para explorar el flujo tras login; sin credenciales en código/versionados; sin bypass genérico; sin presentarlo como autenticación AWS.

## 2. Diseño e implementación
- `res/drawable/logo_enver.xml` NUEVO (copia fiel del vector del propietario).
- Icono adaptativo: `ic_launcher_foreground.xml` = arte del logo (cuadro verde + rayo) escalado a la zona segura (s=0.30698, centro del arte a 54,54); `ic_launcher_background.xml` = color `#FAF8FF` (antes: plantilla Android). Monochrome = mismo foreground. PNGs legacy <26 SIN tocar (limitación documentada).
- `EnverGlobalHeader.kt`: sustituido el Surface circular con "⚡" por `Image(R.drawable.logo_enver)` 40dp; campus estático conservado como fallback (vendrá del perfil cuando exista backend; sin inventar API).
- `RegisterScreen.kt`: `focusedTextColor/unfocusedTextColor 0xFF0F172A` + `cursorColor` en Nombre/Correo/Contraseña (igual que Teléfono); límites en `onValueChange` (50 / prefijo ≤20 vía índice de '@' / dígitos filtrados y recorte a 10); eliminados "Como figura en tu credencial", badge "Se validará matrícula" y "Te enviaremos un pin rápido…"; mensaje de teléfono → "Escribe un teléfono de 10 dígitos."; casilla sigue iniciando desmarcada y el envío valida TODO (no depende de deshabilitar el botón).
- Teclado: `.imePadding()` en raíz de Login (y `verticalScroll` en su columna principal) y de Registro.
- Acceso de prueba: `buildFeatures { buildConfig = true }`; `debug { buildConfigField("String","DEV_TEST_EMAIL"/"DEV_TEST_PASSWORD") }` leídos de `local.properties` (NO versionado; vacíos si faltan → acceso inactivo). `src/debug/.../AccesoPruebaDebug.kt` valida (además `BuildConfig.DEBUG`) y `src/release/.../AccesoPruebaDebug.kt` es stub que devuelve false SIEMPRE (sin campos, sin bypass, sin credenciales). Login usa la llave solo tras validación local; entra al flujo principal existente vía `onLoginClick` (navegación real, sin token ni sesión simulada). El registro sigue con el mensaje honesto de integración pendiente.
- `ValidacionEntrada.esTelefonoValido` → exactamente 10 dígitos (regla de INTERFAZ vigente, sustituye la provisional 8–15; pendiente de confirmación contractual); tests actualizados (rechaza 9 y 16 dígitos).

## 3. Límites y preservaciones
- Wizard, Perfil, Pedidos, Home: intactos. Encabezado: solo el elemento izquierdo cambió.
- Sin dependencias nuevas; sin endpoints/contratos AWS; sin cambios de navegación.

## 4. Criterios de aceptación
- `assembleDebug`/`testDebugUnitTest`/`lintDebug` exit 0; `assembleRelease` exit 0 (stub release compila); BuildConfig debug con 2 campos DEV_TEST y release con 0; 0 credenciales en el diff versionado; icono/encabezado/teclado verificados en build e instalación (interacciones visuales quedan como pruebas manuales del propietario).

## Aprobación
| Campo | Valor |
|---|---|
| Estado | Aprobada por instrucción del propietario (este documento de trabajo) |
| Revisor | Propietario ENVER |
| Fecha | 2026-11-11 |
| Evidencia | Builds exit 0 + diff auditado |
