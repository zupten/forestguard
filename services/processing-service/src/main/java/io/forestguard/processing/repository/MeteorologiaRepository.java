package io.forestguard.processing.repository;

import java.sql.Date;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.forestguard.processing.dto.MeteorologiaDiaria;

@Repository
public class MeteorologiaRepository {

    private final JdbcTemplate jdbc;

    public MeteorologiaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void guardarOActualizar(MeteorologiaDiaria dato) {
        jdbc.update("""
                INSERT INTO meteorologia_diaria (
                    estacion, fecha, nombre, provincia,
                    temperatura_media_c, temperatura_minima_c,
                    temperatura_maxima_c, precipitacion_mm,
                    estado_precipitacion, viento_medio_ms,
                    racha_maxima_ms, direccion_racha_grados,
                    estado_direccion_racha, humedad_media_pct
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (estacion, fecha) DO UPDATE SET
                    nombre = EXCLUDED.nombre,
                    provincia = EXCLUDED.provincia,
                    temperatura_media_c = EXCLUDED.temperatura_media_c,
                    temperatura_minima_c = EXCLUDED.temperatura_minima_c,
                    temperatura_maxima_c = EXCLUDED.temperatura_maxima_c,
                    precipitacion_mm = EXCLUDED.precipitacion_mm,
                    estado_precipitacion = EXCLUDED.estado_precipitacion,
                    viento_medio_ms = EXCLUDED.viento_medio_ms,
                    racha_maxima_ms = EXCLUDED.racha_maxima_ms,
                    direccion_racha_grados = EXCLUDED.direccion_racha_grados,
                    estado_direccion_racha = EXCLUDED.estado_direccion_racha,
                    humedad_media_pct = EXCLUDED.humedad_media_pct
                """,
                dato.estacion(),
                Date.valueOf(dato.fecha()),
                dato.nombre(),
                dato.provincia(),
                dato.temperaturaMediaC(),
                dato.temperaturaMinimaC(),
                dato.temperaturaMaximaC(),
                dato.precipitacionMm(),
                dato.estadoPrecipitacion(),
                dato.vientoMedioMs(),
                dato.rachaMaximaMs(),
                dato.direccionRachaGrados(),
                dato.estadoDireccionRacha(),
                dato.humedadMediaPct()
        );
    }
}