package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param plataforma  desde dónde se inicia sesión; si falta se toma {@link Plataforma#WEB}
 * @param dispositivo descripción breve que se muestra al usuario en sus avisos de sesión
 */
public record LoginRequest(
        @Schema(example = "juan.perez@correo.com")
        @NotBlank(message = "es obligatorio") @Size(max = 100, message = "no debe exceder 100 caracteres") String correo,

        @Schema(example = "Segura#2024")
        @NotBlank(message = "es obligatoria") @Size(max = 200, message = "no debe exceder 200 caracteres") String password,

        @Schema(example = "WEB") Plataforma plataforma,

        @Schema(example = "Chrome en Windows") @TextoValido(max = 60) String dispositivo) {

    public LoginRequest(String correo, String password) {
        this(correo, password, null, null);
    }

    @Override
    public String toString() {
        return "LoginRequest[correo=" + correo + ", password=***, plataforma=" + plataforma + "]";
    }
}
