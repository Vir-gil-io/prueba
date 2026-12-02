package com.proyecto.servicios.service.exception;

/** Familia 503: la integración no está configurada o disponible; no se realizó ningún cargo. */
public class PagosNoDisponiblesException extends OnboardingException {

    public PagosNoDisponiblesException(String mensaje) {
        super("PAGOS_NO_DISPONIBLES", mensaje);
    }
}
