package com.proyecto.servicios.service.exception;

/** Familia de errores 429: hay que esperar (header {@code Retry-After}) o empezar de nuevo. */
public abstract class LimiteSolicitudesException extends OnboardingException {

    private final long segundosEspera;

    /** @param segundosEspera espera sugerida; 0 si esperar no ayuda y hay que iniciar sesión de nuevo */
    protected LimiteSolicitudesException(String tipo, String mensaje, long segundosEspera) {
        super(tipo, mensaje);
        this.segundosEspera = segundosEspera;
    }

    public long getSegundosEspera() {
        return segundosEspera;
    }
}
