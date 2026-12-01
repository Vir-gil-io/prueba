package com.proyecto.servicios.service.exception;

/** Error al leer o actualizar la caché MongoDB del catálogo de productos. */
public class CatalogoCacheException extends RuntimeException {

    public CatalogoCacheException(String message, Throwable cause) {
        super(message, cause);
    }
}
