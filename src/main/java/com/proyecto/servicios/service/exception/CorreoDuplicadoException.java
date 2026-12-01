package com.proyecto.servicios.service.exception;

public class CorreoDuplicadoException extends ConflictoException {

    public CorreoDuplicadoException() {
        super("CORREO_DUPLICADO", "El correo electrónico ya está registrado");
    }
}
