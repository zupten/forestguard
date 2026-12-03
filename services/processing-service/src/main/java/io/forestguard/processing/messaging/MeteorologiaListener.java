package io.forestguard.processing.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import io.forestguard.processing.dto.MeteorologiaDiaria;
import io.forestguard.processing.repository.MeteorologiaRepository;
import tools.jackson.databind.json.JsonMapper;

@Component
public class MeteorologiaListener {

    private static final Logger log =
            LoggerFactory.getLogger(MeteorologiaListener.class);

    private final JsonMapper mapper;
    private final MeteorologiaRepository repository;

    public MeteorologiaListener(
            JsonMapper mapper,
            MeteorologiaRepository repository) {
        this.mapper = mapper;
        this.repository = repository;
    }

    @KafkaListener(
            topics = "${forestguard.kafka.weather-topic}",
            groupId = "${forestguard.kafka.weather-group}")
    public void recibir(ConsumerRecord<String, String> mensaje) {
        if (mensaje.value() == null) {
            throw new IllegalArgumentException("Mensaje sin contenido");
        }

        MeteorologiaDiaria dato = mapper.readValue(
                mensaje.value(), MeteorologiaDiaria.class);

        if (dato == null
                || dato.estacion() == null
                || dato.estacion().isBlank()
                || dato.fecha() == null) {
            throw new IllegalArgumentException(
                    "Observacion sin estacion o fecha");
        }

        String clave = dato.estacion() + "|" + dato.fecha();

        if (!clave.equals(mensaje.key())) {
            throw new IllegalArgumentException(
                    "La clave no coincide con la estacion y fecha");
        }

        repository.guardarOActualizar(dato);

        log.info("Meteorologia guardada: clave={}, offset={}",
                clave, mensaje.offset());
    }
}