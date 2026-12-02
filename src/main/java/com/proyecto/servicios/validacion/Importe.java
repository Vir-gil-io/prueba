package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Importe en pesos: mayor a cero, con máximo 10 enteros y 2 decimales (no se aceptan fracciones de centavo).
 * {@code null} es válido (combinar con {@code @NotNull}). */
@Documented
@Constraint(validatedBy = {})
@DecimalMin(value = "0.01", message = "debe ser mayor a cero")
@Digits(integer = 10, fraction = 2, message = "debe tener máximo 10 enteros y 2 decimales")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Importe {

    String message() default "no es un importe válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
