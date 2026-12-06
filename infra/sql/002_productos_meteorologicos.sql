BEGIN;
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS estaciones_aemet (
    estacion VARCHAR(20) PRIMARY KEY,
    nombre TEXT NOT NULL,
    provincia TEXT NOT NULL,
    ubicacion geometry(Point,4326) NOT NULL,
    obtenido_en TIMESTAMPTZ NOT NULL,
    datos_originales JSONB NOT NULL
);
CREATE INDEX IF NOT EXISTS estaciones_aemet_geografia_gix
    ON estaciones_aemet USING GIST ((ubicacion::geography));

CREATE TABLE IF NOT EXISTS predicciones_horarias_aemet (
    municipio VARCHAR(5) NOT NULL,
    elaborado TEXT NOT NULL,
    obtenido_en TIMESTAMPTZ NOT NULL,
    datos JSONB NOT NULL,
    PRIMARY KEY (municipio, elaborado)
);
CREATE INDEX IF NOT EXISTS predicciones_horarias_ultima_idx
    ON predicciones_horarias_aemet (municipio, elaborado DESC);

COMMENT ON TABLE predicciones_horarias_aemet IS
    'Predicciones originales AEMET: conserva dias, periodos, unidades y origen. No son observaciones.';
COMMENT ON COLUMN predicciones_horarias_aemet.elaborado IS
    'Fecha de elaboracion original AEMET; no se inventa una zona horaria.';
COMMENT ON TABLE estaciones_aemet IS
    'Inventario AEMET actual; coordenadas DMS convertidas a grados decimales para asociacion aproximada.';
COMMIT;
