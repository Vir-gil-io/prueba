package com.proyecto.servicios.service.exception;

public class PersonaNoEncontradaException extends RecursoNoEncontradoException {

    public PersonaNoEncontradaException(Integer id) {
        super("PERSONA_NO_ENCONTRADA", "No existe una persona con id " + id);
    }
}
