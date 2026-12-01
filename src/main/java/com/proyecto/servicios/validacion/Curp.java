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
 * CURP de 18 caracteres con el formato oficial de RENAPO: 4 letras, fecha AAMMDD, sexo (H/M/X),
 * entidad federativa (o NE para nacidos en el extranjero), 3 consonantes internas,
 * homoclave y dígito verificador. Se acepta en minúsculas; el servicio la guarda en mayúsculas.
 */
@Documented
@Constraint(validatedBy = {})
@Size(min = 18, max = 18, message = "debe contener exactamente 18 caracteres")
@Pattern(regexp = Curp.REGEX, flags = Pattern.Flag.CASE_INSENSITIVE, message = "no tiene un formato de CURP válido")
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Curp {

    String REGEX = "^[A-Z][AEIOUX][A-Z]{2}\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])[HMX]"
            + "(AS|BC|BS|CC|CL|CM|CS|CH|DF|DG|GT|GR|HG|JC|MC|MN|MS|NT|NL|OC|PL|QT|QR|SP|SL|SR|TC|TS|TL|VZ|YN|ZS|NE)"
            + "[B-DF-HJ-NP-TV-Z]{3}[A-Z\\d]\\d$";

    String message() default "no es una CURP válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
