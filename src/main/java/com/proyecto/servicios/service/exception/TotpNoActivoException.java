package com.proyecto.servicios.service.exception;

/** La operación necesita la app autenticadora activada, o al menos su configuración iniciada (422). */
public class TotpNoActivoException extends ReglaNegocioException {

    public TotpNoActivoException() {
        this("La app autenticadora no está activada en tu cuenta");
    }

    public TotpNoActivoException(String mensaje) {
        super("TOTP_NO_ACTIVO", mensaje);
    }
}
