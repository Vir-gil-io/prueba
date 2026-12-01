package com.proyecto.servicios.service.exception;

/** Familia de errores 404: el recurso solicitado no existe. */
public abstract class RecursoNoEncontradoException extends OnboardingException {

    protected RecursoNoEncontradoException(String tipo, String mensaje) {
        super(tipo, mensaje);
    }
}
