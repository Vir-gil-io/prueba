package com.proyecto.servicios.enums;

/** Formas de comprobar el segundo factor al iniciar sesión. */
public enum MetodoSegundoFactor {
    /** Código de 6 dígitos enviado al correo del usuario. */
    CORREO,
    /** Código de una app autenticadora (TOTP). */
    TOTP,
    /** Código de recuperación de un solo uso. */
    RECUPERACION,
    /**
     * Llave del dispositivo donde el cliente ya verificó hoy con uno de los otros métodos y pidió no
     * volver a escribir un código hasta la medianoche. No aparece en los métodos del desafío: el
     * dispositivo la prueba por su cuenta.
     */
    DISPOSITIVO
}
