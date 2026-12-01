package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Registros por página: de 1 a 100. {@code null} usa el tamaño por omisión (20). */
@Documented
@Constraint(validatedBy = {})
@Min(value = 1, message = "debe ser al menos 1")
@Max(value = 100, message = "no puede ser mayor a 100")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface TamanioPagina {

    String message() default "no es un tamaño de página válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
