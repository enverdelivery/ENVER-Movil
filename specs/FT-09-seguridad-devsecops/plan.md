# Plan — FT-09 Fortalecimiento de seguridad, DevSecOps y UX de cuenta

> Estado: **Aprobado (Fase B — autorización de producto 2026-11-29)**.
> Rector: spec FT-09 + constitución §A.6 (mínima arquitectura) + §A.13 (cero deps nuevas) + §C (deny-list).

## 1. Enfoque

Incrementos pequeños e independientes, en orden de riesgo, sin reescribir FT-08:

```
A. Metodología de % + re-auditoría (docs)          → sin código
B. Network Security Config (cleartext deny)        → 2 archivos config
C. Suite de pruebas de seguridad (JVM)             → solo src/test
D. Botón «Eliminar cuenta» (Perfil)                → 1 UI + 1 lógica pura + tests
E. CI: Dependabot + paso de pruebas de seguridad   → .github
F. Release R8 evaluable                            → build.gradle + proguard (si assembleRelease OK)
G. Cierre: 4 gates + auditoría 2ª + docs
```

## 2. Archivos afectados (permiso de cambio)

| Archivo | Inc |
|---|---|
| `docs/DEVSECOPS_AUDIT.md` | A, G |
| `app/src/main/res/xml/network_security_config.xml` (nuevo) | B |
| `app/src/main/AndroidManifest.xml` (solo atributo `networkSecurityConfig`) | B |
| `app/src/test/java/com/uttt.enverdelivery/app/security/*.kt` (nuevos) | C |
| `app/src/main/.../ui/screens/perfil/EliminarCuentaLogic.kt` (nuevo) | D |
| `app/src/main/.../ui/screens/perfil/PerfilScreen.kt` (botón+diálogo) | D |
| `app/src/test/java/.../security/EliminarCuentaTest.kt` | D |
| `.github/dependabot.yml` (nuevo), `.github/workflows/ci.yml` (+step) | E |
| `app/build.gradle.kts`, `app/proguard-rules.pro` | F (condicional) |
| `Memoria.md`, `specs/README.md`, `CHECKLIST_PR.md`, skill `enver-ui-preservation` (nota), `security-reviewer` prompt (métrica) | G |

## 3. Archivos protegidos (NO tocar)

Navbar/header/tema/`HomeScreen`/`MainScaffold`/pantallas FT-08 (salvo lo ya aprobado en FT-08), `AuthApi`/`EnverApiV1`/`SessionManager`/`KeystoreTokenStorage`, permisos del Manifest, `libs.versions.toml`, `gradle.properties`, NewFrames.

## 4. Diseño de la lógica «Eliminar cuenta»

Máquina de estados **pura** (JVM-testable), patrón de la app:

```kotlin
sealed class EstadoEliminarCuenta {
    data object Oculto : ...               // sin diálogo
    data object Confirmacion : ...          // diálogo abierto
    data object MensajeNoDisponible : ...  // tras confirmar
}
```

- Interfaz `CuentaEliminacionRepository { fun estadoDisponible(): ResultadoDisponibilidad }` con **única** implementación hoy: `SinContratoDisponible` → mensaje honesto. Sin método que devuelva éxito.
- `PerfilScreen`: `OutlinedButton` idéntico a «Cerrar sesión» (mismo padding/altura/tipografía, texto «Eliminar cuenta», color rojo existente) colocado **debajo**; diálogo `AlertDialog` (patrón existente en Perfil) con Cancelar / Entendido.

## 5. Suite de seguridad (paquete `...app.security`)

| Test | Riesgo | Verificación real |
|---|---|---|
| `SecurityAislamientoTest` | Aislamiento usuarios | 2 cuentas, claves distintas, sin fuga |
| `SecuritySesionTest` | Token/logout | expiración, clear tras logout, no restauración silenciosa |
| `SecurityAlmacenamientoTest` | Cifrado/bancos | roundtrip InMemory + serialización sin CLABE en logs; prefs no en claro (inspección de fuente) |
| `SecurityLogsTest` | PII/token en logs | escaneo de `src/main` por `Log.*`/`println` con patrones sensibles → 0 |
| `SecurityEntradasTest` | Límites de entrada | topes auth/pedidos/bancos |
| `SecurityRedTest` | Errores HTTP/TLS | HTTPS-only, 3xx no seguido, timeouts, mapeo de fallo |
| `SecurityDemoRealTest` | Separación demo/real | repo demo no llena REAL; API stub SinContrato |
| `SecurityCapendTest` | Anti-CAPEND | rutas CAPEND ausentes en `src/main` + `ApiRescuerFeedRepository` sin red |
| `SecurityBackupTest` | Backup/extracción | XML de rules excluye las 2 prefs |
| `SecurityEliminarCuentaTest` | Sin efectos destructivos | ver §4 |

**Limitación honesta**: Keystore real y `BackupManager` requieren dispositivo → hoy verificación estática + dobles; se declara en informe.

## 6. Stack

Cero dependencias nuevas; cero cambios de versiones. R8 (Inc F) es cambio de build **con spec** (constitución §A.13) y se activa solo con `assembleRelease` verde; si no, se revierte y queda deuda.

## 7. DoD

1. Gates 4 comandos con salida real (≥133 tests, lint sin errores nuevos).
2. Auditoría 2ª con % fórmula + numerador/denominador + evolución.
3. Diff revisado: sin cambios protegidos.
4. Memoria/README/CHECKLIST actualizados; Fase C NO firmada sin evidencia completa.
