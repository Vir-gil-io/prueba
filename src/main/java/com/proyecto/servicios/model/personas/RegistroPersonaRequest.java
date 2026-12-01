package com.proyecto.servicios.model.personas;

import com.proyecto.servicios.validacion.NombrePersona;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** Alta de una persona. El id y las fechas los asigna el servidor. */
public record RegistroPersonaRequest(
        @Schema(example = "María", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "es obligatorio") @NombrePersona String nombre,
        @Schema(example = "Hernández", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "es obligatorio") @NombrePersona String apellidoPaterno,
        @Schema(example = "Ruiz", description = "Opcional")
        @NombrePersona String apellidoMaterno) {
}
