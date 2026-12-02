package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.model.gestopago.SolicitudTransaccionGestoPago;
import com.proyecto.servicios.model.pagos.PagoServicioResponse;
import org.springframework.stereotype.Component;

@Component
public class PagoServicioMapper {

    /** El PIN y las instrucciones solo se entregan cuando la venta está aplicada. */
    public PagoServicioResponse toResponse(PagoServicio pago) {
        boolean aplicado = pago.getEstatus() == EstatusPago.APLICADO;
        return new PagoServicioResponse(
                pago.getId(),
                pago.getCuenta().getNumeroCuenta(),
                pago.getIdServicio(),
                pago.getIdProducto(),
                pago.getServicio(),
                pago.getProducto(),
                pago.getReferencia(),
                telefonoDelCliente(pago.getTelefono()),
                pago.getMonto(),
                pago.getComision(),
                pago.getTotal(),
                pago.getEstatus(),
                describir(pago.getEstatus()),
                aplicado ? pago.getNumeroAutorizacion() : null,
                aplicado ? pago.getPin() : null,
                aplicado ? pago.getInstrucciones() : null,
                pago.getFechaCreacion(),
                pago.getFechaResolucion());
    }

    /**
     * Carga para sendTx/confirmTx a partir de lo guardado, para que confirmTx repita exactamente los
     * mismos valores. La referencia solo existe en pagos de servicio (tipoFront 2), que son también
     * los únicos que envían {@code montoPago}.
     */
    public SolicitudTransaccionGestoPago toSolicitudGestoPago(PagoServicio pago) {
        boolean pagoDeServicio = pago.getReferencia() != null;
        return new SolicitudTransaccionGestoPago(
                pago.getIdProducto(),
                pago.getIdServicio(),
                pago.getTelefono(),
                pago.getHoraLocal(),
                pago.getReferencia(),
                pagoDeServicio ? pago.getMonto() : null,
                pago.getUpc(),
                pago.getUnidad());
    }

    public String describir(EstatusPago estatus) {
        return switch (estatus) {
            case PENDIENTE -> "El pago se está procesando con el proveedor";
            case EN_VERIFICACION -> "El proveedor no confirmó el resultado; el pago se está verificando y el monto "
                    + "permanece retenido hasta conocerlo";
            case APLICADO -> "Pago aplicado por el proveedor";
            case RECHAZADO -> "El pago no se aplicó y el monto se reintegró a la cuenta";
            case CONCILIACION_MANUAL -> "El proveedor no confirmó el resultado en el plazo permitido; el pago está en "
                    + "aclaración y el monto permanece retenido";
        };
    }

    /** Los teléfonos fijos que exige el proveedor no son datos del cliente: no se devuelven. */
    private static String telefonoDelCliente(String telefono) {
        return telefono == null || telefono.startsWith("#") || "1111111111".equals(telefono) ? null : telefono;
    }
}
