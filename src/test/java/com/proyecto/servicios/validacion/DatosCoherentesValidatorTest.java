package com.proyecto.servicios.validacion;

import com.proyecto.servicios.enums.EstadoCivil;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.model.onboarding.DatosPersonalesDto;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** CURP y RFC deben coincidir con la fecha de nacimiento y la CURP con el sexo ("hoy" es 2026-12-01). */
class DatosCoherentesValidatorTest {

    private static final Clock HOY = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private static final String FECHA = "no coincide con la fecha de nacimiento";
    private static final String SEXO = "no coincide con el sexo";
    private static final LocalDate NACIMIENTO = LocalDate.of(1990, 5, 15);
    private static final String CURP = "PELJ900515HDFRPN07";
    private static final String RFC = "PELJ900515AB1";

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void crearValidador() {
        factory = Validation.byDefaultProvider().configure().clockProvider(() -> HOY).buildValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void datosCoherentesNoReportan() {
        assertThat(mensajes(personales(NACIMIENTO, CURP, RFC, Sexo.H), "curp")).isEmpty();
        assertThat(mensajes(personales(NACIMIENTO, CURP.toLowerCase(), RFC.toLowerCase(), Sexo.H), "rfc")).isEmpty();
    }

    @Test
    void fechaDistintaReportaEnCurp() {
        DatosPersonalesDto datos = personales(LocalDate.of(1990, 5, 16), CURP, RFC, Sexo.H);

        assertThat(mensajes(datos, "curp")).containsExactly(FECHA);
    }

    @Test
    void sigloIncorrectoReportaEnCurp() {
        // 050220 con un dígito en la posición 17 corresponde a 1905, no a 2005.
        DatosPersonalesDto datos = personales(LocalDate.of(2005, 2, 20), "GOMA050220MJCMRN06", "GOMA050220XY2", Sexo.M);

        assertThat(mensajes(datos, "curp")).containsExactly(FECHA);
        assertThat(mensajes(datos, "rfc")).isEmpty();
        assertThat(mensajes(personales(LocalDate.of(2005, 2, 20), "GOMA050220MJCMRNA6", "GOMA050220XY2", Sexo.M), "curp"))
                .isEmpty();
    }

    @Test
    void sexoDistintoReportaEnCurp() {
        assertThat(mensajes(personales(NACIMIENTO, CURP, RFC, Sexo.M), "curp")).containsExactly(SEXO);
    }

    @Test
    void rfcDeTreceConFechaDistintaReportaEnRfc() {
        DatosPersonalesDto datos = personales(NACIMIENTO, CURP, "PELJ900516AB1", Sexo.H);

        assertThat(mensajes(datos, "rfc")).containsExactly(FECHA);
        assertThat(mensajes(datos, "curp")).isEmpty();
    }

    @Test
    void rfcDeDoceComparaLasPosicionesCuatroANueve() {
        assertThat(mensajes(personales(NACIMIENTO, CURP, "PEL900515AB1", Sexo.H), "rfc")).isEmpty();
        assertThat(mensajes(personales(NACIMIENTO, CURP, "PEL900516AB1", Sexo.H), "rfc")).containsExactly(FECHA);
    }

    @Test
    void nulosNoReportan() {
        DatosPersonalesDto datos = personales(null, null, null, null);

        assertThat(validator.validate(datos)).extracting(ConstraintViolation::getMessage)
                .noneMatch(mensaje -> mensaje.startsWith("no coincide"));
    }

    @Test
    void formatoInvalidoNoSeComparaConLaFecha() {
        assertThat(mensajes(personales(NACIMIENTO, "XX", "YY", Sexo.H), "curp")).doesNotContain(FECHA, SEXO);
        assertThat(mensajes(personales(NACIMIENTO, "XX", "YY", Sexo.H), "rfc")).doesNotContain(FECHA);
    }

    private static DatosPersonalesDto personales(LocalDate fecha, String curp, String rfc, Sexo sexo) {
        return new DatosPersonalesDto("José", null, "Pérez", "López", fecha, curp, rfc, sexo, "Mexicana",
                EstadoCivil.SOLTERO);
    }

    private static List<String> mensajes(DatosPersonalesDto datos, String campo) {
        return validator.validate(datos).stream()
                .filter(violacion -> violacion.getPropertyPath().toString().equals(campo))
                .map(ConstraintViolation::getMessage)
                .toList();
    }
}
