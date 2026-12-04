package com.proyecto.servicios.model.seguridad;

import com.proyecto.servicios.enums.Plataforma;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/** Datos visibles de una sesión. Nunca incluye el {@code sid}. */
public record SesionResponse(
        Plataforma plataforma,
        @Schema(example = "Chrome en Windows") String dispositivo,
        OffsetDateTime inicio,
        OffsetDateTime ultimoUso,
        @Schema(description = "Momento en que la sesión vence aunque siga en uso") OffsetDateTime expiraMaximo) {
}
