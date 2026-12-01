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
 * RFC de 12 o 13 caracteres: 3 letras (persona moral) o 4 letras (persona física), fecha AAMMDD
 * y homoclave de 3 caracteres. Se acepta en minúsculas; el servicio lo guarda en mayúsculas.
 */
@Documented
@Constraint(validatedBy = {})
@Size(min = 12, max = 13, message = "debe contener 12 o 13 caracteres")
@Pattern(regexp = Rfc.REGEX, flags = Pattern.Flag.CASE_INSENSITIVE, message = "no tiene un formato de RFC válido")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Rfc {

    String REGEX = "^[A-ZÑ&]{3,4}\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])[A-Z\\d]{2}[A\\d]$";

    String message() default "no es un RFC válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
