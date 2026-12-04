package com.proyecto.servicios.service.exception;

/** La app autenticadora ya está activada (409). */
public class TotpYaActivoException extends ConflictoException {

    public TotpYaActivoException() {
        super("TOTP_YA_ACTIVO", "La app autenticadora ya está activada. Desactívala antes de configurarla de nuevo");
    }
}
