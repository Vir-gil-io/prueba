package com.proyecto.servicios.service.exception;

/** Familia de errores 422: la petición es válida pero el estado actual no permite la operación. */
public abstract class ReglaNegocioException extends OnboardingException {

    protected ReglaNegocioException(String tipo, String mensaje) {
        super(tipo, mensaje);
    }
}
