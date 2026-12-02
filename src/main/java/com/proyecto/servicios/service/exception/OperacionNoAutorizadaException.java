package com.proyecto.servicios.service.exception;

/** Familia 403: el usuario está autenticado pero no puede operar sobre el recurso indicado. */
public class OperacionNoAutorizadaException extends OnboardingException {

    public OperacionNoAutorizadaException(String mensaje) {
        super("OPERACION_NO_AUTORIZADA", mensaje);
    }
}
