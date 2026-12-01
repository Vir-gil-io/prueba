package com.proyecto.servicios.model.onboarding;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CrearCuentaRequest(
        @Schema(example = "1")
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer clienteId,

        @Schema(example = "0.00", nullable = true, description = "Opcional; si no se envía se usa el saldo inicial definido por el sistema")
        @PositiveOrZero(message = "no puede ser negativo")
        @Digits(integer = 13, fraction = 2, message = "admite hasta 13 enteros y 2 decimales") BigDecimal saldoInicial) {
}
