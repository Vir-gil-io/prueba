package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Referencia de un recibo (número de servicio, contrato o código de barras): de 1 a 100 letras o dígitos,
 * sin espacios ni símbolos. {@code null} es válido: la exige o la prohíbe el tipo de producto. */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = "^[A-Za-z0-9]{1,100}$", message = "debe tener de 1 a 100 letras o dígitos, sin espacios ni símbolos")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ReferenciaPago {

    String message() default "no es una referencia válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
