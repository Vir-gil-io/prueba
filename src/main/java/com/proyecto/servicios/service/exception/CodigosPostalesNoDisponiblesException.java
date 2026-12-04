package com.proyecto.servicios.service.exception;

/** Familia 503: MongoDB no respondió al consultar el catálogo de códigos postales. */
public class CodigosPostalesNoDisponiblesException extends OnboardingException {

    public CodigosPostalesNoDisponiblesException() {
        super("CATALOGO_NO_DISPONIBLE", "No pudimos consultar los códigos postales; intenta más tarde");
    }
}
