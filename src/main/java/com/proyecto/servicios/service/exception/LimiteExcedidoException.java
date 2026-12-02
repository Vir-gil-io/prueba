package com.proyecto.servicios.service.exception;

/** El pago supera el monto máximo por operación o el límite diario de la cuenta. */
public class LimiteExcedidoException extends ReglaNegocioException {

    public LimiteExcedidoException(String mensaje) {
        super("LIMITE_EXCEDIDO", mensaje);
    }
}
