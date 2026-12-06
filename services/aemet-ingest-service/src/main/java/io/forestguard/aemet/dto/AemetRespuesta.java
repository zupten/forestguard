package io.forestguard.aemet.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AemetRespuesta(
        Integer estado,
        String descripcion,
        String datos,
        String metadatos
) {}