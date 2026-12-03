package io.forestguard.processing.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import io.forestguard.processing.dto.IncendioEgif;
import io.forestguard.processing.repository.IncendioRepository;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IncendioListener {

    private static final Logger log =
            LoggerFactory.getLogger(IncendioListener.class);

    private final JsonMapper jsonMapper;
    private final IncendioRepository repository;

    public IncendioListener(
            JsonMapper jsonMapper,
            IncendioRepository repository) {
        this.jsonMapper = jsonMapper;
        this.repository = repository;
    }

    @KafkaListener(topics = "${forestguard.kafka.topic}")
    public void recibir(ConsumerRecord<String, String> mensaje) {
        if (mensaje.value() == null) {
            throw new IllegalArgumentException("Mensaje sin contenido");
        }

        IncendioEgif incendio = jsonMapper.readValue(
                mensaje.value(), IncendioEgif.class);

        validar(incendio);

        if (!incendio.numeroParte().equals(mensaje.key())) {
            throw new IllegalArgumentException(
                    "La clave no coincide con el numero de parte");
        }

        boolean insertado = repository.guardarOActualizar(incendio);

        log.info(
                "Parte={}, resultado={}, particion={}, offset={}",
                incendio.numeroParte(),
                insertado ? "guardado/actualizado" : "sin cambios",
                mensaje.partition(),
                mensaje.offset()
        );
    }

    private void validar(IncendioEgif incendio) {
        if (incendio == null
                || vacio(incendio.numeroParte())
                || vacio(incendio.provincia())
                || vacio(incendio.municipio())
                || vacio(incendio.datumOrigen())
                || incendio.fechaDeteccion() == null) {
            throw new IllegalArgumentException(
                    "Mensaje con campos obligatorios ausentes");
        }

        if (!coordenadaValida(incendio.latitud(), -90, 90)
                || !coordenadaValida(incendio.longitud(), -180, 180)) {
            throw new IllegalArgumentException("Coordenadas no validas");
        }
    }

    private boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private boolean coordenadaValida(Double valor, double minimo, double maximo) {
        return valor != null
                && Double.isFinite(valor)
                && valor >= minimo
                && valor <= maximo;
    }
}