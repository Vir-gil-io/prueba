package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.model.seguridad.SesionResponse;
import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT para el header Authorization: Bearer <token>") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(description = "Segundos de vigencia del token", example = "900") long expiraEn,
        UsuarioResponse usuario,
        SesionResponse sesion) {
}
