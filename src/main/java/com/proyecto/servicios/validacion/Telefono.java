package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Teléfono de exactamente 10 dígitos, sin espacios, guiones ni prefijo internacional. */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = "^\\d{10}$", message = "debe contener exactamente 10 dígitos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Telefono {

    String message() default "debe contener exactamente 10 dígitos";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
