package com.proyecto.servicios.model.gestopago;

import java.math.BigDecimal;

/** Producto de un servicio: un monto fijo o, en pagos de servicio, la comisión. */
public record ProductoCatalogoResponse(Integer idProducto, String nombreProducto, BigDecimal precio) {
}
