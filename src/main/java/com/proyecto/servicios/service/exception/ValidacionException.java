package com.proyecto.servicios.service.exception;

import java.util.List;

/** Error de validación (400) detectado en la capa de servicio, con el detalle de cada regla incumplida. */
public class ValidacionException extends OnboardingException {

    private final List<String> detalles;

    public ValidacionException(String mensaje) {
        this("ERROR_VALIDACION", mensaje, List.of());
    }

    public ValidacionException(String mensaje, List<String> detalles) {
        this("ERROR_VALIDACION", mensaje, detalles);
    }

    protected ValidacionException(String tipo, String mensaje, List<String> detalles) {
        super(tipo, mensaje);
        this.detalles = List.copyOf(detalles);
    }

    public List<String> getDetalles() {
        return detalles;
    }
}
