package com.proyecto.servicios.client;

import com.proyecto.servicios.client.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.client.exception.GestoPagoCommunicationException;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.client.exception.GestoPagoTimeoutException;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.stereotype.Component;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;

/**
 * Traduce errores técnicos de Feign a excepciones de dominio de la integración.
 * Centraliza la decisión de qué tipo de fallo ocurrió para no duplicar lógica
 * en el cliente ni en el servicio.
 */
@Component
public class GestoPagoExceptionMapper {

    public GestoPagoIntegrationException map(Exception exception) {
        if (exception instanceof GestoPagoIntegrationException integrationException) {
            return integrationException;
        }
        if (exception instanceof FeignException feignException) {
            return mapFeignException(feignException);
        }
        if (isTimeout(rootCause(exception))) {
            return new GestoPagoTimeoutException("Timeout al invocar el servicio externo", exception);
        }
        return new GestoPagoCommunicationException("Error de comunicación con el servicio externo", exception);
    }

    private GestoPagoIntegrationException mapFeignException(FeignException exception) {
        if (exception instanceof RetryableException || isTimeout(rootCause(exception))) {
            return new GestoPagoTimeoutException("Timeout al invocar el servicio externo", exception);
        }

        int status = exception.status();
        if (status == 401 || status == 403) {
            return new GestoPagoAuthenticationException(
                    "Autenticación rechazada por el servicio externo (HTTP " + status + ")", exception);
        }
        if (status >= 500) {
            return new GestoPagoCommunicationException(
                    "Error del servidor externo (HTTP " + status + ")", exception);
        }
        if (status >= 400) {
            return new GestoPagoResponseException(
                    "Respuesta no exitosa del servicio externo (HTTP " + status + ")", exception);
        }
        return new GestoPagoCommunicationException("Error de comunicación con el servicio externo", exception);
    }

    private boolean isTimeout(Throwable cause) {
        Throwable current = cause;
        while (current != null) {
            if (current instanceof SocketTimeoutException
                    || current instanceof TimeoutException
                    || current instanceof HttpTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }
}
