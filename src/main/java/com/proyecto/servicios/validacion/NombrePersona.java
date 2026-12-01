package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nombre o apellido: solo letras (incluye acentos y Ñ) y espacios, entre 2 y 50 caracteres.
 *
 * <p>{@code null} es válido (la obligatoriedad se expresa con {@code @NotBlank}). Con
 * {@link #permitirVacio()} una cadena vacía también es válida: en una actualización parcial
 * significa "borrar el valor" de un campo opcional.</p>
 */
@Documented
@Constraint(validatedBy = NombrePersonaValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NombrePersona {

    String message() default "solo puede contener letras y espacios, entre 2 y 50 caracteres";

    boolean permitirVacio() default false;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
