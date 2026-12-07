# Evaluación de alternativas de mapas — ENVER (FT-10 §16)

> Solo documentación. Sin dependencias añadidas ni cambios al mapa existente.

## Opciones evaluadas

### Google Maps Platform
- **Costo**: free tier $200/mes; Maps SDK for Android gratuito en uso básico; geocoding/rutas cobran por request.
- **API key**: requiere key + facturación habilitada.
- **Licencia**: comercial, ToS restrictivo (no cachear tiles, no offline sin acuerdo).
- **Geocodificación/rutas**: robustas, Directions API con tráfico.
- **Cobertura México**: excelente.
- **Esfuerzo de integración**: bajo (ya usado en CreateOrderStep2Screen).
- **Privacidad**: datos de uso van a Google.

### MapLibre Native
- **Costo**: SDK open source, gratis; requiere tiles (OpenFreeMap, MapTiler, etc).
- **API key**: depende del proveedor de tiles.
- **Licencia**: BSD-2, permisiva.
- **Geocodificación/rutas**: no incluidas; requiere servicio externo (OSRM, Valhalla).
- **Cobertura México**: depende de tiles OSM (buena en zonas urbanas).
- **Esfuerzo**: medio-alto (reemplazar Google Maps SDK).
- **Privacidad**: mayor control si se usan tiles propios.

### OpenFreeMap
- **Costo**: gratuito, sin key, sin límite publicado (sin SLA).
- **Licencia**: datos OSM (ODbL), atribución obligatoria.
- **Riesgo**: sin SLA, sin garantía de disponibilidad; no recomendable como única fuente en producción.

## Recomendación

Mantener **Google Maps Platform** para producción (ya integrado, cobertura México excelente, geocoding/rutas robustas), con monitoreo de costos. Evaluar MapLibre + OpenFreeMap solo si el costo se vuelve un problema; sin SLA, OpenFreeMap no debe ser la única fuente. La selección definitiva queda pendiente de decisión de producto. No se añade dependencia en este slice.

## Fuentes consultadas
- Google Maps Platform pricing docs (2026).
- MapLibre Native (maplibre.org).
- OpenFreeMap (openfreemap.org).
- OpenStreetMap (ODbL).