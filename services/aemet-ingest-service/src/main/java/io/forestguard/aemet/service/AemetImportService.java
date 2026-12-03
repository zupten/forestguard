package io.forestguard.aemet.service;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import io.forestguard.aemet.reader.AemetJsonReader;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AemetImportService {

    private final AemetJsonReader reader;
    private final AemetNormalizador normalizador;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper mapper;
    private final Path archivo;
    private final String topic;

    public AemetImportService(
            AemetJsonReader reader,
            AemetNormalizador normalizador,
            KafkaTemplate<String, String> kafka,
            JsonMapper mapper,
            @Value("${forestguard.aemet.input-file}") String archivo,
            @Value("${forestguard.kafka.topic}") String topic) {
        this.reader = reader;
        this.normalizador = normalizador;
        this.kafka = kafka;
        this.mapper = mapper;
        this.archivo = Path.of(archivo);
        this.topic = topic;
    }

    public Resultado importar() throws Exception {
        // Validar todos los registros antes de comenzar los envíos.
        var registros = reader.leer(archivo).stream()
                .map(normalizador::convertir)
                .toList();

        int confirmados = 0;

        for (var registro : registros) {
            String clave = registro.estacion() + "|" + registro.fecha();
            String contenido = mapper.writeValueAsString(registro);

            try {
                kafka.send(topic, clave, contenido)
                        .get(30, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw exception;
            }

            confirmados++;
        }

        return new Resultado(registros.size(), confirmados, topic);
    }

    public record Resultado(int leidos, int confirmados, String topic) {}
}