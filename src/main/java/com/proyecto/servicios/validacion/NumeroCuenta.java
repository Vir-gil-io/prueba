package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Número de cuenta bancaria: exactamente 10 dígitos. {@code null} es válido (combinar con {@code @NotBlank} si es obligatorio). */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = "^\\d{10}$", message = "debe contener exactamente 10 dígitos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NumeroCuenta {

    String message() default "no es un número de cuenta válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
