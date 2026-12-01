package com.proyecto.servicios.service.exception;

/**
 * Base de las excepciones de negocio del onboarding. {@link #getTipo()} es un identificador estable
 * (p. ej. {@code CURP_DUPLICADA}) que la API devuelve para que el cliente reaccione sin depender
 * del texto. El código HTTP lo decide el manejador de errores según la familia de la excepción.
 */
public abstract class OnboardingException extends RuntimeException {

    private final String tipo;

    protected OnboardingException(String tipo, String mensaje) {
        super(mensaje);
        this.tipo = tipo;
    }

    public String getTipo() {
        return tipo;
    }
}
