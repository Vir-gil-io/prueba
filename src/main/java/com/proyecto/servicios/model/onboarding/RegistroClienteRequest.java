package com.proyecto.servicios.model.onboarding;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Alta de un cliente. Al registrarse se crean automáticamente su cuenta bancaria y su usuario
 * de acceso (el correo es el nombre de usuario y la contraseña se guarda cifrada con BCrypt).
 */
public record RegistroClienteRequest(
        @NotNull(message = "son obligatorios") @Valid DatosPersonalesDto datosPersonales,
        @NotNull(message = "son obligatorios") @Valid ContactoDto contacto,
        @NotNull(message = "es obligatorio") @Valid DomicilioDto domicilio,
        @NotNull(message = "es obligatoria") @Valid InformacionLaboralDto informacionLaboral,

        @Schema(example = "Segura#2024", description = "Mínimo 8 caracteres, con mayúscula, minúscula, número y carácter especial")
        @NotBlank(message = "es obligatoria") String password) {

    /** Evita que la contraseña aparezca si el objeto llega a imprimirse en un log. */
    @Override
    public String toString() {
        return "RegistroClienteRequest[datosPersonales=" + datosPersonales + ", contacto=" + contacto
                + ", domicilio=" + domicilio + ", informacionLaboral=" + informacionLaboral + ", password=***]";
    }
}
