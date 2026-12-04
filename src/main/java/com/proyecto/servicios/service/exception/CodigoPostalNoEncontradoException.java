package com.proyecto.servicios.service.exception;

public class CodigoPostalNoEncontradoException extends RecursoNoEncontradoException {

    public CodigoPostalNoEncontradoException() {
        super("CODIGO_POSTAL_NO_ENCONTRADO", "No encontramos este código postal");
    }
}
