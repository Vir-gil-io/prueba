package com.proyecto.servicios.service.exception;

/**
 * La persona ya está registrada: su CURP y su RFC pertenecen a un mismo cliente existente.
 * {@link CurpDuplicadaException} y {@link RfcDuplicadoException} son casos particulares.
 */
public class ClienteYaRegistradoException extends ConflictoException {

    public ClienteYaRegistradoException() {
        this("CLIENTE_YA_REGISTRADO", "El cliente ya está registrado");
    }

    protected ClienteYaRegistradoException(String tipo, String mensaje) {
        super(tipo, mensaje);
    }
}
