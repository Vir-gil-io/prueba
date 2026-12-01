package com.proyecto.servicios.service.exception;

public class RfcDuplicadoException extends ClienteYaRegistradoException {

    public RfcDuplicadoException() {
        super("RFC_DUPLICADO", "Ya existe un cliente registrado con el RFC indicado");
    }
}
