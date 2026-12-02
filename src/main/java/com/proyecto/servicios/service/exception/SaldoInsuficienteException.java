package com.proyecto.servicios.service.exception;

/** El saldo disponible de la cuenta no cubre el total del pago. */
public class SaldoInsuficienteException extends ReglaNegocioException {

    public SaldoInsuficienteException() {
        super("SALDO_INSUFICIENTE", "El saldo disponible de la cuenta no cubre el total del pago (monto más comisión)");
    }
}
