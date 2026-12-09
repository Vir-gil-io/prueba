package com.proyecto.servicios.service.exception;

/** Código para restablecer la contraseña incorrecto; todavía le quedan intentos (422). */
public class CodigoRestablecimientoIncorrectoException extends ReglaNegocioException {

    private final int restantes;

    public CodigoRestablecimientoIncorrectoException(int restantes) {
        super("CODIGO_INCORRECTO", "El código no es correcto. "
                + (restantes == 1 ? "Te queda 1 intento" : "Te quedan " + restantes + " intentos"));
        this.restantes = restantes;
    }

    public int getRestantes() {
        return restantes;
    }
}
