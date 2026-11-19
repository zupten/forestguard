BEGIN;

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE incendios (
    numero_parte VARCHAR(32) PRIMARY KEY,
    provincia VARCHAR(10) NOT NULL,
    municipio VARCHAR(10) NOT NULL,
    fecha_deteccion TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    latitud_origen DOUBLE PRECISION NOT NULL,
    longitud_origen DOUBLE PRECISION NOT NULL,
    datum_origen VARCHAR(20) NOT NULL,
    ubicacion geometry(Point, 4326),
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT incendios_latitud_valida
        CHECK (latitud_origen BETWEEN -90 AND 90),

    CONSTRAINT incendios_longitud_valida
        CHECK (longitud_origen BETWEEN -180 AND 180)
);

CREATE INDEX incendios_ubicacion_gix
    ON incendios USING GIST (ubicacion);

COMMENT ON TABLE incendios IS
    'Incendios procedentes de EGIF, identificados por numero de parte';

COMMENT ON COLUMN incendios.fecha_deteccion IS
    'Fecha original sin zona horaria confirmada';

COMMENT ON COLUMN incendios.ubicacion IS
    'Punto en EPSG:4326; nulo hasta verificar y transformar las coordenadas originales';

COMMIT;