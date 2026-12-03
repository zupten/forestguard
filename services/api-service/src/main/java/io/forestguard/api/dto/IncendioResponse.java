package io.forestguard.api.dto;

import java.time.LocalDateTime;
import java.math.BigDecimal;

public record IncendioResponse(
        String numeroParte,
        String provincia,
        String municipio,
        LocalDateTime fechaDeteccion,
        double latitud,
        double longitud,
        String causaCodigo,
        BigDecimal superficieArbolada,
        BigDecimal superficieNoArbolada
) {}