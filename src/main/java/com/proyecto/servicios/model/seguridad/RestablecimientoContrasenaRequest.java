package com.proyecto.servicios.model.seguridad;

import com.proyecto.servicios.validacion.CorreoElectronico;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param correo correo al que llegó el código
 * @param codigo código de 6 dígitos del correo
 * @param nueva  contraseña nueva; debe cumplir la política
 */
public record RestablecimientoContrasenaRequest(
        @Schema(example = "juan.perez@correo.com")
        @NotBlank(message = "es obligatorio") @CorreoElectronico String correo,

        @Schema(example = "482193")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "debe tener 6 dígitos") String codigo,

        @Schema(example = "Nueva#Clave2026")
        @NotBlank(message = "es obligatoria") @Size(max = 200, message = "no debe exceder 200 caracteres") String nueva) {

    @Override
    public String toString() {
        return "RestablecimientoContrasenaRequest[correo=" + correo + ", codigo=***, nueva=***]";
    }
}
