package com.proyecto.servicios.validacion;

import com.proyecto.servicios.model.onboarding.DatosPersonalesDto;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class DatosCoherentesValidator implements ConstraintValidator<DatosCoherentes, DatosPersonalesDto> {

    static final String NO_COINCIDE_FECHA = "no coincide con la fecha de nacimiento";
    static final String NO_COINCIDE_SEXO = "no coincide con el sexo";

    @Override
    public boolean isValid(DatosPersonalesDto datos, ConstraintValidatorContext context) {
        if (datos == null) {
            return true;
        }
        LocalDate fecha = datos.fechaNacimiento();
        String curp = datos.curp();
        String rfc = datos.rfc();
        boolean curpComparable = CoherenciaIdentidad.curpConFormato(curp);
        boolean valido = true;
        if (fecha != null && curpComparable && !CoherenciaIdentidad.curpCoincideConFecha(curp, fecha)) {
            valido = reportar(context, "curp", NO_COINCIDE_FECHA);
        }
        if (datos.sexo() != null && curpComparable && !CoherenciaIdentidad.curpCoincideConSexo(curp, datos.sexo())) {
            valido = reportar(context, "curp", NO_COINCIDE_SEXO);
        }
        if (fecha != null && CoherenciaIdentidad.rfcConFormato(rfc) && !CoherenciaIdentidad.rfcCoincideConFecha(rfc, fecha)) {
            valido = reportar(context, "rfc", NO_COINCIDE_FECHA);
        }
        return valido;
    }

    /** @return siempre {@code false}, para marcar el objeto como inválido */
    private static boolean reportar(ConstraintValidatorContext context, String campo, String mensaje) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensaje).addPropertyNode(campo).addConstraintViolation();
        return false;
    }
}
