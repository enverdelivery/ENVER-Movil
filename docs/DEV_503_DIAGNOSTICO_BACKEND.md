# ENVER — Diagnóstico de los HTTP 503 en DEV para Backend

**Fecha:** 2026-12-06 · **Origen de los datos:** respuestas HTTP vistas desde el cliente (`curl` en el equipo de desarrollo). **No se inspeccionó ningún registro, métrica ni configuración del servidor.** Sin credenciales ni tokens en este documento.

## 1. Entorno comprobado

- `https://d3htt8nzgp6ksn.cloudfront.net`: es la «Base URL DEV» de `ENVER_BACKEND_MOBILE_HANDOFF.md` (línea 5) y la constante `AuthApi.AUTH_BASE_URL` de la app, única para depuración y publicación (sin variantes ni proxy en el código). Que sea realmente DEV lo afirma la documentación; el servidor no lo confirmó.
- Zona horaria: equipo en UTC−6 (hora local 02:47 ↔ cabecera `Date` 08:47 GMT). Las horas locales de §2 se pasan a GMT sumando 6 h.

## 2. Solicitudes (2026-12-06)

| # | Hora local | Solicitud | HTTP | `code` | `traceId` |
|---|---|---|---|---|---|
| 1 | ~02:45 | `POST /api/v1/auth/login` (cuenta A) | 200 | — | — |
| 2 | ~02:45 | `GET /api/v1/users/me` (A) | 503 | `temporarily_unavailable` | no capturado |
| 3 | ~02:45 | `GET /api/v1/users/me/rescuer-status` (A) | 503 | `temporarily_unavailable` | `4273fbfe12dbdd46b7cb774e48eb2…` (truncado; el resto no se conservó) |
| 4 | 02:47:18 (08:47:18 GMT) | `GET /users/me` (A, mismo token) | 503 | `temporarily_unavailable` | `a8aaee3a55df52dfc9fe6259753c5c9c` |
| 5 | 02:47:19 (08:47:19 GMT) | `GET /users/me/rescuer-status` (A) | 503 | `temporarily_unavailable` | `3bb33f4a5df3ab930a71400c35120b4d` |
| 6 | ~02:47 | `POST /auth/login` (cuenta B) | 503 | `temporarily_unavailable` | no capturado |
| 7 | ~02:47 | `POST /auth/login` (cuenta C) | 503 | `temporarily_unavailable` | no capturado |
| 8 | 02:47:49 | `POST /auth/login` (A) | 200 | — | — |
| 9 | 02:47:49 | `GET /users/me/rescuer-status` (A) | 503 | `temporarily_unavailable` | no capturado |
| 10 | 02:47:51 | `POST /auth/login` (B) | 503 | `temporarily_unavailable` | `f0b7c4c8681ad70385e01d62271f6aee` |
| 11 | 02:55:52 | `POST /auth/login` (A) | 200 | — | — |
| 12 | 02:55:52 | `GET /users/me` y `GET /users/me/rescuer-status` (A) | 503, 503 | `temporarily_unavailable` | no capturados |

Totales: login A 200 ×3; `users/me` 503 ×3; `rescuer-status` 503 ×4; login B 503 ×2; login C 503 ×1. No se hizo ninguna escritura salvo los login. **No se envió ninguna inscripción ni registro.**

Cabeceras de las solicitudes 4 y 5: `Content-Type: application/problem+json`, `Server: Kestrel`, `X-Cache: Error from cloudfront`, `Via: … (CloudFront)`, `X-Amz-Cf-Pop: QRO53-P2`, sin `Retry-After`. Cuerpo: `type: about:blank`, `title: Service Unavailable`, `status: 503`, `detail` en español, `code`, `traceId`.

## 3. Qué se puede y qué no se puede concluir desde el cliente

**Con evidencia:**
- El cuerpo es `application/problem+json` con `code` y `traceId` en el formato del contrato, y la cabecera dice `Kestrel`: es coherente con una respuesta producida por la aplicación y no con una página de error genérica de CloudFront. CloudFront la entrega (`Error from cloudfront` significa que la respuesta cacheada o reenviada era un error).
- Falla igual con el mismo token en 3 momentos separados por minutos (02:45, 02:47, 02:55): no es un único fallo puntual.
- El token es válido para el servidor en el sentido de que el login lo emitió; el 503 aparece antes de que se pueda distinguir un 401.

**Comparación entre lo que respondió 200 y lo que respondió 503:**

| | `POST /auth/login` | `GET /users/me`, `GET /rescuer-status` |
|---|---|---|
| Bearer | No | Sí (`Authentication.Normal`: «valida sesión/revocación», contrato línea 63) |
| Resultado | 200 con A; 503 con B y C | 503 con A |

