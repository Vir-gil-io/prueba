package com.proyecto.servicios.service.exception;

/** Código del segundo factor incorrecto; quedan intentos (401). */
public class CodigoInvalidoException extends NoAutenticadoException {

    private final int restantes;

    public CodigoInvalidoException(int restantes) {
        super("CODIGO_INVALIDO", "El código no es correcto. "
                + (restantes == 1 ? "Te queda 1 intento" : "Te quedan " + restantes + " intentos"));
        this.restantes = restantes;
    }

    public int getRestantes() {
        return restantes;
    }
}
