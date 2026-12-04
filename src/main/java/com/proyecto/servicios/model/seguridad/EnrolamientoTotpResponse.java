package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Datos para configurar la app autenticadora: la URI va en el código QR y el secreto se muestra para
 * capturarlo a mano. Solo se entregan al enrolar; después el servidor no los vuelve a mostrar.
 */
public record EnrolamientoTotpResponse(
        @Schema(example = "otpauth://totp/Ventanilla%3Ajuan.perez%40correo.com?secret=GEZD...&issuer=Ventanilla&algorithm=SHA1&digits=6&period=30")
        String uriOtpauth,
        @Schema(description = "Secreto en Base32, en grupos de 4", example = "GEZD GNBV GY3T QOJQ GEZD GNBV GY3T QOJQ")
        String secreto) {

    @Override
    public String toString() {
        return "EnrolamientoTotpResponse[***]";
    }
}
