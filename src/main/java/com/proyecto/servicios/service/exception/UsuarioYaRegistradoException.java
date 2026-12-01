package com.proyecto.servicios.service.exception;

/** Cada cliente puede tener únicamente un usuario de acceso. */
public class UsuarioYaRegistradoException extends ConflictoException {

    public UsuarioYaRegistradoException() {
        super("USUARIO_YA_REGISTRADO", "El cliente ya tiene un usuario de acceso");
    }
}
