package com.proyecto.servicios.client.exception;

/**
 * Excepción base para fallos de integración con GestoPago.
 * Los mensajes están pensados para ser registrados en logs y devueltos al cliente
 * sin incluir tokens, credenciales ni el payload de la respuesta.
 */
public class GestoPagoIntegrationException extends RuntimeException {

    public GestoPagoIntegrationException(String message) {
        super(message);
    }

    public GestoPagoIntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
