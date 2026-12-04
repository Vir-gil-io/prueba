package com.proyecto.servicios.service.exception;

/** La clave de idempotencia ya se usó para una operación con otros datos. */
public class ClaveIdempotenciaReutilizadaException extends ConflictoException {

    public ClaveIdempotenciaReutilizadaException() {
        this("La clave de idempotencia ya se usó para un pago con datos distintos; genere una clave nueva para cada pago");
    }

    public ClaveIdempotenciaReutilizadaException(String mensaje) {
        super("CLAVE_IDEMPOTENCIA_REUTILIZADA", mensaje);
    }
}
