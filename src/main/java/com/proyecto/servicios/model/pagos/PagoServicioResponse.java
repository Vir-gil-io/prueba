package com.proyecto.servicios.model.pagos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.proyecto.servicios.enums.EstatusPago;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Pago tal como lo ve su dueño. No incluye el UPC, el texto del proveedor ni su saldo de
 * distribuidor: son datos internos de la integración.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PagoServicioResponse(
        @Schema(description = "Folio del pago") Long id,
        String numeroCuenta,
        Integer idServicio,
        Integer idProducto,
        String servicio,
        String producto,
        String referencia,
        String telefono,
        BigDecimal monto,
        BigDecimal comision,
        @Schema(description = "Monto más comisión: lo que se descontó de la cuenta") BigDecimal total,
        EstatusPago estatus,
        @Schema(description = "Qué significa el estatus para el cliente") String descripcionEstatus,
        @Schema(description = "Autorización del proveedor (solo pagos aplicados)") String numeroAutorizacion,
        @Schema(description = "PIN o folio canjeable (solo productos canjeables aplicados)") String pin,
        @Schema(description = "Instrucciones para canjear el producto") String instrucciones,
        OffsetDateTime fechaCreacion,
        OffsetDateTime fechaResolucion) {
}
