package com.proyecto.servicios.service.exception;

/** Familia de errores 401 del inicio de sesión: la identidad no quedó comprobada. */
public abstract class NoAutenticadoException extends OnboardingException {

    protected NoAutenticadoException(String tipo, String mensaje) {
        super(tipo, mensaje);
    }
}
