package com.proyecto.servicios.client.exception;

public class GestoPagoTimeoutException extends GestoPagoIntegrationException {

    public GestoPagoTimeoutException(String message) {
        super(message);
    }

    public GestoPagoTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
