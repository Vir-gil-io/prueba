package com.proyecto.servicios.service.exception;

import java.util.List;

/** La contraseña no cumple la política de seguridad. */
public class ContrasenaInvalidaException extends ValidacionException {

    /** Campo de la petición donde viene la contraseña, para señalarlo en la respuesta. */
    private final String campo;

    public ContrasenaInvalidaException(List<String> incumplimientos) {
        this("password", incumplimientos);
    }

    public ContrasenaInvalidaException(String campo, List<String> incumplimientos) {
        super("CONTRASENA_INVALIDA", "La contraseña no cumple la política de seguridad", incumplimientos);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
