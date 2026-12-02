package com.proyecto.servicios.enums;

/** Movimientos del saldo de una cuenta por un pago de servicio. */
public enum TipoMovimiento {
    /** Descuento del total del pago antes de enviarlo al proveedor. */
    CARGO,
    /** Devolución del total cuando el proveedor no aplicó el pago. */
    REINTEGRO
}
