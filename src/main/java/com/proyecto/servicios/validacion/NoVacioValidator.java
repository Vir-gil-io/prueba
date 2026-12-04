package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class NoVacioValidator implements ConstraintValidator<NoVacio, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        return valor == null || !valor.isBlank();
    }
}
