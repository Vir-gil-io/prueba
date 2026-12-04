package com.proyecto.servicios.service.seguridad;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Códigos aleatorios de un solo uso, con generador criptográfico. */
@Component
public class GeneradorCodigos {

    private static final SecureRandom ALEATORIO = new SecureRandom();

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
}
