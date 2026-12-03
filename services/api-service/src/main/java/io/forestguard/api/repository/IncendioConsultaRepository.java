package io.forestguard.api.repository;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import io.forestguard.api.dto.IncendioResponse;

@Repository
public class IncendioConsultaRepository {

    private final JdbcTemplate jdbc;

    public IncendioConsultaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<IncendioResponse> consultarTodosConUbicacion() {
        return jdbc.query("""
                SELECT numero_parte, provincia, municipio, fecha_deteccion,
                       ST_Y(ubicacion) AS latitud,
                       ST_X(ubicacion) AS longitud,
    					causa_codigo, superficie_arbolada, superficie_no_arbolada
                FROM incendios
                WHERE ubicacion IS NOT NULL
                ORDER BY fecha_deteccion, numero_parte
                """,
                (rs, rowNum) -> new IncendioResponse(
                        rs.getString("numero_parte"),
                        rs.getString("provincia"),
                        rs.getString("municipio"),
                        rs.getTimestamp("fecha_deteccion").toLocalDateTime(),
                        rs.getDouble("latitud"),
                        rs.getDouble("longitud"),
                        rs.getString("causa_codigo"),
                        rs.getBigDecimal("superficie_arbolada"),
                        rs.getBigDecimal("superficie_no_arbolada")
                )
        );
    }
}