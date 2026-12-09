package com.proyecto.servicios.service.exception;

/**
 * No hay un código vigente para restablecer la contraseña: venció, ya se usó, se agotaron sus intentos
 * o nunca se pidió. El mensaje no distingue el caso para no revelar si el correo existe (422).
 */
public class CodigoRestablecimientoNoVigenteException extends ReglaNegocioException {

    public CodigoRestablecimientoNoVigenteException() {
        super("CODIGO_NO_VIGENTE", "Este código ya no sirve: venció, ya se usó o se agotaron sus intentos. "
                + "Pide uno nuevo");
    }
}
