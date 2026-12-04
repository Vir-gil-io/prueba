package com.proyecto.servicios.service.exception;

import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.seguridad.SesionResponse;

/**
 * La identidad quedó comprobada, pero el usuario ya tiene una sesión activa (409). El cliente muestra
 * dónde está abierta y, si el usuario confirma, llama a {@code /auth/sesion/reemplazo}.
 */
public class SesionActivaException extends ConflictoException {

    private final transient SesionResponse sesion;

    public SesionActivaException(SesionResponse sesion) {
        super("SESION_ACTIVA", "Ya tienes una sesión abierta en " + donde(sesion.plataforma())
                + ". Si continúas aquí, esa sesión se cerrará");
        this.sesion = sesion;
    }

    public SesionResponse getSesion() {
        return sesion;
    }

    private static String donde(Plataforma plataforma) {
        return plataforma == Plataforma.MOVIL ? "la app móvil" : "la web";
    }
}
