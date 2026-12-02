package com.proyecto.servicios.model.pagos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Solicita verificar ya con el proveedor un pago que sigue sin resultado definitivo. */
public record VerificacionPagoRequest(
        @Schema(description = "Folio del pago", example = "1")
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Long id) {
}
