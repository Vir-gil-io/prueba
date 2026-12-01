package com.proyecto.servicios.model.onboarding;

import java.time.OffsetDateTime;

/** Datos públicos de un usuario: nunca incluye el hash de la contraseña. */
public record UsuarioResponse(
        Integer id,
        Integer clienteId,
        String correo,
        boolean activo,
        OffsetDateTime fechaCreacion,
        OffsetDateTime fechaActualizacion,
        OffsetDateTime ultimoAcceso) {
}
