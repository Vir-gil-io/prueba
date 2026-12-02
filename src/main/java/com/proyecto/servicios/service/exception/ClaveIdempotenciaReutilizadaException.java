package com.proyecto.servicios.service.exception;

/** La clave de idempotencia ya se usó para un pago con otros datos. */
public class ClaveIdempotenciaReutilizadaException extends ConflictoException {

    public ClaveIdempotenciaReutilizadaException() {
        super("CLAVE_IDEMPOTENCIA_REUTILIZADA",
                "La clave de idempotencia ya se usó para un pago con datos distintos; genere una clave nueva para cada pago");
    }
}
