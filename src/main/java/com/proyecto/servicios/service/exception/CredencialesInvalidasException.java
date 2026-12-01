package com.proyecto.servicios.service.exception;

/**
 * Correo o contraseña incorrectos (401). El mensaje es el mismo exista o no el usuario, para no
 * revelar qué correos están registrados.
 */
public class CredencialesInvalidasException extends OnboardingException {

    public CredencialesInvalidasException() {
        super("CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos");
    }
}
