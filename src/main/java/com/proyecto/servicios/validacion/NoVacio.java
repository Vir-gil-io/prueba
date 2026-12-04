package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Campo opcional que, si se envía, debe tener texto: {@code null} es válido (en un PATCH significa
 * "no modificar"), pero una cadena vacía o solo con espacios se rechaza. A diferencia de
 * un {@code @Pattern} con {@code .*\S.*} no usa expresiones regulares, así que su costo es lineal.
 */
@Documented
@Constraint(validatedBy = NoVacioValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NoVacio {

    String message() default "no puede estar vacío";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
