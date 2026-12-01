package com.proyecto.servicios.validacion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PoliticaContrasenaTest {

    private final PoliticaContrasena politica = new PoliticaContrasena();

    @Test
    void contrasenaQueCumpleTodasLasReglas() {
        assertThat(politica.incumplimientos("Segura#2024")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Seg#202|Debe tener al menos 8 caracteres",
            "segura#2024|Debe contener al menos una letra mayúscula",
            "SEGURA#2024|Debe contener al menos una letra minúscula",
            "Segura#Clave|Debe contener al menos un número",
            "Segura2024|Debe contener al menos un carácter especial",
            "Segura #2024|No debe contener espacios"})
    void cadaReglaIncumplidaSeReporta(String contrasena, String regla) {
        assertThat(politica.incumplimientos(contrasena)).containsExactly(regla);
    }

    @Test
    void masDe72BytesSeRechazaPorqueBcryptLosTruncaria() {
        assertThat(politica.incumplimientos("Aa1#" + "x".repeat(69))).containsExactly("No debe exceder 72 bytes");
    }

    @Test
    void contrasenaNula() {
        assertThat(politica.incumplimientos(null)).containsExactly("La contraseña es obligatoria");
    }
}
