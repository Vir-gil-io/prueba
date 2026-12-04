package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DesafioRequest(
        @Schema(example = "6f1c2f8e-3a4b-4c5d-8e9f-0a1b2c3d4e5f")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^[0-9a-f-]{36}$", message = "no tiene el formato esperado") String desafio) {
}
