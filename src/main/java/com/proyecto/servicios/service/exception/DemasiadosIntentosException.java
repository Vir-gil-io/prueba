package com.proyecto.servicios.service.exception;

/** Demasiados intentos de inicio de sesión fallidos para un correo (429). */
public class DemasiadosIntentosException extends OnboardingException {

    private final long segundosEspera;

    public DemasiadosIntentosException(long segundosEspera) {
        super("DEMASIADOS_INTENTOS", "Demasiados intentos fallidos. Intente de nuevo más tarde");
        this.segundosEspera = segundosEspera;
    }

    public long getSegundosEspera() {
        return segundosEspera;
    }
}
