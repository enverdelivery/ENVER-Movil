# Tasks — FT-11 Flujo del repartidor: sync + notificaciones + DevSecOps

> Checklist con verificación real por tarea (`[x]` solo con `verif:` ejecutado).
> Aprobación: autorización de producto del encargo 2026-12-01 (Fase A/B firmadas por el propietario; Fase C pendiente de humano).

## B — Dominio compartido
- [x] T-B.1 `EtapaPedido.CONSIGUIENDO` + `validas`/`soloRepartidor`/nuevo `soloSolicitante` en `TransicionesPedido` (repartidor nunca completa). verif: tests
- [x] T-B.2 `ProgresoEtapas`/`ClassificadorActivos`/`correspondenciaOficial`/`LogicaRecepcion` (ESPERANDO) + `LogicaCancelacionRepartidor` (motivos frame226). verif: tests
- [x] T-B.3 Campos aditivos `PedidoSolicitante` (`idRepartidor`, `nombreSolicitante`, `motivoCancelacion`, `canceladoPor`, `estrellas`). verif: compile
- [x] T-B.4 Interfaz repo (+`listarDisponibles`, +`marcarConsiguiendo`, +`marcarEntregado`, +`cancelarRepartidor`) + Api stubs. verif: compile
- [x] T-B.5 `DemoPedidoRepository` hardening: valida por rol, aceptar con asignación, confirmar en {ESPERANDO,ENTREGA}, calificar guarda estrellas, cancelarRepartidor con motivo/rol. verif: tests

## C — Reputación
- [x] T-C.1 `ReputacionRepartidor` puro: puntos derivados (+30/+20/−10/0 justificado), tasa, últimos rescates, reglas frame111 como informativas. verif: tests

## D — Notificaciones DEMO
- [x] T-D.1 Manifest `POST_NOTIFICATIONS` + `SolicitudNotifier` (canal, dedup, etiqueta DEMO, `debeAvisar` puro). verif: compile + tests
- [x] T-D.2 Request runtime al activar disponibilidad + hook tras `publicar` si `enGuardia`. verif: compile
- [x] T-D.3 Deep link: tap → app en «Quiero repartir» (`MainActivity`/`AppNavHost`/`MainScaffold`). verif: compile

## E — Pantallas del repartidor
- [x] T-E.1 Feed DEMO = `listarDisponibles()` mapeado a `PedidoRepartidor` (mapper puro) en `RescuerHomeScreen`. verif: tests + compile
- [x] T-E.2 Detalle 113 con CTA «Tomar este rescate» → `aceptar` (error honesto, DEMO etiquetado). verif: compile
- [x] T-E.3 Seguimiento consolidado 134/215/216/218/217/219 + `PedidoTimeline` + CTA por etapa + espera deshabilitada. verif: compile + diff
- [x] T-E.4 Cierre 220 + detalle completado 221 (datos reales). verif: compile
- [x] T-E.5 Reputación 111 desde motor C (anillo, reglas, últimos rescates reales). verif: compile
- [x] T-E.6 Cancelación 226 motivos → 228 confirmación → 227 listo (comentario obligatorio en «Otro»). verif: tests + compile
- [x] T-E.7 Host `RescuerPedidoFlowHost` con back/estados + «Reportar problema en puerta» honesto (sin contrato). verif: compile

## F — Solicitante
- [x] T-F.1 `pasoInicial`/`avanzarDemo` con CONSIGUIENDO y ruta LLEGUE→ESPERANDO; `etiquetaEstado`/`textoPaso` CONSIGUIENDO. verif: tests + compile
- [x] T-F.2 Seguimiento del solicitante muestra motivo/rol de cancelación. verif: compile

## G — Pruebas §16 del encargo
- [x] T-G.1 Suite `FlujoRepartidorLogicaTest` (transiciones por rol, recepción, cancelación, reputación, dedup notif, mapper). verif: tests
- [x] T-G.2 Suite `FlujoCompletoCicloTest` (publicar→…→confirmar→calificar; negativos: rol equivocado, doble toque, cancelar sin asignación, completar sin confirmación). verif: tests

## H — Verificación y cierre
- [x] T-H.1 4 gates con salidas reales + `adb devices -l`. verif: compile EXIT=0; test 284/0 (41 suites); assemble EXIT=0; lint 0/38/1; connectedDebugAndroidTest 1/0 en SM-S926B; adb = 1 device (2026-12-03)
- [x] T-H.2 Greps de cierre (secretos/logs/CAPEND) + diff revisado. verif: 0 secretos, 0 logs, 0 URLs nuevas, 0 deps nuevas; diff revisado 2026-12-03 (2026-12-03)
- [ ] T-H.3 `docs/DEVSECOPS_AUDIT.md` actualizado + matriz `docs/FT-11_EVALUACION_PROFESOR.md` (26 preguntas: texto del propietario pendiente de reenvío). verif: AUDIT §10 añadido 2026-12-03; matriz PENDIENTE de texto del propietario
- [x] T-H.4 `Memoria.md` + `specs/README.md` + `CHECKLIST_PR.md`. verif: entradas FT-11 añadidas 2026-12-03
- [x] T-H.5 Informe final del slice. verif: informe entregado en conversación 2026-12-03 (gates, decisiones, deuda)
