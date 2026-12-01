package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.PositiveOrZero;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Número de página de una consulta paginada: empieza en 0. {@code null} usa la primera página. */
@Documented
@Constraint(validatedBy = {})
@PositiveOrZero(message = "no puede ser negativa")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NumeroPagina {

    String message() default "no es un número de página válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
