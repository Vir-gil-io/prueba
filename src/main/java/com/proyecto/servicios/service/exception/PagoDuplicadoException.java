package com.proyecto.servicios.service.exception;

/** Ya existe un pago idéntico reciente con cargo vigente (doble clic o reintento con otra clave). */
public class PagoDuplicadoException extends ConflictoException {

    public PagoDuplicadoException(String mensaje) {
        super("PAGO_DUPLICADO", mensaje);
    }
}
