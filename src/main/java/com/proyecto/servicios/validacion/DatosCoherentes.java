package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * La CURP coincide con la fecha de nacimiento y el sexo, y el RFC con la fecha. Cada diferencia se
 * reporta en el campo {@code curp} o {@code rfc}; los valores nulos o con formato inválido no se comparan
 * (los reportan sus propias validaciones).
 */
@Documented
@Constraint(validatedBy = DatosCoherentesValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface DatosCoherentes {

    String message() default "los datos de identidad no coinciden entre sí";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
