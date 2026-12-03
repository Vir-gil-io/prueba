package com.proyecto.servicios.model.onboarding;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.proyecto.servicios.enums.Rol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/** Datos públicos de un usuario: nunca incluye el hash de la contraseña. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UsuarioResponse(
        Integer id,
        @Schema(description = "Cliente titular; no existe para un ejecutivo") Integer clienteId,
        @Schema(description = "CLIENTE o EJECUTIVO: el front decide qué pantallas mostrar") Rol rol,
        String correo,
        boolean activo,
        OffsetDateTime fechaCreacion,
        OffsetDateTime fechaActualizacion,
        OffsetDateTime ultimoAcceso) {
}
