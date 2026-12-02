package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Clave de idempotencia que genera el cliente (se recomienda un UUID): de 8 a 64 letras, dígitos o guiones.
 * {@code null} es válido (combinar con {@code @NotBlank}). */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = "^[A-Za-z0-9-]{8,64}$", message = "debe tener de 8 a 64 letras, dígitos o guiones (se recomienda un UUID)")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ClaveIdempotencia {

    String message() default "no es una clave de idempotencia válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
