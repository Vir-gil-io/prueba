package com.proyecto.servicios.service.exception;

/** El monto no corresponde al precio o a las restricciones del producto. */
public class MontoInvalidoException extends ReglaNegocioException {

    public MontoInvalidoException(String mensaje) {
        super("MONTO_INVALIDO", mensaje);
    }
}
