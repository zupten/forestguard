package io.forestguard.processing.dto;

import java.time.LocalDateTime;
import java.math.BigDecimal;

public record IncendioEgif(
        String numeroParte,
        String provincia,
        String municipio,
        LocalDateTime fechaDeteccion,
        Double latitud,
        Double longitud,
        String datumOrigen,
        String causaCodigo,
        BigDecimal superficieArbolada,
        BigDecimal superficieNoArbolada
) {
}