package io.forestguard.processing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MeteorologiaDiaria(
        String estacion,
        String nombre,
        String provincia,
        LocalDate fecha,
        BigDecimal temperaturaMediaC,
        BigDecimal temperaturaMinimaC,
        BigDecimal temperaturaMaximaC,
        BigDecimal precipitacionMm,
        String estadoPrecipitacion,
        BigDecimal vientoMedioMs,
        BigDecimal rachaMaximaMs,
        BigDecimal direccionRachaGrados,
        String estadoDireccionRacha,
        BigDecimal humedadMediaPct
) {}