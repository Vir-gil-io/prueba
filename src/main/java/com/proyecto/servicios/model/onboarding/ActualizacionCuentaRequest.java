package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.validacion.NumeroCuenta;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;

import java.math.BigDecimal;

/**
 * Actualización parcial de una cuenta. {@code numeroCuenta} identifica la cuenta y no cambia; solo
 * se puede cambiar el estatus. El saldo únicamente cambia mediante operaciones financieras: si se
 * envía se rechaza la petición.
 */
public record ActualizacionCuentaRequest(
        @Schema(description = "Cuenta a modificar", example = "1234567897", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "es obligatorio") @NumeroCuenta String numeroCuenta,

        @Schema(example = "BLOQUEADA", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "es obligatorio") EstatusCuenta estatus,

        @Schema(hidden = true) @Null(message = "no se puede modificar directamente; cambia mediante operaciones")
        BigDecimal saldo) {
}
