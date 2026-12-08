package com.proyecto.servicios.enums;

/** Estado de un correo en la bandeja de salida. */
public enum EstatusNotificacion {
    /** Falta enviarlo; se intenta en cuanto vence {@code proximo_intento}. */
    PENDIENTE,
    ENVIADA,
    /** Se agotaron los intentos. */
    FALLIDA
}
