package com.proyecto.servicios.enums;

/**
 * Estatus de una cuenta bancaria.
 *
 * <p>{@link #CANCELADA} es definitivo: una cuenta cancelada no puede cambiar a otro estatus.</p>
 */
public enum EstatusCuenta {
    ACTIVA,
    INACTIVA,
    BLOQUEADA,
    CANCELADA
}
