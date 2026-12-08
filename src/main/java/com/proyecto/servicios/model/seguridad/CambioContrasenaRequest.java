package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param actual contraseña con la que el usuario entró
 * @param nueva  contraseña nueva; debe cumplir la política y ser distinta de la actual
 */
public record CambioContrasenaRequest(
        @Schema(example = "Segura#2024")
        @NotBlank(message = "es obligatoria") @Size(max = 200, message = "no debe exceder 200 caracteres") String actual,

        @Schema(example = "Nueva#Clave2026")
        @NotBlank(message = "es obligatoria") @Size(max = 200, message = "no debe exceder 200 caracteres") String nueva) {

    @Override
    public String toString() {
        return "CambioContrasenaRequest[actual=***, nueva=***]";
    }
}
