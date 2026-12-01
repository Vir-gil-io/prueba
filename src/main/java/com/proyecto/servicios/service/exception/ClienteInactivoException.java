package com.proyecto.servicios.service.exception;

/** El cliente está dado de baja: no puede tener cuentas ni usuarios activos ni modificarse. */
public class ClienteInactivoException extends ReglaNegocioException {

    public ClienteInactivoException(String mensaje) {
        super("CLIENTE_INACTIVO", mensaje);
    }
}
