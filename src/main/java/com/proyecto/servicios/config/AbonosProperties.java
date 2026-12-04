package com.proyecto.servicios.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

/** Abonos del ejecutivo ({@code abonos.*}). @param montoMaximo importe máximo de un solo abono */
@Validated
@ConfigurationProperties(prefix = "abonos")
public record AbonosProperties(
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) @DefaultValue("50000.00") BigDecimal montoMaximo) {
}
