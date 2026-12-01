package com.proyecto.servicios.client.exception;

public class GestoPagoAuthenticationException extends GestoPagoIntegrationException {

    public GestoPagoAuthenticationException(String message) {
        super(message);
    }

    public GestoPagoAuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
