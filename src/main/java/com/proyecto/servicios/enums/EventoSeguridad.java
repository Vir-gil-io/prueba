package com.proyecto.servicios.enums;

/** Cambios en la seguridad de la cuenta que se avisan por correo al usuario. */
public enum EventoSeguridad {
    CONTRASENA_CAMBIADA,
    CONTRASENA_RESTABLECIDA,
    TOTP_ACTIVADO,
    TOTP_DESACTIVADO,
    CODIGOS_REGENERADOS,
    CODIGO_RECUPERACION_USADO,
    SEGUNDO_FACTOR_REINICIADO
}
