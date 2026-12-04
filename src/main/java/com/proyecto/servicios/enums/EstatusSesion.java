package com.proyecto.servicios.enums;

/**
 * Estado de una sesión. Solo una ACTIVA por usuario; REEMPLAZADA indica que se cerró porque el mismo
 * usuario entró desde otro dispositivo.
 */
public enum EstatusSesion {
    ACTIVA,
    CERRADA,
    REEMPLAZADA,
    EXPIRADA
}
