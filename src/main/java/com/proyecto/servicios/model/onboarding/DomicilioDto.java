package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.validacion.CodigoPostal;
import com.proyecto.servicios.validacion.NombreLugar;
import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record DomicilioDto(
        @Schema(example = "Av. Insurgentes Sur")
        @NotBlank(message = "es obligatoria") @TextoValido(max = 100) String calle,

        @Schema(example = "1234")
        @NotBlank(message = "es obligatorio") @TextoValido(max = 10) String numeroExterior,

        @Schema(example = "4B", nullable = true)
        @TextoValido(max = 10) String numeroInterior,

        @Schema(example = "Del Valle")
        @NotBlank(message = "es obligatoria") @TextoValido(max = 80) String colonia,

        @Schema(example = "Benito Juárez")
        @NotBlank(message = "es obligatorio") @TextoValido(max = 80) String municipio,

        @Schema(example = "Ciudad de México")
        @NotBlank(message = "es obligatorio") @NombreLugar String estado,

        @Schema(example = "03100")
        @NotBlank(message = "es obligatorio") @CodigoPostal String codigoPostal,

        @Schema(example = "México")
        @NotBlank(message = "es obligatorio") @NombreLugar String pais) {
}
