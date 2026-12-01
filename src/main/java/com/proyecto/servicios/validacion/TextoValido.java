package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.OverridesAttribute;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Texto libre acotado (calle, colonia, municipio, ocupación, empresa...): letras, dígitos,
 * espacios y la puntuación habitual en direcciones. Rechaza caracteres de control y de marcado
 * como {@code < > { }} para no almacenar contenido que pueda inyectarse en otra capa.
 */
@Documented
@Constraint(validatedBy = {})
@Size
@Pattern(regexp = "^[\\p{L}\\p{N} .,#'/&()\\-]*$", message = "contiene caracteres no permitidos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface TextoValido {

    @OverridesAttribute(constraint = Size.class, name = "max")
    int max();

    @OverridesAttribute(constraint = Size.class, name = "message")
    String mensajeLongitud() default "no debe exceder {max} caracteres";

    String message() default "no es un texto válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
