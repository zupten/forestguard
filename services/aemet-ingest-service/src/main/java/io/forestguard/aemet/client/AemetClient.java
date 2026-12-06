package io.forestguard.aemet.client;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import io.forestguard.aemet.dto.AemetRespuesta;
import io.forestguard.aemet.dto.ObservacionDiariaAemet;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AemetClient {

    private final RestClient http;
    private final JsonMapper mapper;
    private final String apiKey;

    public AemetClient(
            JsonMapper mapper,
            @Value("${forestguard.aemet.api-key}") String apiKey) {
        this.mapper = mapper;
        this.apiKey = apiKey;

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(30_000);

        this.http = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public List<ObservacionDiariaAemet> obtenerDiarios(
            String estacion, LocalDate desde, LocalDate hasta) {

        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("Rango de fechas incorrecto");
        }

        String json = descargar(
                "/valores/climatologicos/diarios/datos"
                + "/fechaini/{desde}/fechafin/{hasta}/estacion/{estacion}",
                desde + "T00:00:00UTC", hasta + "T23:59:59UTC", estacion);
        var registros = mapper.readValue(json, ObservacionDiariaAemet[].class);
        if (registros == null || registros.length == 0) {
            throw new IllegalStateException("AEMET no contiene observaciones");
        }
        return List.of(registros);
    }

    public String obtenerPrediccionHoraria(String municipio) {
        return descargar("/prediccion/especifica/municipio/horaria/{municipio}", municipio);
    }

    public String obtenerEstacion(String estacion) {
        return descargar("/valores/climatologicos/inventarioestaciones/estaciones/{estacion}", estacion);
    }

    private String descargar(String ruta, Object... parametros) {
        var respuesta = http.get()
                .uri("https://opendata.aemet.es/opendata/api" + ruta, parametros)
                .header("api_key", apiKey)
                .retrieve().body(AemetRespuesta.class);

        if (respuesta == null || !Integer.valueOf(200).equals(respuesta.estado())) {
            throw new IllegalStateException(
                    "AEMET no devolvio datos. Estado: "
                    + (respuesta == null ? "sin respuesta" : respuesta.estado()));
        }

        if (respuesta.datos() == null || respuesta.datos().isBlank()) {
            throw new IllegalStateException("AEMET no devolvio URL de descarga");
        }

        URI descarga = URI.create(respuesta.datos());

        if (!"https".equalsIgnoreCase(descarga.getScheme())
                || !"opendata.aemet.es".equalsIgnoreCase(descarga.getHost())) {
            throw new IllegalStateException("URL de descarga AEMET inesperada");
        }

        // Segunda petición: descargar los datos, sin reenviar la API key.
        String json = http.get()
                .uri(descarga)
                .retrieve()
                .body(String.class);

        if (json == null || json.isBlank()) {
            throw new IllegalStateException("Descarga AEMET vacia");
        }

        return json;
    }
}
