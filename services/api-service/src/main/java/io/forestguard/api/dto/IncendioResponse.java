package io.forestguard.api.dto;

import java.time.LocalDateTime;

public record IncendioResponse(
        String numeroParte,
        String provincia,
        String municipio,
        LocalDateTime fechaDeteccion,
        double latitud,
        double longitud
) {}