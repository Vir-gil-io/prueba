package com.proyecto.servicios.model.seguridad;

import com.proyecto.servicios.enums.MetodoSegundoFactor;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SegundoFactorRequest(
        @Schema(example = "6f1c2f8e-3a4b-4c5d-8e9f-0a1b2c3d4e5f")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^[0-9a-f-]{36}$", message = "no tiene el formato esperado") String desafio,

        @Schema(example = "CORREO") @NotNull(message = "es obligatorio") MetodoSegundoFactor metodo,

        @Schema(example = "123456")
        @NotBlank(message = "es obligatorio") @Size(max = 20, message = "no debe exceder 20 caracteres") String codigo) {

    @Override
    public String toString() {
        return "SegundoFactorRequest[desafio=" + desafio + ", metodo=" + metodo + ", codigo=***]";
    }
}
