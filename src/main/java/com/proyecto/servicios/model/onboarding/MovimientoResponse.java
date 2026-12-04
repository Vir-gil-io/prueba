package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.TipoMovimiento;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Movimiento del saldo de una cuenta.
 *
 * @param concepto el que escribió el ejecutivo en un abono; en cargos y reintegros, una descripción
 *                 con el folio del pago
 * @param pagoId   folio del pago en cargos y reintegros; {@code null} en abonos
 */
public record MovimientoResponse(
        Long id,
        String numeroCuenta,
        TipoMovimiento tipo,
        BigDecimal monto,
        BigDecimal saldoResultante,
        String concepto,
        Long pagoId,
        OffsetDateTime fecha) {
}
