package com.proyecto.servicios.service.exception;

/** La contraseña actual no coincide al intentar cambiarla (422); cuenta como intento fallido. */
public class ContrasenaActualIncorrectaException extends ReglaNegocioException {

    public ContrasenaActualIncorrectaException() {
        super("CONTRASENA_ACTUAL_INCORRECTA", "La contraseña actual no es correcta");
    }
}
