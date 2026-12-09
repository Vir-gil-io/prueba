package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.model.seguridad.DispositivoRecordadoResponse;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT para el header Authorization: Bearer <token>") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(description = "Segundos de vigencia del token", example = "900") long expiraEn,
        UsuarioResponse usuario,
        SesionResponse sesion,
        @Schema(description = "Llave del dispositivo recordado; solo cuando el cliente pidió recordar el dispositivo")
        DispositivoRecordadoResponse dispositivo) {

    public LoginResponse(String token, String tipo, long expiraEn, UsuarioResponse usuario, SesionResponse sesion) {
        this(token, tipo, expiraEn, usuario, sesion, null);
    }

    public LoginResponse conDispositivo(DispositivoRecordadoResponse dispositivo) {
        return new LoginResponse(token, tipo, expiraEn, usuario, sesion, dispositivo);
    }

    /** Sin el token ni la llave: no deben acabar en un registro. */
    @Override
    public String toString() {
        return "LoginResponse[token=***, tipo=" + tipo + ", expiraEn=" + expiraEn + ", usuario=" + usuario
                + ", sesion=" + sesion + ", dispositivo=" + dispositivo + "]";
    }
}
