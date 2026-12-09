package com.proyecto.servicios.model.seguridad;

import com.proyecto.servicios.validacion.CorreoElectronico;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** @param correo correo con el que el usuario inicia sesión */
public record SolicitudRecuperacionRequest(
        @Schema(example = "juan.perez@correo.com")
        @NotBlank(message = "es obligatorio") @CorreoElectronico String correo) {
}
