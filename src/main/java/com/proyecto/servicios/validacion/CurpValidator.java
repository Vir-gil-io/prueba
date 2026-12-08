package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Locale;

/**
 * Dígito verificador de la CURP (posición 18) con el algoritmo de RENAPO. El formato lo valida el
 * {@code @Pattern} de {@link Curp}; aquí solo se revisa una CURP que ya tiene el formato correcto.
 */
public class CurpValidator implements ConstraintValidator<Curp, String> {

    private static final String DICCIONARIO = "0123456789ABCDEFGHIJKLMNÑOPQRSTUVWXYZ";
    private static final int LONGITUD_SIN_DIGITO = 17;

    private boolean verificarDigito = true;

    @Override
    public void initialize(Curp anotacion) {
        this.verificarDigito = anotacion.verificarDigito();
    }

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        if (!verificarDigito || !CoherenciaIdentidad.curpConFormato(valor)) {
            return true;
        }
        String curp = valor.toUpperCase(Locale.ROOT);
        return digitoVerificador(curp.substring(0, LONGITUD_SIN_DIGITO))
                == Character.digit(curp.charAt(LONGITUD_SIN_DIGITO), 10);
    }

    /** suma = Σ índice(curp[i]) × (18 − i) para i de 0 a 16; dígito = (10 − suma mod 10) mod 10. */
    public static int digitoVerificador(String primeros17) {
        int suma = 0;
        for (int i = 0; i < LONGITUD_SIN_DIGITO; i++) {
            suma += DICCIONARIO.indexOf(primeros17.charAt(i)) * (18 - i);
        }
        return (10 - suma % 10) % 10;
    }
}
