package com.proyecto.servicios.model.gestopago;

import com.proyecto.servicios.enums.DatoPago;
import com.proyecto.servicios.enums.GrupoCatalogo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Servicio del catálogo con sus productos ordenados por precio. {@code descripcion} se arma en el
 * servidor con datos del catálogo para que web y app muestren el mismo texto.
 *
 * @param tipoFront   1: monto fijo; 2: pago de servicio con comisión; otro valor: no disponible
 * @param datoPago    dato que el cliente captura al pagar
 * @param montoDesde  precio más bajo (solo tipoFront 1)
 * @param comision    comisión del pago (solo tipoFront 2)
 */
public record ServicioCatalogoResponse(
        Integer idServicio,
        String servicio,
        GrupoCatalogo grupo,
        String grupoNombre,
        String urlLogo,
        Integer tipoFront,
        String tipoReferencia,
        @Schema(description = "Dato que el cliente captura al pagar: TELEFONO (recargas), REFERENCIA (pagos de "
                + "servicio) o NINGUNO (canjeables, que entregan un PIN, y servicios no disponibles)")
        DatoPago datoPago,
        String legend,
        String descripcion,
        boolean disponible,
        BigDecimal montoDesde,
        BigDecimal comision,
        int cantidadProductos,
        List<ProductoCatalogoResponse> productos) {
}
