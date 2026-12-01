package com.proyecto.servicios.service;

import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeneradorNumeroCuentaTest {

    @Mock
    private CuentaRepository cuentaRepository;

    @InjectMocks
    private GeneradorNumeroCuenta generador;

    @Test
    void generaNumerosDe10DigitosConDigitoVerificadorLuhnValido() {
        Set<String> numeros = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String numero = generador.generar();
            assertThat(numero).matches("[1-9]\\d{9}");
            assertThat(GeneradorNumeroCuenta.esValido(numero)).isTrue();
            numeros.add(numero);
        }
        assertThat(numeros).hasSizeGreaterThan(990);
    }

    @Test
    void elDigitoVerificadorDetectaUnErrorDeCaptura() {
        assertThat(GeneradorNumeroCuenta.esValido("1234567897")).isTrue();
        assertThat(GeneradorNumeroCuenta.esValido("1234567890")).isFalse();
        assertThat(GeneradorNumeroCuenta.esValido("2134567897")).isFalse();
        assertThat(GeneradorNumeroCuenta.esValido("12345")).isFalse();
    }

    @Test
    void reintentaSiElNumeroYaExiste() {
        when(cuentaRepository.existsByNumeroCuenta(anyString())).thenReturn(true, true, false);

        assertThat(generador.generarUnico()).hasSize(10);
        verify(cuentaRepository, times(3)).existsByNumeroCuenta(anyString());
    }

    @Test
    void fallaDespuesDelMaximoDeIntentos() {
        when(cuentaRepository.existsByNumeroCuenta(anyString())).thenReturn(true);

        assertThatThrownBy(() -> generador.generarUnico()).isInstanceOf(IllegalStateException.class);
        verify(cuentaRepository, times(GeneradorNumeroCuenta.MAX_INTENTOS)).existsByNumeroCuenta(anyString());
    }
}
