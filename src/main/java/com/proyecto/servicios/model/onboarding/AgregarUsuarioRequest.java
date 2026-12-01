package com.proyecto.servicios.model.onboarding;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Crea el usuario de acceso de un cliente que aún no tiene uno. El correo es el del cliente. */
public record AgregarUsuarioRequest(
        @Schema(example = "1")
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer clienteId,

        @Schema(example = "Segura#2024")
        @NotBlank(message = "es obligatoria") String password) {

    @Override
    public String toString() {
        return "AgregarUsuarioRequest[clienteId=" + clienteId + ", password=***]";
    }
}
