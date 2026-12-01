package com.proyecto.servicios.model.personas;

import com.proyecto.servicios.validacion.NombrePersona;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Actualización parcial de una persona: {@code id} la identifica y no cambia; solo se modifican los
 * campos enviados. En el apellido materno, una cadena vacía lo elimina.
 */
public record ActualizacionPersonaRequest(
        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer id,
        @NombrePersona String nombre,
        @NombrePersona String apellidoPaterno,
        @Schema(description = "Cadena vacía para eliminarlo")
        @NombrePersona(permitirVacio = true) String apellidoMaterno) {

    /** {@code true} si la petición no trae ningún cambio (el {@code id} solo identifica a la persona). */
    public boolean estaVacia() {
        return nombre == null && apellidoPaterno == null && apellidoMaterno == null;
    }
}
