package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fecha de nacimiento de una persona mayor de edad (18 años cumplidos o más) y con una edad
 * plausible (como máximo {@link #edadMaxima()} años). La fecha actual se toma del
 * {@code ClockProvider} de Bean Validation, por lo que las pruebas pueden fijarla.
 */
@Documented
@Constraint(validatedBy = MayorDeEdadValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MayorDeEdad {

    String message() default "el cliente debe ser mayor de edad (18 años o más)";

    int edadMinima() default 18;

    int edadMaxima() default 120;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
