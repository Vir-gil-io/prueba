package com.proyecto.servicios.model.onboarding;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT para el header Authorization: Bearer <token>") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(description = "Segundos de vigencia del token", example = "3600") long expiraEn,
        UsuarioResponse usuario) {
}
