package com.proyecto.servicios.service.exception;

/** Demasiados códigos incorrectos en el mismo inicio de sesión (429). Esperar no lo desbloquea. */
public class DesafioBloqueadoException extends LimiteSolicitudesException {

    public DesafioBloqueadoException() {
        super("DESAFIO_BLOQUEADO", "Demasiados códigos incorrectos. Inicia sesión de nuevo para recibir otro", 0);
    }
}
