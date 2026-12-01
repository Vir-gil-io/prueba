package com.proyecto.servicios.service.exception;

public class CurpDuplicadaException extends ClienteYaRegistradoException {

    public CurpDuplicadaException() {
        super("CURP_DUPLICADA", "Ya existe un cliente registrado con la CURP indicada");
    }
}