Observaciones, **no causas**: (a) el login de A funciona pero el de B y C falló en el mismo minuto, así que el fallo no depende solo de la ruta; (b) las dos rutas que fallan con A son las que exigen validar un JWT. El contrato no dice qué dependencias usa cada ruta, por lo que no se puede afirmar que compartan una.
- El 2026-12-04 (`docs/INTEGRACION_BACKEND_AUDIT.md` §12) el mismo `GET users/me` y `GET rescuer-status` respondieron 200 y fallaron tres `POST rescuer-enrollment` con 503. Hoy fallan las lecturas: el problema no se limita al `POST` ni a la bandera de inscripción.

**Sin evidencia (no se afirma):** base de datos, caché, almacén de revocación, bandera `RescuerEnrollment.Enabled`, instancia (`api-a`/`api-b`), límite de tasa, despliegue en curso, estado de las cuentas.

## 4. Resultado esperado según el contrato

`GET /users/me` → 200 `ProfileResponse` (`id`, `fullName`, `email`, `phone`, `activeRole`, `rescuerEnabled`, `rescuerLevel`, `rating`). `GET /users/me/rescuer-status` → 200 `{rescuerEnabled, rescuerLevel}` (con el flag apagado, `false`/`null`). 503 `temporarily_unavailable` está documentado como «dependencia o confirmación no disponible» (acción móvil: backoff acotado; reconciliar antes de repetir una escritura).

## 5. Lo que solo Backend puede consultar

1. Los registros de los `traceId` de §2 (los cuatro completos): excepción, dependencia y componente que devolvió 503.
2. Qué instancia atendió cada solicitud y si el fallo se correlaciona con una (`api-a`, `api-b`).
3. Estado de las dependencias de `Authentication.Normal` (sesión/revocación) y de lectura de perfil en esa ventana (02:45–02:56 hora local; 08:45–08:56 GMT).
4. Por qué el login de A responde 200 y el de B y C responde 503 en el mismo momento.
5. Si hubo despliegue, reinicio o cambio de configuración el 2026-12-04 (14:34–14:36, hora del dispositivo, zona por confirmar) y el 2026-12-06.
6. Estado de las tres cuentas de prueba (activas, teléfono guardado, `rescuerEnabled`).

## 6. Preguntas concretas para Backend

1. ¿Qué componente produjo los 503 de los `traceId` indicados y cuál fue la causa?
2. ¿Es la misma causa que la de los tres 503 del `POST rescuer-enrollment` del 4 de diciembre?
3. ¿DEV está en mantenimiento o degradado? ¿Cuándo podemos reintentar?
4. ¿Debe el cliente esperar un `Retry-After`? Hoy no lo envían.
5. ¿`RescuerEnrollment.Enabled` está activo en la instancia que atenderá la prueba y la versión autorizada es `academic-v1`?
6. ¿Qué formato de teléfono guarda y devuelve el perfil: `+521…` (lo que envía Android) o `+52…` (ejemplo del contrato)?

## 7. Lo que NO se hará mientras persista el 503

Repetir ráfagas contra las mismas rutas; enviar `POST rescuer-enrollment`; crear cuentas; escribir en el perfil. Un intento aislado se hará solo cuando Backend confirme la recuperación.

## 8. Secuencia al recuperarse (cuenta A autorizada, una sola vez)

1. `POST /auth/login` → 200 con `accessToken` (no imprimir ni guardar el token).
2. `GET /users/me` → 200; la cuenta corresponde (`email`, `id`).
3. Comprobar `phone`: existe y cumple E.164; anotar su prefijo (`+521` o `+52`) para cerrar la discrepancia.
4. `GET /users/me/rescuer-status` → 200 y valor de `rescuerEnabled`.
5. Si es `true`: **no** inscribir; pasar al paso 9.
6. Si es `false`: confirmar que hay teléfono, que el texto de reglas aprobado por Producto corresponde a `academic-v1` y que la persona acepta de forma explícita; entonces **un solo** `POST /users/me/rescuer-enrollment` con `{"acceptedRules":true,"rulesVersion":"academic-v1"}`.
7. Si la respuesta es 503, tiempo de espera o ambigua: no repetir el `POST`; consultar el estado (paso 8) y decidir con Backend. Un 409 `rescuer_rules_version_conflict`: detenerse; no probar otros valores.
8. `GET /users/me/rescuer-status` otra vez: esperado `rescuerEnabled=true`.
9. Con la misma sesión: `GET /users/me` (conserva `activeRole`; sigue pudiendo usar funciones de solicitante) y lecturas de solicitante (`GET /orders/mine`). Sin crear, aceptar ni cancelar pedidos reales.
10. Solo cuando sea seguro: iniciar sesión con las cuentas B y C y comprobar que no heredan el estado de A.
11. Pruebas instrumentadas: únicamente en un emulador o dispositivo sin datos de ENVER, o con autorización explícita para el teléfono conectado (la ejecución desinstala la app).
