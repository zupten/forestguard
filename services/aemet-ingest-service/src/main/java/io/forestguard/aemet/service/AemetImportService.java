package io.forestguard.aemet.service;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import io.forestguard.aemet.reader.AemetJsonReader;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;

import io.forestguard.aemet.client.AemetClient;
import io.forestguard.aemet.dto.MeteorologiaDiaria;

@Service
public class AemetImportService {

    private final AemetJsonReader reader;
    private final AemetNormalizador normalizador;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper mapper;
    private final Path archivo;
    private final String topic;
    private final AemetClient client;

    public AemetImportService(
            AemetJsonReader reader,
            AemetNormalizador normalizador,
            KafkaTemplate<String, String> kafka,
            JsonMapper mapper,
            AemetClient client,
            @Value("${forestguard.aemet.input-file}") String archivo,
            @Value("${forestguard.kafka.topic}") String topic) {
        this.reader = reader;
        this.normalizador = normalizador;
        this.kafka = kafka;
        this.mapper = mapper;
        this.archivo = Path.of(archivo);
        this.topic = topic;
        this.client = client;
    }

    public Resultado importar() throws Exception {
        var registros = reader.leer(archivo).stream()
                .map(normalizador::convertir)
                .toList();

        return publicar(registros);
    }

    public Resultado importarOnline() throws Exception {
        var registros = client.obtenerDiarios(
                "8072Y",
                LocalDate.of(2021, 7, 18),
                LocalDate.of(2021, 7, 25))
                .stream()
                .map(normalizador::convertir)
                .toList();

        return publicar(registros);
    }

    private Resultado publicar(List<MeteorologiaDiaria> registros)
            throws Exception {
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