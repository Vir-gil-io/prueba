package com.proyecto.servicios.service.exception;

public class UsuarioNoEncontradoException extends RecursoNoEncontradoException {

    public UsuarioNoEncontradoException(String criterio) {
        super("USUARIO_NO_ENCONTRADO", "No existe un usuario con " + criterio);
    }
}
