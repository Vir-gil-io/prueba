package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.MovimientoResponse;
import org.springframework.stereotype.Component;

@Component
public class CuentaMapper {

    /** {@code getCliente().getId()} no inicializa el proxy LAZY del cliente: Hibernate ya conoce el id. */
    public CuentaResponse toResponse(Cuenta cuenta) {
        return new CuentaResponse(
                cuenta.getId(),
                cuenta.getNumeroCuenta(),
                cuenta.getCliente().getId(),
                cuenta.getSaldo(),
                cuenta.getEstatus(),
                cuenta.getFechaApertura(),
                cuenta.getFechaActualizacion());
    }

    /**
     * En cargos y reintegros {@code getPago().getId()} no inicializa el proxy del pago; el concepto
     * describe el movimiento con su folio.
     */
    public MovimientoResponse toResponse(MovimientoCuenta movimiento) {
        Long pagoId = movimiento.getPago() == null ? null : movimiento.getPago().getId();
        String concepto = switch (movimiento.getTipo()) {
            case ABONO -> movimiento.getConcepto();
            case CARGO -> "Pago de servicio, folio " + pagoId;
            case REINTEGRO -> "Devolución del pago con folio " + pagoId;
        };
        return new MovimientoResponse(
                movimiento.getId(),
                movimiento.getCuenta().getNumeroCuenta(),
                movimiento.getTipo(),
                movimiento.getMonto(),
                movimiento.getSaldoResultante(),
                concepto,
                pagoId,
                movimiento.getFecha());
    }
}
