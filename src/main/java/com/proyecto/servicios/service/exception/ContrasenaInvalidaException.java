package com.proyecto.servicios.service.exception;

import java.util.List;

/** La contraseña no cumple la política de seguridad. */
public class ContrasenaInvalidaException extends ValidacionException {

    public ContrasenaInvalidaException(List<String> incumplimientos) {
        super("CONTRASENA_INVALIDA", "La contraseña no cumple la política de seguridad", incumplimientos);
    }
}
