package com.proyecto.servicios.service;

import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Genera números de cuenta únicos de 10 dígitos: 9 dígitos aleatorios (el primero distinto de cero)
 * más un dígito verificador Luhn, que detecta errores de captura de un dígito o de transposición.
 *
 * <p>La unicidad se comprueba antes de usar el número y la garantiza en última instancia la
 * restricción {@code uq_cuentas_numero_cuenta}: si dos altas simultáneas generaran el mismo
 * número, la segunda fallaría con un conflicto en lugar de duplicarlo.</p>
 */
@Component
public class GeneradorNumeroCuenta {

    static final int LONGITUD = 10;
    static final int MAX_INTENTOS = 10;

    private final CuentaRepository cuentaRepository;
    private final SecureRandom random = new SecureRandom();

    public GeneradorNumeroCuenta(CuentaRepository cuentaRepository) {
        this.cuentaRepository = cuentaRepository;
    }

    public String generarUnico() {
        for (int intento = 0; intento < MAX_INTENTOS; intento++) {
            String numero = generar();
            if (!cuentaRepository.existsByNumeroCuenta(numero)) {
                return numero;
            }
        }
        throw new IllegalStateException("No fue posible generar un número de cuenta único");
    }

    String generar() {
        StringBuilder base = new StringBuilder(LONGITUD);
        base.append(1 + random.nextInt(9));
        for (int i = 1; i < LONGITUD - 1; i++) {
            base.append(random.nextInt(10));
        }
        return base.append(digitoVerificador(base)).toString();
    }

    /** Dígito Luhn para {@code base}: duplica cada segundo dígito empezando por el de la derecha. */
    static int digitoVerificador(CharSequence base) {
        int suma = 0;
        boolean duplicar = true;
        for (int i = base.length() - 1; i >= 0; i--) {
            int digito = base.charAt(i) - '0';
            if (duplicar) {
                digito *= 2;
                if (digito > 9) {
                    digito -= 9;
                }
            }
            suma += digito;
            duplicar = !duplicar;
        }
        return (10 - suma % 10) % 10;
    }

    /** {@code true} si el número tiene 10 dígitos y su dígito verificador es correcto. */
    public static boolean esValido(String numero) {
        if (numero == null || !numero.matches("\\d{" + LONGITUD + "}")) {
            return false;
        }
        int esperado = digitoVerificador(numero.substring(0, LONGITUD - 1));
        return numero.charAt(LONGITUD - 1) - '0' == esperado;
    }
}
