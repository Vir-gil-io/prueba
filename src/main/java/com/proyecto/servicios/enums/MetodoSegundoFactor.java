package com.proyecto.servicios.enums;

/** Formas de comprobar el segundo factor al iniciar sesión. */
public enum MetodoSegundoFactor {
    /** Código de 6 dígitos enviado al correo del usuario. */
    CORREO,
    /** Código de una app autenticadora (TOTP). */
    TOTP,
    /** Código de recuperación de un solo uso. */
    RECUPERACION
}
