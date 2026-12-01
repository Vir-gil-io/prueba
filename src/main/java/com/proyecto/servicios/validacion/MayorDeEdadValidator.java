package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;
import java.time.Period;

public class MayorDeEdadValidator implements ConstraintValidator<MayorDeEdad, LocalDate> {

    private int edadMinima;
    private int edadMaxima;

    @Override
    public void initialize(MayorDeEdad anotacion) {
        this.edadMinima = anotacion.edadMinima();
        this.edadMaxima = anotacion.edadMaxima();
    }

    @Override
    public boolean isValid(LocalDate fechaNacimiento, ConstraintValidatorContext context) {
        if (fechaNacimiento == null) {
            return true;
        }
        LocalDate hoy = LocalDate.now(context.getClockProvider().getClock());
        if (fechaNacimiento.isAfter(hoy)) {
            // La fecha futura la reporta @Past con su propio mensaje.
            return true;
        }
        int edad = Period.between(fechaNacimiento, hoy).getYears();
        if (edad > edadMaxima) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("no puede indicar una edad mayor a " + edadMaxima + " años")
                    .addConstraintViolation();
            return false;
        }
        return edad >= edadMinima;
    }
}
