package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.validacion.ClaveIdempotencia;
import com.proyecto.servicios.validacion.Importe;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Abono de un ejecutivo a una cuenta.
 *
 * @param claveIdempotencia la genera el front (UUID); repetir la petición con la misma clave y los
 *                          mismos datos devuelve el abono original sin sumar de nuevo
 * @param concepto          texto que verá el cliente en sus movimientos
 */
public record AbonoRequest(
        @Schema(example = "3d1c2e9a-5b0d-4a8e-9f61-2c3d4e5f6a7b")
        @NotBlank(message = "es obligatoria") @ClaveIdempotencia String claveIdempotencia,

        @Schema(example = "1234567897")
        @NotBlank(message = "es obligatorio") @NumeroCuenta String numeroCuenta,

        @Schema(example = "500.00")
        @NotNull(message = "es obligatorio") @Importe BigDecimal monto,

        @Schema(example = "Depósito en ventanilla")
        @NotBlank(message = "es obligatorio") @Size(min = 3, max = 120, message = "debe tener de 3 a 120 caracteres")
        @TextoValido(max = 120) String concepto) {
}
