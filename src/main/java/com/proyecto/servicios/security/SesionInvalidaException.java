package com.proyecto.servicios.security;

import java.util.Map;

/**
 * El token apunta a una sesión que ya no autoriza el acceso. {@link #getMotivo()} es el {@code tipo}
 * estable que recibe el cliente (401) para explicar al usuario qué pasó.
 */
public class SesionInvalidaException extends RuntimeException {

    private static final Map<String, String> MENSAJES = Map.of(
            JwtAuthenticationFilter.SESION_REEMPLAZADA,
            "Tu sesión se cerró porque se inició sesión en otro dispositivo",
            JwtAuthenticationFilter.SESION_EXPIRADA, "Tu sesión expiró; inicia sesión de nuevo",
            JwtAuthenticationFilter.SESION_CERRADA, "La sesión fue cerrada; inicia sesión de nuevo",
            JwtAuthenticationFilter.TOKEN_INVALIDO, "El token no es válido");

    private final String motivo;

    public SesionInvalidaException(String motivo) {
        super(mensajePara(motivo));
        this.motivo = motivo;
    }

    public String getMotivo() {
        return motivo;
    }

    /** Mensaje para el usuario según el motivo; {@code null} si el motivo no es de sesión. */
    public static String mensajePara(String motivo) {
        return motivo == null ? null : MENSAJES.get(motivo);
    }
}
