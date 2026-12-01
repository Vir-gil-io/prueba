package com.proyecto.servicios.service.exception;

public class CuentaNoEncontradaException extends RecursoNoEncontradoException {

    public CuentaNoEncontradaException(String numeroCuenta) {
        super("CUENTA_NO_ENCONTRADA", "No existe la cuenta " + numeroCuenta);
    }
}
