package com.proyecto.servicios.service.exception;

/** Código de la app autenticadora incorrecto al cambiar la configuración del segundo factor (422). */
public class CodigoIncorrectoException extends ReglaNegocioException {

    public CodigoIncorrectoException() {
        super("CODIGO_INCORRECTO", "El código de la app autenticadora no es correcto. "
                + "Revisa que la hora de tu teléfono sea automática y usa el código más reciente");
    }
}
