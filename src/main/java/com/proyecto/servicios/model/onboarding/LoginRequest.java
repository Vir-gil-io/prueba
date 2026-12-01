package com.proyecto.servicios.model.onboarding;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(example = "juan.perez@correo.com")
        @NotBlank(message = "es obligatorio") @Size(max = 100, message = "no debe exceder 100 caracteres") String correo,

        @Schema(example = "Segura#2024")
        @NotBlank(message = "es obligatoria") @Size(max = 200, message = "no debe exceder 200 caracteres") String password) {

    @Override
    public String toString() {
        return "LoginRequest[correo=" + correo + ", password=***]";
    }
}
