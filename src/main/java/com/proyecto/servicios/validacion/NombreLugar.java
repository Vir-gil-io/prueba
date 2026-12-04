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

/**
 * Nacionalidad, estado o país, entre 2 y 50 caracteres: letras, espacios, puntos, guiones, apóstrofos
 * (recto o tipográfico) y paréntesis, para aceptar todos los nombres del catálogo de países, como
 * "Côte d’Ivoire", "Guinea-Bisáu" o "Myanmar (Birmania)".
 */
@Documented
@Constraint(validatedBy = {})
@Size(min = 2, max = 50, message = "debe tener entre 2 y 50 caracteres")
@Pattern(regexp = "^[\\p{L} .'’()-]*$",
        message = "solo puede contener letras, espacios, puntos, guiones, apóstrofos y paréntesis")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NombreLugar {

    String message() default "no es un nombre de lugar válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
