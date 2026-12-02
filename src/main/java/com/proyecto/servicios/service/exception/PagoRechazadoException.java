package com.proyecto.servicios.service.exception;

/** El proveedor rechazó el pago; el total ya se reintegró a la cuenta. */
public class PagoRechazadoException extends ReglaNegocioException {

    public PagoRechazadoException(String mensaje) {
        super("PAGO_RECHAZADO", mensaje);
    }
}
