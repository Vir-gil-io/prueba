package com.proyecto.servicios.controller;

import com.proyecto.servicios.client.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.client.exception.GestoPagoCommunicationException;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.client.exception.GestoPagoTimeoutException;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.GestoPagoErrorResponse;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Convierte fallos de integración en respuestas HTTP claras, sin filtrar credenciales.
 * Precedencia máxima: se evalúa antes que {@link OnboardingExceptionHandler}, que tiene el
 * manejador genérico de {@code Exception}.
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GestoPagoExceptionHandler {

    @ExceptionHandler(GestoPagoAuthenticationException.class)
    public ResponseEntity<GenericResponse> handleAuthentication(GestoPagoAuthenticationException exception) {
        return build(HttpStatus.UNAUTHORIZED, "No fue posible autenticar con el servicio externo", exception);
    }

    @ExceptionHandler(GestoPagoTimeoutException.class)
    public ResponseEntity<GenericResponse> handleTimeout(GestoPagoTimeoutException exception) {
        return build(HttpStatus.GATEWAY_TIMEOUT, "El servicio externo no respondió en el tiempo esperado", exception);
    }

    @ExceptionHandler(GestoPagoResponseException.class)
    public ResponseEntity<GestoPagoErrorResponse> handleResponse(GestoPagoResponseException exception) {
        log.warn("Fallo de integración GestoPago ({}): {}",
                exception.getClass().getSimpleName(), exception.getMessage());

        GestoPagoErrorResponse response = new GestoPagoErrorResponse();
        response.setCodigo(1);
        response.setMensaje("El servicio externo devolvió una respuesta no válida");
        response.setCodigoProveedor(exception.getCodigoProveedor());
        response.setMensajeProveedor(exception.getMensajeProveedor());
        return new ResponseEntity<>(response, HttpStatus.BAD_GATEWAY);
    }

    @ExceptionHandler({GestoPagoCommunicationException.class, GestoPagoIntegrationException.class})
    public ResponseEntity<GenericResponse> handleCommunication(GestoPagoIntegrationException exception) {
        return build(HttpStatus.BAD_GATEWAY, "No fue posible completar la consulta al servicio externo", exception);
    }

    @ExceptionHandler(CatalogoCacheException.class)
    public ResponseEntity<GenericResponse> handleCache(CatalogoCacheException exception) {
        log.error("No fue posible consultar la caché MongoDB ({}): {}",
                exception.getClass().getSimpleName(), exception.getMessage());
        GenericResponse response = new GenericResponse();
        response.setCodigo(1);
        response.setMensaje("No fue posible consultar la caché de productos");
        return new ResponseEntity<>(response, HttpStatus.SERVICE_UNAVAILABLE);
    }

    private ResponseEntity<GenericResponse> build(HttpStatus status, String mensaje, Exception exception) {
        log.warn("Fallo de integración GestoPago ({}): {}", exception.getClass().getSimpleName(), exception.getMessage());
        GenericResponse response = new GenericResponse();
        response.setCodigo(1);
        response.setMensaje(mensaje);
        return new ResponseEntity<>(response, status);
    }
}
