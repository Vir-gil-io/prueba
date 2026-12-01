package com.proyecto.servicios.model.personas;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Persona a eliminar, identificada por su id. Antes se eliminaba por nombre, que no es único: podía
 * borrar a una persona distinta de la esperada.
 */
public record EliminacionPersonaRequest(
        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer id) {
}
