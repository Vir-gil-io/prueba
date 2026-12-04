package com.proyecto.servicios.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Correo con formato válido y máximo 100 caracteres. Además de la validación de {@code @Email}
 * exige un dominio con extensión (p. ej. rechaza {@code usuario@localhost}) y, como el RFC 5321, que la
 * parte antes de @ no pase de 64 caracteres. Esa regla solo se reporta cuando hay @: un correo sin @ ya
 * tiene el mensaje de formato.
 */
@Documented
@Constraint(validatedBy = {})
@Size(max = 100, message = "no debe exceder 100 caracteres")
@Email(regexp = "^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$", message = "no tiene un formato de correo válido")
@Pattern(regexp = "^(?![^@]{65,}@).*$", message = "la parte antes de @ no debe exceder 64 caracteres")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface CorreoElectronico {

    String message() default "no es un correo electrónico válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
