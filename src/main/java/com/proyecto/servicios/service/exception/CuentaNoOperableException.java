package com.proyecto.servicios.service.exception;

/** La cuenta existe pero su estatus no permite operar (solo las cuentas ACTIVAS pueden pagar). */
public class CuentaNoOperableException extends ReglaNegocioException {

    public CuentaNoOperableException(String mensaje) {
        super("CUENTA_NO_OPERABLE", mensaje);
    }
}
