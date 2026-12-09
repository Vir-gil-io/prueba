package com.proyecto.servicios.service.exception;

import com.proyecto.servicios.enums.MetodoSegundoFactor;

/** El usuario no tiene activado ese método de verificación (422). */
public class MetodoNoDisponibleException extends ReglaNegocioException {

    public MetodoNoDisponibleException(MetodoSegundoFactor metodo) {
        super("METODO_NO_DISPONIBLE", "La verificación con " + nombre(metodo) + " no está activada en tu cuenta");
    }

    private static String nombre(MetodoSegundoFactor metodo) {
        return switch (metodo) {
            case CORREO -> "código por correo";
            case TOTP -> "app autenticadora";
            case RECUPERACION -> "código de recuperación";
            case DISPOSITIVO -> "este dispositivo";
        };
    }
}
