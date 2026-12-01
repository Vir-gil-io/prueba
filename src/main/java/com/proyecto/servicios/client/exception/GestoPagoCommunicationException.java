package com.proyecto.servicios.client.exception;

public class GestoPagoCommunicationException extends GestoPagoIntegrationException {

    public GestoPagoCommunicationException(String message) {
        super(message);
    }

    public GestoPagoCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
