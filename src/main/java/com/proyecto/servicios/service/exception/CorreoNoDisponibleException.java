package com.proyecto.servicios.service.exception;

/** Familia 503: el proveedor de correo no está configurado o no respondió; el envío no se hizo. */
public class CorreoNoDisponibleException extends OnboardingException {

    public CorreoNoDisponibleException() {
        super("CORREO_NO_DISPONIBLE", "No pudimos enviar el correo en este momento. Intenta de nuevo en unos minutos");
    }
}
