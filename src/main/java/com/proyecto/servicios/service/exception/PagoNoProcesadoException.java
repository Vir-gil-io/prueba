package com.proyecto.servicios.service.exception;

/** Familia 502: el proveedor no procesó el pago por una falla técnica; el total ya se reintegró. */
public class PagoNoProcesadoException extends OnboardingException {

    public PagoNoProcesadoException(String mensaje) {
        super("PAGO_NO_PROCESADO", mensaje);
    }
}
