package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Código postal de exactamente 5 dígitos. */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = "^\\d{5}$", message = "debe contener exactamente 5 dígitos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface CodigoPostal {

    String message() default "debe contener exactamente 5 dígitos";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
