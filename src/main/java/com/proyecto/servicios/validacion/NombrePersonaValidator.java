package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

public class NombrePersonaValidator implements ConstraintValidator<NombrePersona, String> {

    static final int LONGITUD_MINIMA = 2;
    static final int LONGITUD_MAXIMA = 50;
    /** Palabras de letras Unicode separadas por espacios. */
    private static final Pattern SOLO_LETRAS_Y_ESPACIOS = Pattern.compile("^\\p{L}+( +\\p{L}+)*$");

    private boolean permitirVacio;

    @Override
    public void initialize(NombrePersona anotacion) {
        this.permitirVacio = anotacion.permitirVacio();
    }

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        if (valor == null || (permitirVacio && valor.isEmpty())) {
            return true;
        }
        String recortado = valor.trim();
        if (recortado.length() < LONGITUD_MINIMA || recortado.length() > LONGITUD_MAXIMA) {
            return rechazar(context, "debe tener entre 2 y 50 caracteres");
        }
        if (!SOLO_LETRAS_Y_ESPACIOS.matcher(recortado).matches()) {
            return rechazar(context, "solo puede contener letras y espacios");
        }
        return true;
    }

    private static boolean rechazar(ConstraintValidatorContext context, String mensaje) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensaje).addConstraintViolation();
        return false;
    }
}
