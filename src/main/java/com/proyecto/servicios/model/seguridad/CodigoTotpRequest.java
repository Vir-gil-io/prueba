package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Código de 6 dígitos de la app autenticadora, para confirmar cambios en el segundo factor. */
public record CodigoTotpRequest(
        @Schema(example = "123456")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^\\d{6}$", message = "debe tener 6 dígitos") String codigo) {

    @Override
    public String toString() {
        return "CodigoTotpRequest[codigo=***]";
    }
}
