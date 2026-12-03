package io.forestguard.aemet.reader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.stereotype.Component;

import io.forestguard.aemet.dto.ObservacionDiariaAemet;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AemetJsonReader {

    private final JsonMapper mapper;

    public AemetJsonReader(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public List<ObservacionDiariaAemet> leer(Path archivo)
            throws IOException {
        var registros = mapper.readValue(
                Files.readAllBytes(archivo),
                ObservacionDiariaAemet[].class);

        if (registros == null || registros.length == 0) {
            throw new IllegalArgumentException(
                    "El archivo no contiene observaciones");
        }

        return List.of(registros);
    }
}