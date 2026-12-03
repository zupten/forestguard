package io.forestguard.aemet.controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.forestguard.aemet.dto.ObservacionDiariaAemet;
import io.forestguard.aemet.reader.AemetJsonReader;

import io.forestguard.aemet.dto.MeteorologiaDiaria;
import io.forestguard.aemet.service.AemetNormalizador;

@RestController
@RequestMapping("/api/aemet")
public class AemetController {

    private final AemetJsonReader reader;
    private final Path archivo;
    private final AemetNormalizador normalizador;
    
    public AemetController(
            AemetJsonReader reader,
            AemetNormalizador normalizador,
            @Value("${forestguard.aemet.input-file}") String archivo) {
        this.reader = reader;
        this.normalizador = normalizador;
        this.archivo = Path.of(archivo);
    }

    @GetMapping("/preview")
    public Preview preview() throws IOException {
        var registros = reader.leer(archivo);
        return new Preview(
                registros.size(),
                registros.stream().limit(3).toList());
    }

    public record Preview(
            int total,
            List<ObservacionDiariaAemet> ejemplos
    ) {}
    
    @GetMapping("/preview/normalizado")
    public PreviewNormalizado previewNormalizado() throws IOException {
        var registros = reader.leer(archivo).stream()
                .map(normalizador::convertir)
                .toList();

        return new PreviewNormalizado(
                registros.size(),
                registros.stream().limit(3).toList());
    }

    public record PreviewNormalizado(
            int total,
            List<MeteorologiaDiaria> ejemplos
    ) {}
}