package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Cliente cuyo segundo factor reinicia el ejecutivo (p. ej. perdió el teléfono y sus códigos). */
public record ReinicioSegundoFactorRequest(
        @Schema(example = "1") @NotNull(message = "es obligatorio") @Positive(message = "debe ser positivo") Integer clienteId) {
}
