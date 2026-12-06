package io.forestguard.aemet.controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import io.forestguard.aemet.client.AemetClient;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/aemet")
public class AemetProductosController {
    private final AemetClient client;
    private final JsonMapper mapper;
    private final KafkaTemplate<String, String> kafka;
    private static final String TOPIC = "weather-products-raw";

    public AemetProductosController(AemetClient client, JsonMapper mapper,
                                    KafkaTemplate<String, String> kafka) {
        this.client = client;
        this.mapper = mapper;
        this.kafka = kafka;
    }

    @GetMapping("/predicciones/horarias/{municipio}")
    public Object preview(@PathVariable String municipio) {
        validar(municipio, "[0-9]{5}");
        String json = client.obtenerPrediccionHoraria(municipio);
        validarPrediccion(json, municipio);
        return mapper.readValue(json, Object.class);
    }

    @PostMapping("/predicciones/horarias/{municipio}/importar")
    public Resultado importarPrediccion(@PathVariable String municipio) throws Exception {
        validar(municipio, "[0-9]{5}");
        String json = client.obtenerPrediccionHoraria(municipio);
        validarPrediccion(json, municipio);
        return publicar("PREDICCION_HORARIA", municipio, json);
    }

    @PostMapping("/estaciones/{estacion}/importar")
    public Resultado importarEstacion(@PathVariable String estacion) throws Exception {
        validar(estacion, "[A-Za-z0-9]{1,20}");
        String json = client.obtenerEstacion(estacion);
        var estaciones = mapper.readValue(json, Estacion[].class);
        if (estaciones == null || estaciones.length != 1
                || !estacion.equals(estaciones[0].indicativo())) {
            throw new IllegalStateException("Inventario no coincide con la estacion solicitada");
        }
        return publicar("ESTACION", estacion, json);
    }

    private void validarPrediccion(String json, String municipio) {
        var datos = mapper.readValue(json, Prediccion[].class);
        if (datos == null || datos.length != 1 || datos[0].id() == null
                || !municipio.equals(String.format("%05d", datos[0].id()))
                || datos[0].elaborado() == null || datos[0].prediccion() == null
                || !(datos[0].prediccion().get("dia") instanceof List<?> dias) || dias.isEmpty()) {
            throw new IllegalStateException("Prediccion AEMET incompleta o municipio incorrecto");
        }
    }

    private Resultado publicar(String tipo, String identificador, String json) throws Exception {
        var producto = new Producto(tipo, identificador, Instant.now().toString(), json);
        try {
            kafka.send(TOPIC, tipo + "|" + identificador,
                    mapper.writeValueAsString(producto)).get(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        }
        // Confirmacion de Kafka, no de persistencia en PostgreSQL.
        return new Resultado(1, TOPIC, identificador);
    }

    private void validar(String valor, String patron) {
        if (!valor.matches(patron)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificador incorrecto");
        }
    }

    public record Producto(String tipo, String identificador, String obtenidoEn, String datosJson) {}
    public record Resultado(int confirmados, String topic, String identificador) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Estacion(String indicativo) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Prediccion(Integer id, String elaborado, Map<String, Object> prediccion) {}
}
