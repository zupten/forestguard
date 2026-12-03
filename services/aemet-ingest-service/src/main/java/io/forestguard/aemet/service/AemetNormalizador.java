package io.forestguard.aemet.service;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import io.forestguard.aemet.dto.MeteorologiaDiaria;
import io.forestguard.aemet.dto.ObservacionDiariaAemet;

@Component
public class AemetNormalizador {

    public MeteorologiaDiaria convertir(ObservacionDiariaAemet dato) {
        String estacion = obligatorio(dato.indicativo(), "indicativo");
        LocalDate fecha = LocalDate.parse(
                obligatorio(dato.fecha(), "fecha"));

        String prec = limpiar(dato.prec());
        String estadoPrec;
        BigDecimal precipitacion = null;

        if (prec == null) {
            estadoPrec = "SIN_DATO";
        } else if ("Ip".equalsIgnoreCase(prec)) {
            estadoPrec = "INAPRECIABLE";
        } else if ("Acum".equalsIgnoreCase(prec)) {
            estadoPrec = "ACUMULADA";
        } else {
            precipitacion = noNegativo(prec);
            estadoPrec = "MEDIDA";
        }

        BigDecimal direccion = numero(dato.dir());
        String estadoDireccion;

        if (direccion == null
                || direccion.compareTo(BigDecimal.valueOf(88)) == 0) {
            direccion = null;
            estadoDireccion = "SIN_DATO";
        } else if (direccion.compareTo(BigDecimal.valueOf(99)) == 0) {
            direccion = null;
            estadoDireccion = "VARIABLE";
        } else {
            if (direccion.signum() < 0
                    || direccion.compareTo(BigDecimal.valueOf(36)) > 0) {
                throw new IllegalArgumentException(
                        "Direccion de racha fuera de rango: " + dato.dir());
            }
            direccion = direccion.multiply(BigDecimal.TEN);
            estadoDireccion = "MEDIDA";
        }

        BigDecimal humedad = noNegativo(dato.hrMedia());
        if (humedad != null
                && humedad.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(
                    "Humedad fuera de rango: " + dato.hrMedia());
        }

        return new MeteorologiaDiaria(
                estacion,
                obligatorio(dato.nombre(), "nombre"),
                obligatorio(dato.provincia(), "provincia"),
                fecha,
                numero(dato.tmed()),
                numero(dato.tmin()),
                numero(dato.tmax()),
                precipitacion,
                estadoPrec,
                noNegativo(dato.velmedia()),
                noNegativo(dato.racha()),
                direccion,
                estadoDireccion,
                humedad
        );
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private String obligatorio(String valor, String campo) {
        String resultado = limpiar(valor);
        if (resultado == null) {
            throw new IllegalArgumentException(
                    "Campo obligatorio ausente: " + campo);
        }
        return resultado;
    }

    private BigDecimal numero(String valor) {
        String texto = limpiar(valor);
        if (texto == null) {
            return null;
        }
        // Un valor inesperado provoca un error; no se convierte en cero.
        return new BigDecimal(texto.replace(',', '.'));
    }

    private BigDecimal noNegativo(String valor) {
        BigDecimal numero = numero(valor);
        if (numero != null && numero.signum() < 0) {
            throw new IllegalArgumentException(
                    "Valor negativo no permitido: " + valor);
        }
        return numero;
    }
}