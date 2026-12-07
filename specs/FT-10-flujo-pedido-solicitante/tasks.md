# Tasks — FT-10 Flujo del solicitante

> Checklist con verificación real por tarea (`[x]` solo con `verif:` ejecutado).
> Aprobación: autorización de producto del encargo 2026-11-30.

## B1 — Dominio puro
- [ ] T-B1.1 `PedidoSolicitanteModels.kt`: `PedidoSolicitante` + `EtapaPedido` + resultados sellados. verif: compile
- [ ] T-B1.2 Transiciones (válidas/inválidas, rol) + `ProgresoEtapas` con correspondencia `EstadosDeliveryOficiales`. verif: tests
- [ ] T-B1.3 Lógica pura: recompensa, calificación, reporte, cancelación, clasificador de activos. verif: tests

## B2 — Repositorios y stores
- [ ] T-B2.1 Interfaz `PedidoSolicitanteRepository` (12 capacidades, sin endpoints). verif: compile
- [ ] T-B2.2 `DemoPedidoRepository` en memoria por cuenta (sin red). verif: tests
- [ ] T-B2.3 `ApiPedidoSolicitanteRepository`: publish→`OrdersRepository`, resto `SinContrato`. verif: tests
- [ ] T-B2.4 `PedidoSolicitanteStore` + composición en `AuthGraph` (patrón rescuer). verif: compile

## B3 — Publicación paso 4
- [ ] T-B3.1 Paso 4 REAL: llama repo, 2xx→éxito navega; error→mensaje honesto+formulario conservado; botón bloqueado en vuelo. verif: tests + compile
- [ ] T-B3.2 Pantalla éxito publicación (check grande, «¡Pedido publicado con éxito!», ~2 s → espera, DEMO etiquetado, sin reproducir publicación). verif: tests + compile
- [ ] T-B3.3 Hosting del subflujo en sección PEDIDOS (sub-modo LISTA⇄FLUJO, sin 5º tab). verif: compile + diff

## B4 — Frame 80 espera
- [ ] T-B4.1 Pantalla espera: pedido/estado «Buscando repartidor»/explicación/accesos. verif: compile
- [ ] T-B4.2 Aumento de recompensa (+$10 sugerido + otro importe, validación, anterior/incremento/total; REAL no disponible explicado; sin mutación por recomposición). verif: tests
- [ ] T-B4.3 Cancelación: diálogo + motivo + reglas por estado + DEMO reversible + REAL no disponible. verif: tests

## B5 — Home
- [ ] T-B5.1 «Mis pedidos activos» ← store (definición de activo), actualiza al publicar/cancelar/completar, sin mezclar demo/real. verif: tests + diff Home mínimo

## B6 — Seguimiento y pago
- [ ] T-B6.1 Frame 58: datos del modelo, 5 etapas marcadas solo confirmadas, acciones. verif: compile
- [ ] T-B6.2 `ACTION_DIAL` (valida teléfono, sin permiso, sin logs). verif: tests
- [ ] T-B6.3 Frame 57 pago: datos si existen / no disponibles, distinción CLABE-tarjeta-cuenta, copiar, texto «Paga directamente a Santiago…» eliminado. verif: compile + grep

## B7 — Llegada y recepción
- [ ] T-B7.1 Frame 84: llegada solo con señal válida (REAL adaptado), «Ya recibí mi pedido» → recepción, reporte accesible. verif: compile
- [ ] T-B7.2 Frame 85: dos opciones, confirmación anti doble toque, problema → reporte con contexto, éxito → calificación. verif: tests

## B8 — Calificación
- [ ] T-B8.1 Pantalla calificación: 0–5 estrellas + etiquetas + comentario opcional validado, revisión/confirmación, identidad del pedido. verif: tests
- [ ] T-B8.2 Envío: DEMO solo repo demo / REAL solo contrato (hoy no disponible sin éxito simulado), reintentos sin duplicados, en fallo conserva datos. verif: tests
- [ ] T-B8.3 Pantalla éxito calificación (~2 s → Home, sin enviar por temporizador). verif: compile

## B9 — Reporte
- [ ] T-B9.1 Frame 56/57: categoría obligatoria + descripción + identificación de pedido; reutilizable desde recepción/calificación/seguimiento. verif: tests
- [ ] T-B9.2 Evidencia: picker `PickVisualMedia`, MIME real + tamaño + errores, vista previa/retiro, sin subida sin contrato, sin logs de rutas. verif: tests + compile
- [ ] T-B9.3 Envío con carga/errores; confirmación solo con éxito real; DEMO local; REAL conserva formulario con aviso. verif: tests

## B10 — Drivers y aislamiento
- [ ] T-B10.1 Transiciones DEMO controladas (controles visibles SOLO en DEMO, etiquetados; sin controles en modo REAL). verif: compile + grep
- [ ] T-B10.2 Aislamiento por cuenta del store; al cambiar de cuenta no se mezclan pedidos. verif: tests

## B11 — Verificación y cierre
- [x] T-B11.1 Pruebas §18 completas (lista de la spec R19) ejecutadas. verif: XML conteo 2026-12-01 = 238/0 (34 suites)
- [ ] T-B11.2 `docs/ENVER_MAPS_EVALUATION.md` (comparativa + recomendación pendiente, sin dependencia nueva). verif: doc leído
- [x] T-B11.3 4 gates con salidas reales + `adb devices -l`. verif: consola 2026-12-01 (compile OK, tests 238/0, assemble OK, lint 0 err/38 warn/1 hint; `adb devices -l` = lista vacía → instrumentadas no ejecutables)
- [x] T-B11.4 Greps de cierre (Santiago/CAPEND/logs) + diff revisado. verif: comandos 2026-12-01 (`Santiago`=0 en src/main; `CAPEND` solo en 2 comentarios de la interfaz del repo; `Log.`/`println`=0 en pedido/; `git status` sin cambios fuera de alcance)
- [x] T-B11.5 `Memoria.md` + `specs/README.md` + `CHECKLIST_PR.md` (FT-10 A/B ✅, C reservado). verif: docs editados 2026-12-01
- [x] T-B11.6 Informe final §19. verif: respuesta final de esta sesión

## Trazabilidad
| Requisito | Tareas |
|---|---|
| R1–R2 (publicación REAL/DEMO) | T-B3.1–B3.3, T-B2.2–B2.3 |
| R3 (éxito publicación) | T-B3.2 |
| R4–R5 (espera + recompensa) | T-B4.1–B4.2 |
| R6 (Home activos) | T-B5.1 |
| R7–R9 (seguimiento, dial, etapas) | T-B6.1–B6.2, T-B10.1, T-B1.2 |
| R10 (pago) | T-B6.3 |
| R11–R12 (llegada/recepción) | T-B7.1–B7.2 |
| R13–R14 (calificación + éxito) | T-B8.1–B8.3 |
| R15 (reporte) | T-B9.1–B9.3 |
| R16 (cancelación) | T-B4.3 |
| R17 (arquitectura) | T-B1.1, T-B2.1–B2.4 |
| R18 (seguridad/aislamiento) | T-B10.2, T-B11.4 |
| R19 (pruebas) | T-B11.1 |
| R20 (mapas) | T-B11.2 |
| R21 (gates/informe) | T-B11.3, T-B11.5–B11.6 |
