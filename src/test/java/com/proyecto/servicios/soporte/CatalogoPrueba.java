package com.proyecto.servicios.soporte;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;

import java.math.BigDecimal;

/** Productos del catálogo de GestoPago para las pruebas del catálogo del front. */
public final class CatalogoPrueba {

    public static final String URL_LOGOS =
            "https://gestopago.portalventas.net/sistema/images/gestopago/servicios/{idServicio}.png";

    private CatalogoPrueba() {
    }

    public static CatalogoProducto producto(int idServicio, int idProducto, String servicio, String nombreProducto,
                                            Integer idCatTipoServicio, int tipoFront, String precio,
                                            String tipoReferencia) {
        CatalogoProducto producto = new CatalogoProducto();
        producto.setId(idServicio + "-" + idProducto);
        producto.setIdServicio(idServicio);
        producto.setIdProducto(idProducto);
        producto.setServicio(servicio);
        producto.setNombreProducto(nombreProducto);
        producto.setIdCatTipoServicio(idCatTipoServicio);
        producto.setTipoFront(tipoFront);
        producto.setPrecio(new BigDecimal(precio));
        producto.setTipoReferencia(tipoReferencia);
        producto.setLegend("Ingresa el dato tal como aparece en tu recibo");
        return producto;
    }

    /** Recarga de monto fijo (tipoFront 1, idCatTipoServicio 1). GestoPago manda códigos en tipoReferencia. */
    public static CatalogoProducto recarga(int idServicio, int idProducto, String servicio, String precio) {
        return producto(idServicio, idProducto, servicio, servicio + " $" + precio, 1, 1, precio, "a");
    }

    /** Pago de servicio con comisión (tipoFront 2, idCatTipoServicio 5): el precio es la comisión. */
    public static CatalogoProducto pagoServicio(int idServicio, String servicio, String comision) {
        return producto(idServicio, 1, servicio, servicio, 5, 2, comision, "b");
    }
}
