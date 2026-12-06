package io.forestguard.aemet.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.forestguard.aemet.client.AemetClient;
import io.forestguard.aemet.dto.MeteorologiaDiaria;
import io.forestguard.aemet.service.AemetNormalizador;

@RestController
@RequestMapping("/api/aemet")
public class AemetOnlineController {

    private final AemetClient client;
    private final AemetNormalizador normalizador;

    public AemetOnlineController(
            AemetClient client,
            AemetNormalizador normalizador) {
        this.client = client;
        this.normalizador = normalizador;
    }

    @GetMapping("/preview/online")
    public Preview online() {
        var registros = client.obtenerDiarios(
                "8072Y",
                LocalDate.of(2021, 7, 18),
                LocalDate.of(2021, 7, 25))
                .stream()
                .map(normalizador::convertir)
                .toList();

        return new Preview(
                registros.size(),
                registros.stream().limit(3).toList());
    }

    public record Preview(
            int total,
            List<MeteorologiaDiaria> ejemplos
    ) {}
}