package com.proyecto.servicios.validacion;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Dígito verificador de la CURP con el algoritmo de RENAPO. */
class CurpValidatorTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    private final CurpValidator curpValidator = new CurpValidator();

    record ConCurp(@Curp String curp) {
    }

    record BusquedaPorCurp(@Curp(verificarDigito = false) String curp) {
    }

    @BeforeAll
    static void crearValidador() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void ejemploDelInstructivoDeRenapoEsValido() {
        assertThat(curpValidator.isValid("HEGG560427MVZRRL04", null)).isTrue();
    }

    @Test
    void aceptaMinusculas() {
        assertThat(curpValidator.isValid("hegg560427mvzrrl04", null)).isTrue();
    }

    @Test
    void nacidoDesde2000UsaLetraEnLaPosicion17() {
        assertThat(curpValidator.isValid("GOMA050220MJCMRNA6", null)).isTrue();
    }

    @Test
    void digitoIncorrectoEsInvalido() {
        assertThat(curpValidator.isValid("PELJ900515HDFRPN09", null)).isFalse();
        assertThat(CurpValidator.digitoVerificador("PELJ900515HDFRPN0")).isEqualTo(7);
        assertThat(curpValidator.isValid("PELJ900515HDFRPN07", null)).isTrue();
    }

    @Test
    void formatoInvalidoLoDejaAPattern() {
        assertThat(curpValidator.isValid("XX", null)).isTrue();
        assertThat(curpValidator.isValid(null, null)).isTrue();
    }

    @Test
    void elDigitoIncorrectoSeReportaConSuPropioMensaje() {
        assertThat(validator.validate(new ConCurp("PELJ900515HDFRPN09")))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("el dígito verificador no corresponde");
    }

    /** Buscar por CURP no exige el dígito: los clientes registrados antes de esta regla deben poder encontrarse. */
    @Test
    void laBusquedaNoExigeElDigitoVerificador() {
        assertThat(validator.validate(new BusquedaPorCurp("PELJ900515HDFRPN09"))).isEmpty();
        assertThat(validator.validate(new BusquedaPorCurp("XX"))).isNotEmpty();
    }
}
