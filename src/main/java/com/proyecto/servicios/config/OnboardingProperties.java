package com.proyecto.servicios.config;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.ZoneId;

/**
 * Parámetros de negocio del onboarding ({@code onboarding.*}). Se validan al arrancar: con un
 * saldo inicial negativo la aplicación no inicia.
 *
 * @param saldoInicial saldo con el que el sistema abre cada cuenta nueva
 * @param zonaHoraria  zona usada para interpretar los rangos de fechas de las consultas
 */
@Validated
@ConfigurationProperties(prefix = "onboarding")
public record OnboardingProperties(
        @NotNull @PositiveOrZero @Digits(integer = 13, fraction = 2) @DefaultValue("1500.00") BigDecimal saldoInicial,
        @NotBlank @DefaultValue("America/Mexico_City") String zonaHoraria) {

    public ZoneId zona() {
        return ZoneId.of(zonaHoraria);
    }
}
