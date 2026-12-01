package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.Telefono;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ContactoDto(
        @Schema(example = "juan.perez@correo.com")
        @NotBlank(message = "es obligatorio") @CorreoElectronico String correo,

        @Schema(example = "5512345678")
        @NotBlank(message = "es obligatorio") @Telefono String telefonoMovil,

        @Schema(example = "5587654321", nullable = true)
        @Telefono String telefonoAlternativo) {
}
