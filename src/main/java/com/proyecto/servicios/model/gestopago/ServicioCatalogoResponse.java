package com.proyecto.servicios.model.gestopago;

import com.proyecto.servicios.enums.GrupoCatalogo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Servicio del catálogo con sus productos ordenados por precio. {@code descripcion} se arma en el
 * servidor con datos del catálogo para que web y app muestren el mismo texto.
 *
 * @param tipoFront   1: monto fijo; 2: pago de servicio con comisión; otro valor: no disponible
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
        String legend,
        String descripcion,
        boolean disponible,
        BigDecimal montoDesde,
        BigDecimal comision,
        int cantidadProductos,
        List<ProductoCatalogoResponse> productos) {
}
