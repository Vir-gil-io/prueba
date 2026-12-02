package com.proyecto.servicios.service.exception;

/** El pago no existe o pertenece a otro cliente (no se distingue para no revelar folios ajenos). */
public class PagoNoEncontradoException extends RecursoNoEncontradoException {

    public PagoNoEncontradoException(Long id) {
        super("PAGO_NO_ENCONTRADO", "No existe el pago " + id + " entre los pagos del cliente autenticado");
    }
}
