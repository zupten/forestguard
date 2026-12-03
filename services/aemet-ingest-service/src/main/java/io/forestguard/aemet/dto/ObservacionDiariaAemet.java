package io.forestguard.aemet.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ObservacionDiariaAemet(
        String fecha,
        String indicativo,
        String nombre,
        String provincia,
        String tmed,
        String tmin,
        String tmax,
        String prec,
        String velmedia,
        String racha,
        String dir,
        String hrMedia
) {}