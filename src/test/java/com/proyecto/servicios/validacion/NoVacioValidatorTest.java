package com.proyecto.servicios.validacion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NoVacioValidatorTest {

    private final NoVacioValidator validador = new NoVacioValidator();

    @Test
    void nullSignificaNoModificarYEsValido() {
        assertThat(validador.isValid(null, null)).isTrue();
    }

    @Test
    void rechazaCadenasVaciasOSoloConEspacios() {
        assertThat(validador.isValid("", null)).isFalse();
        assertThat(validador.isValid(" \t\n ", null)).isFalse();
    }

    @Test
    void aceptaTextoAunqueTengaEspaciosAlrededorYEsLinealEnEntradasLargas() {
        assertThat(validador.isValid("  Reforma  ", null)).isTrue();
        assertThat(validador.isValid(" ".repeat(100_000) + "x", null)).isTrue();
    }
}
