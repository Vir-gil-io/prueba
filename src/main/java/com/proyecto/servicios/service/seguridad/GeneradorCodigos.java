package com.proyecto.servicios.service.seguridad;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Códigos aleatorios de un solo uso, con generador criptográfico. */
@Component
public class GeneradorCodigos {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    /** Sin I, L, O, 0 ni 1, que se confunden al copiarlos a mano. */
    private static final String ALFABETO_RECUPERACION = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int MITAD_RECUPERACION = 5;

    /** Código de {@code digitos} dígitos decimales, con ceros a la izquierda. */
    public String numerico(int digitos) {
        if (digitos < 1) {
            throw new IllegalArgumentException("El código debe tener al menos un dígito");
        }
        StringBuilder codigo = new StringBuilder(digitos);
        for (int i = 0; i < digitos; i++) {
            codigo.append(ALEATORIO.nextInt(10));
        }
        return codigo.toString();
    }

    /** Código de recuperación con formato {@code XXXXX-XXXXX}. */
    public String recuperacion() {
        StringBuilder codigo = new StringBuilder(MITAD_RECUPERACION * 2 + 1);
        for (int i = 0; i < MITAD_RECUPERACION * 2; i++) {
            if (i == MITAD_RECUPERACION) {
                codigo.append('-');
            }
            codigo.append(ALFABETO_RECUPERACION.charAt(ALEATORIO.nextInt(ALFABETO_RECUPERACION.length())));
        }
        return codigo.toString();
    }

    /** Forma canónica de un código de recuperación: mayúsculas, sin guiones ni espacios. */
    public static String normalizarRecuperacion(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("[\\s-]", "").toUpperCase(java.util.Locale.ROOT);
    }
}
