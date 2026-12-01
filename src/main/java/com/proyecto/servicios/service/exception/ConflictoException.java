package com.proyecto.servicios.service.exception;

/** Familia de errores 409: el dato choca con uno ya existente (unicidad). */
public abstract class ConflictoException extends OnboardingException {

    protected ConflictoException(String tipo, String mensaje) {
        super(tipo, mensaje);
    }
}
