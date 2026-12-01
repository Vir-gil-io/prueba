package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstatusCuenta;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;

import java.math.BigDecimal;

/**
 * Actualización parcial de una cuenta. Solo se puede cambiar el estatus: el número de cuenta es
 * inmutable y el saldo únicamente cambia mediante operaciones financieras.
 */
public record ActualizacionCuentaRequest(
        @Schema(example = "BLOQUEADA")
        @NotNull(message = "es obligatorio") EstatusCuenta estatus,

        @Schema(hidden = true) @Null(message = "no se puede modificar") String numeroCuenta,

        @Schema(hidden = true) @Null(message = "no se puede modificar directamente; cambia mediante operaciones")
        BigDecimal saldo) {
}
