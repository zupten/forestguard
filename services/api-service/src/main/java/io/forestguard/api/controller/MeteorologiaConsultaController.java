package io.forestguard.api.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class MeteorologiaConsultaController {
    private final JdbcTemplate jdbc;
    private final JsonMapper mapper;

    public MeteorologiaConsultaController(JdbcTemplate jdbc, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @GetMapping("/api/meteorologia/predicciones/horarias/{municipio}")
    public Map<String, Object> prediccion(@PathVariable String municipio) {
        if (!municipio.matches("[0-9]{5}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Municipio incorrecto");
        }
        var filas = jdbc.query("""
                SELECT elaborado, obtenido_en, datos::text FROM predicciones_horarias_aemet
                WHERE municipio=? ORDER BY elaborado DESC LIMIT 1
                """, (rs, i) -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("municipio", municipio);
                    fila.put("elaborado", rs.getString("elaborado"));
                    fila.put("obtenidoEn", rs.getTimestamp("obtenido_en").toInstant());
                    fila.put("fuente", "AEMET OpenData");
                    fila.put("nota", "Ultima prediccion almacenada; comprobar fechas y periodos. No se actualiza al consultar.");
                    fila.put("datos", mapper.readValue(rs.getString("datos"), Object.class));
                    return fila;
                }, municipio);
        if (filas.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sin prediccion almacenada");
        return filas.getFirst();
    }

    @GetMapping("/api/incendios/{numeroParte}/meteorologia")
    public Map<String, Object> asociar(@PathVariable String numeroParte,
                                      @RequestParam(defaultValue = "25") double radioKm) {
        if (!Double.isFinite(radioKm) || radioKm <= 0 || radioKm > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "radioKm debe estar entre 0 y 100 (sin incluir 0)");
        }
        // Vecina mas cercana ENTRE las estaciones con observacion ese mismo dia.
        // No confundir un agregado diario con el tiempo exacto de la ignicion.
        var filas = jdbc.query("""
                SELECT i.numero_parte, i.fecha_deteccion, i.ubicacion IS NOT NULL AS tiene_geometria,
                       m.estacion, m.distancia_m, m.observacion
                FROM incendios i
                LEFT JOIN LATERAL (
                    SELECT e.estacion,
                           ST_Distance(i.ubicacion::geography,e.ubicacion::geography) AS distancia_m,
                           to_jsonb(d)::text AS observacion
                    FROM estaciones_aemet e JOIN meteorologia_diaria d ON d.estacion=e.estacion
                    WHERE d.fecha=i.fecha_deteccion::date
                      AND ST_DWithin(i.ubicacion::geography,e.ubicacion::geography,?)
                    ORDER BY ST_Distance(i.ubicacion::geography,e.ubicacion::geography), e.estacion
                    LIMIT 1
                ) m ON TRUE
                WHERE i.numero_parte=?
                """, (rs, i) -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    String observacion = rs.getString("observacion");
                    fila.put("numeroParte", rs.getString("numero_parte"));
                    fila.put("fechaDeteccion", rs.getTimestamp("fecha_deteccion").toLocalDateTime());
                    fila.put("estado", !rs.getBoolean("tiene_geometria") ? "SIN_GEOMETRIA"
                            : observacion == null ? "SIN_OBSERVACION_EN_RADIO_Y_FECHA" : "ASOCIADA");
                    fila.put("radioKm", radioKm);
                    fila.put("estacion", rs.getString("estacion"));
                    fila.put("distanciaKm", observacion == null ? null : rs.getDouble("distancia_m") / 1000.0);
                    fila.put("observacionDiaria", observacion == null ? null : mapper.readValue(observacion, Object.class));
                    fila.put("criterio", "Misma fecha registrada EGIF y estacion disponible mas cercana dentro del radio.");
                    fila.put("limitacion", "Resumen diario retrospectivo, no condiciones exactas al inicio del incendio. Inventario actual, sin historial de traslados.");
                    return fila;
                }, radioKm * 1000.0, numeroParte);
        if (filas.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incendio no encontrado");
        return filas.getFirst();
    }
}
