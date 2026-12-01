package com.proyecto.servicios.model.personas;

import java.time.OffsetDateTime;

public record PersonaResponse(
        Integer id,
        String nombre,
        String apellidoPaterno,
        String apellidoMaterno,
        OffsetDateTime fechaRegistro,
        OffsetDateTime fechaActualizacion) {
}
