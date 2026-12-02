package com.proyecto.servicios.enums;

/** Operaciones transaccionales de GestoPago que se registran en la bitácora. */
public enum OperacionGestoPago {
    /** {@code sendTx.do}: ejecuta la venta. */
    SEND_TX,
    /** {@code confirmTx.do}: consulta si una venta con resultado desconocido se aplicó. */
    CONFIRM_TX
}
