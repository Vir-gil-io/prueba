package com.proyecto.servicios.model.gestopago;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.math.BigDecimal;

/**
 * Carga JSON de {@code sendTx.do} y {@code confirmTx.do} (se cifra antes de enviarse). confirmTx
 * debe recibir exactamente los mismos valores que sendTx, por eso se arma siempre desde los datos
 * guardados del pago.
 *
 * @param referencia solo en pagos de servicio (tipoFront 2)
 * @param montoPago  solo en pagos de servicio (tipoFront 2); en recargas el precio lo fija el producto
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"idProducto", "idServicio", "telefono", "horaLocal", "referencia", "montoPago", "upc", "unidad"})
public record SolicitudTransaccionGestoPago(
        Integer idProducto,
        Integer idServicio,
        String telefono,
        String horaLocal,
        String referencia,
        BigDecimal montoPago,
        String upc,
        String unidad) {

    /** Sin teléfono ni referencia: evita que datos del cliente terminen en un log por accidente. */
    @Override
    public String toString() {
        return "SolicitudTransaccionGestoPago[idServicio=" + idServicio + ", idProducto=" + idProducto
                + ", upc=" + upc + "]";
    }
}
