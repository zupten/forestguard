package io.forestguard.processing.messaging;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ProductoMeteorologicoListener {
    private final JdbcTemplate jdbc;
    private final JsonMapper mapper;

    public ProductoMeteorologicoListener(JdbcTemplate jdbc, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "weather-products-raw", groupId = "forestguard-weather-products-v1")
    @Transactional
    public void recibir(ConsumerRecord<String, String> mensaje) {
        var p = mapper.readValue(mensaje.value(), Producto.class);
        if (p == null || p.identificador() == null || p.datosJson() == null
                || !(p.tipo() + "|" + p.identificador()).equals(mensaje.key())) {
            throw new IllegalArgumentException("Producto meteorologico o clave incorrectos");
        }
        OffsetDateTime obtenido = Instant.parse(p.obtenidoEn()).atOffset(java.time.ZoneOffset.UTC);
        switch (p.tipo()) {
            case "ESTACION" -> guardarEstacion(p, obtenido);
            case "PREDICCION_HORARIA" -> guardarPrediccion(p, obtenido);
            default -> throw new IllegalArgumentException("Tipo meteorologico desconocido");
        }
    }

    private void guardarEstacion(Producto p, OffsetDateTime obtenido) {
        var datos = mapper.readValue(p.datosJson(), Estacion[].class);
        if (datos == null || datos.length != 1 || !p.identificador().equals(datos[0].indicativo())) {
            throw new IllegalArgumentException("Estacion incorrecta");
        }
        var e = datos[0];
        if (e.nombre() == null || e.provincia() == null) {
            throw new IllegalArgumentException("Estacion incompleta");
        }
        double lat = coordenada(e.latitud(), true);
        double lon = coordenada(e.longitud(), false);
        jdbc.update("""
                INSERT INTO estaciones_aemet
                    (estacion,nombre,provincia,ubicacion,obtenido_en,datos_originales)
                VALUES (?,?,?,ST_SetSRID(ST_MakePoint(?,?),4326),?,CAST(? AS jsonb))
                ON CONFLICT (estacion) DO UPDATE SET
                    nombre=EXCLUDED.nombre, provincia=EXCLUDED.provincia,
                    ubicacion=EXCLUDED.ubicacion, obtenido_en=EXCLUDED.obtenido_en,
                    datos_originales=EXCLUDED.datos_originales
                WHERE EXCLUDED.obtenido_en >= estaciones_aemet.obtenido_en
                """, e.indicativo(), e.nombre(), e.provincia(), lon, lat, obtenido, p.datosJson());
    }

    private void guardarPrediccion(Producto p, OffsetDateTime obtenido) {
        var datos = mapper.readValue(p.datosJson(), Prediccion[].class);
        if (datos == null || datos.length != 1 || datos[0].id() == null
                || !p.identificador().equals(String.format("%05d", datos[0].id()))
                || datos[0].elaborado() == null || datos[0].prediccion() == null
                || !(datos[0].prediccion().get("dia") instanceof List<?> dias) || dias.isEmpty()) {
            throw new IllegalArgumentException("Prediccion incompleta");
        }
        // ISO local suministrado por AEMET, conservado sin convertir a UTC.
        LocalDateTime.parse(datos[0].elaborado());
        jdbc.update("""
                INSERT INTO predicciones_horarias_aemet(municipio,elaborado,obtenido_en,datos)
                VALUES (?,?,?,CAST(? AS jsonb))
                ON CONFLICT (municipio,elaborado) DO UPDATE SET
                    obtenido_en=EXCLUDED.obtenido_en, datos=EXCLUDED.datos
                WHERE EXCLUDED.obtenido_en >= predicciones_horarias_aemet.obtenido_en
                """, p.identificador(), datos[0].elaborado(), obtenido, p.datosJson());
    }

    // Inventario AEMET: DDMMSSN / DDDMMSSW (tambien acepta longitud de 6 digitos).
    private static double coordenada(String texto, boolean latitud) {
        if (texto == null || !texto.matches(latitud ? "[0-9]{6}[NS]" : "[0-9]{6,7}[EW]")) {
            throw new IllegalArgumentException("Coordenada DMS no reconocida: " + texto);
        }
        int n = texto.length() - 1;
        int grados = Integer.parseInt(texto.substring(0, n - 4));
        int minutos = Integer.parseInt(texto.substring(n - 4, n - 2));
        int segundos = Integer.parseInt(texto.substring(n - 2, n));
        double valor = grados + minutos / 60.0 + segundos / 3600.0;
        if (minutos >= 60 || segundos >= 60 || valor > (latitud ? 90 : 180)) {
            throw new IllegalArgumentException("Coordenada fuera de rango");
        }
        return texto.endsWith("S") || texto.endsWith("W") ? -valor : valor;
    }

    public record Producto(String tipo, String identificador, String obtenidoEn, String datosJson) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Estacion(String indicativo, String nombre, String provincia, String latitud, String longitud) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Prediccion(Integer id, String elaborado, Map<String, Object> prediccion) {}
}
