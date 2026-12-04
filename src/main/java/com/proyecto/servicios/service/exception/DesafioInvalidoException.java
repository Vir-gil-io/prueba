package com.proyecto.servicios.service.exception;

/** El inicio de sesión en curso no existe, venció o ya se usó (401). */
public class DesafioInvalidoException extends NoAutenticadoException {

    public DesafioInvalidoException() {
        super("DESAFIO_INVALIDO", "La verificación venció o ya se usó. Inicia sesión de nuevo");
    }
}
