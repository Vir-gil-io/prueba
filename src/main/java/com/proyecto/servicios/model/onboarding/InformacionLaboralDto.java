package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record InformacionLaboralDto(
        @Schema(example = "Ingeniero de software")
        @NotBlank(message = "es obligatoria") @TextoValido(max = 60) String ocupacion,

        @Schema(example = "Tecnología Mexicana S.A. de C.V.")
        @NotBlank(message = "es obligatoria") @TextoValido(max = 100) String empresa,

        @Schema(example = "35000.00")
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor a cero")
        @Digits(integer = 10, fraction = 2, message = "admite hasta 10 enteros y 2 decimales") BigDecimal ingresoMensual) {
}
