package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class NombrePersonaValidator implements ConstraintValidator<NombrePersona, String> {

    static final int LONGITUD_MINIMA = 2;
    static final int LONGITUD_MAXIMA = 50;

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
        if (!soloLetrasYEspacios(recortado)) {
            return rechazar(context, "solo puede contener letras y espacios");
        }
        return true;
    }

    /**
     * Palabras de letras Unicode separadas por espacios. Como el texto ya viene recortado, basta con
     * revisar cada carácter; se evita un regex con grupos repetidos, que en entradas largas puede
     * agotar la pila.
     */
    private static boolean soloLetrasYEspacios(String texto) {
        return texto.codePoints().allMatch(caracter -> caracter == ' ' || Character.isLetter(caracter));
    }

    private static boolean rechazar(ConstraintValidatorContext context, String mensaje) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensaje).addConstraintViolation();
        return false;
    }
}
