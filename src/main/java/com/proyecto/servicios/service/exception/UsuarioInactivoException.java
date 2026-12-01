package com.proyecto.servicios.service.exception;

/** El usuario existe pero está inactivo (p. ej. su cliente fue dado de baja): acceso denegado (403). */
public class UsuarioInactivoException extends OnboardingException {

    public UsuarioInactivoException() {
        super("USUARIO_INACTIVO", "El usuario está inactivo");
    }
}
