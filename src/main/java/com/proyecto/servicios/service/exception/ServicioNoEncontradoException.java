package com.proyecto.servicios.service.exception;

public class ServicioNoEncontradoException extends RecursoNoEncontradoException {

    public ServicioNoEncontradoException(Integer idServicio) {
        super("SERVICIO_NO_ENCONTRADO", "No existe el servicio " + idServicio + " en el catálogo");
    }
}
