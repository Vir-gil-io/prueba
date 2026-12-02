package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Resultado de validar una solicitud contra el catálogo: importes calculados por el servidor y los
 * valores exactos que se enviarán al proveedor.
 *
 * @param producto           producto del catálogo
 * @param monto              importe del servicio (en recargas, el precio del catálogo)
 * @param comision           comisión del catálogo (0 en recargas)
 * @param total              monto + comisión: lo que se descuenta de la cuenta
 * @param telefonoEnvio      valor del campo {@code telefono} que exige el tipo de producto
 * @param referencia         referencia del recibo (solo pagos de servicio)
 * @param ventanaDuplicado   tiempo en que un pago idéntico se considera duplicado
 */
public record PagoCotizado(
        CatalogoProducto producto,
        BigDecimal monto,
        BigDecimal comision,
        BigDecimal total,
        String telefonoEnvio,
        String referencia,
        Duration ventanaDuplicado) {
}
