package com.proyecto.servicios.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ciclo de vida de un pago de servicio.
 *
 * <pre>
 * PENDIENTE ──sendTx 01──────────────▶ APLICADO
 *     │      ──rechazo seguro─────────▶ RECHAZADO (saldo reintegrado)
 *     │      ──timeout / sin respuesta▶ EN_VERIFICACION ──confirmTx──▶ APLICADO | RECHAZADO
 *     │                                       └──vence la vigencia de confirmTx (24 h)──▶ CONCILIACION_MANUAL
 * </pre>
 *
 * <p>Mientras el pago está en {@link #PENDIENTE} o {@link #EN_VERIFICACION} el monto permanece
 * cargado a la cuenta: no se reintegra hasta saber con certeza que el proveedor no lo aplicó.</p>
 */
public enum EstatusPago {
    /** El saldo ya se cargó y la venta se está enviando al proveedor. */
    PENDIENTE,
    /** Se desconoce si el proveedor aplicó la venta; se consultará con confirmTx. */
    EN_VERIFICACION,
    /** El proveedor confirmó la venta. Estado final. */
    APLICADO,
    /** El proveedor no aplicó la venta y el saldo se reintegró. Estado final. */
    RECHAZADO,
    /** Venció la vigencia de confirmTx sin resultado: requiere aclaración con el proveedor. */
    CONCILIACION_MANUAL;

    /** Estados sin resultado definitivo que la conciliación automática debe resolver. */
    public static final Set<EstatusPago> SIN_RESULTADO = EnumSet.of(PENDIENTE, EN_VERIFICACION);

    /** Estados que cuentan para el límite diario y la detección de duplicados (el dinero no se ha devuelto). */
    public static final Set<EstatusPago> CON_CARGO_VIGENTE =
            EnumSet.of(PENDIENTE, EN_VERIFICACION, APLICADO, CONCILIACION_MANUAL);

    public boolean sinResultado() {
        return SIN_RESULTADO.contains(this);
    }
}
