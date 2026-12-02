package com.proyecto.servicios.service;

/**
 * Conciliación de pagos cuyo resultado se desconoce (timeout, conexión cortada, respuesta ilegible
 * o caída de la aplicación a mitad del envío) mediante {@code confirmTx.do}.
 */
public interface ConciliacionPagoService {

    /** Concilia los pagos cuya verificación ya venció. Devuelve cuántos se revisaron. */
    int conciliarPendientes();

    /**
     * Concilia un pago si sigue sin resultado y ya pasó su fecha de verificación (nunca antes de los
     * 62 s que exige el proveedor). Si no corresponde aún, no hace nada.
     */
    void conciliar(Long pagoId);
}
