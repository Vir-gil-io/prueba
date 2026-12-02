package com.proyecto.servicios.service.exception;

/** El producto no está en el catálogo o no se puede pagar por este medio. */
public class ProductoNoDisponibleException extends ReglaNegocioException {

    public ProductoNoDisponibleException(String mensaje) {
        super("PRODUCTO_NO_DISPONIBLE", mensaje);
    }
}
