package com.proyecto.servicios.enums;

/**
 * Resultado técnico de una invocación a GestoPago, antes de interpretar el código de negocio.
 * Separa lo que se sabe con certeza de lo que no: de eso depende si el saldo se puede reintegrar.
 */
public enum ResultadoInvocacion {
    /** El proveedor respondió con un XML válido; su código decide el resultado de negocio. */
    RESPONDIDA,
    /**
     * La solicitud no llegó a procesarse: no se pudo abrir la conexión o el proveedor la rechazó
     * antes de ejecutarla (HTTP 4xx, p. ej. token expirado). Es seguro reintegrar el saldo.
     */
    NO_PROCESADA,
    /**
     * La solicitud pudo haberse procesado pero no hay respuesta confiable: timeout de lectura,
     * conexión cortada, HTTP 5xx o XML ilegible. Nunca se asume que falló: se concilia con confirmTx.
     */
    SIN_CONFIRMAR
}
