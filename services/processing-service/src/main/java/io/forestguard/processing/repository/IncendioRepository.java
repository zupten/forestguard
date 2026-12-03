package io.forestguard.processing.repository;

import java.sql.Timestamp;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.forestguard.processing.dto.IncendioEgif;

@Repository
public class IncendioRepository {

    private final JdbcTemplate jdbc;

    public IncendioRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public boolean guardarOActualizar(IncendioEgif incendio) {
        // Correspondencia verificada para la muestra EGIF actual.
        if (!"2".equals(incendio.datumOrigen())) {
            throw new IllegalArgumentException(
                    "Datum de origen no soportado: " + incendio.datumOrigen()
            );
        }

        int filas = jdbc.update("""
                INSERT INTO incendios (
                    numero_parte, provincia, municipio, fecha_deteccion,
                    latitud_origen, longitud_origen, datum_origen, ubicacion,
                    causa_codigo, superficie_arbolada, superficie_no_arbolada
                )
                VALUES (
                    ?, ?, ?, ?, ?, ?, ?,
                    ST_Transform(
                        ST_SetSRID(ST_MakePoint(?, ?), 4258),
                        4326
                    ),
                    ?, ?, ?
                )
                ON CONFLICT (numero_parte) DO UPDATE SET
                    causa_codigo = COALESCE(
                        EXCLUDED.causa_codigo, incendios.causa_codigo),
                    superficie_arbolada = COALESCE(
                        EXCLUDED.superficie_arbolada, incendios.superficie_arbolada),
                    superficie_no_arbolada = COALESCE(
                        EXCLUDED.superficie_no_arbolada, incendios.superficie_no_arbolada)
                """,
                incendio.numeroParte(),
                incendio.provincia(),
                incendio.municipio(),
                Timestamp.valueOf(incendio.fechaDeteccion()),
                incendio.latitud(),
                incendio.longitud(),
                incendio.datumOrigen(),
                incendio.longitud(),
                incendio.latitud(),
                incendio.causaCodigo(),
                incendio.superficieArbolada(),
                incendio.superficieNoArbolada()
        );

        return filas == 1;
    }
}