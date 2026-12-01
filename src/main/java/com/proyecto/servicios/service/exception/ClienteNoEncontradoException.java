package com.proyecto.servicios.service.exception;

public class ClienteNoEncontradoException extends RecursoNoEncontradoException {

    public ClienteNoEncontradoException(String criterio) {
        super("CLIENTE_NO_ENCONTRADO", "No existe un cliente con " + criterio);
    }
}
