package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Nacionalidad, estado o país: letras, espacios y puntos, entre 2 y 50 caracteres. */
@Documented
@Constraint(validatedBy = {})
@Size(min = 2, max = 50, message = "debe tener entre 2 y 50 caracteres")
@Pattern(regexp = "^[\\p{L} .]*$", message = "solo puede contener letras, espacios y puntos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NombreLugar {

    String message() default "no es un nombre de lugar válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
