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
    public boolean guardarSiNoExiste(IncendioEgif incendio) {
        // Correspondencia verificada para la muestra EGIF actual.
        if (!"2".equals(incendio.datumOrigen())) {
            throw new IllegalArgumentException(
                    "Datum de origen no soportado: " + incendio.datumOrigen()
            );
        }

        int filas = jdbc.update("""
                INSERT INTO incendios (
                    numero_parte, provincia, municipio, fecha_deteccion,
                    latitud_origen, longitud_origen, datum_origen, ubicacion
                )
                VALUES (
                    ?, ?, ?, ?, ?, ?, ?,
                    ST_Transform(
                        ST_SetSRID(ST_MakePoint(?, ?), 4258),
                        4326
                    )
                )
                ON CONFLICT (numero_parte) DO NOTHING
                """,
                incendio.numeroParte(),
                incendio.provincia(),
                incendio.municipio(),
                Timestamp.valueOf(incendio.fechaDeteccion()),
                incendio.latitud(),
                incendio.longitud(),
                incendio.datumOrigen(),
                incendio.longitud(),
                incendio.latitud()
        );

        return filas == 1;
    }
}