package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.config.PagosProperties;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import com.proyecto.servicios.service.exception.LimiteExcedidoException;
import com.proyecto.servicios.service.exception.MontoInvalidoException;
import com.proyecto.servicios.service.exception.ProductoNoDisponibleException;
import com.proyecto.servicios.service.exception.ValidacionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Valida una solicitud de pago contra el catálogo local de productos (MongoDB) antes de tocar el
 * saldo. Los importes se calculan aquí, nunca se toman del cliente: así un monto manipulado o un
 * precio desactualizado se rechazan antes de cobrar.
 *
 * <p>Reglas del proveedor (documentación de getProductList/sendTx):</p>
 * <ul>
 *     <li>{@code tipoFront 1} (recargas y productos canjeables): el precio del catálogo es el precio
 *     final; el monto solicitado debe ser exactamente ese. El teléfono es obligatorio, salvo en los
 *     canjeables ({@code idCatTipoServicio} 10 y 11), que envían el fijo {@code #1111111111}.</li>
 *     <li>{@code tipoFront 2} (pagos de servicio): la referencia es obligatoria, el monto lo decide el
 *     cliente, el precio del catálogo es la comisión y el teléfono se envía fijo {@code 1111111111}.</li>
 *     <li>Otros tipos (verificación de referencia, cash-in/out, transferencias) no se pagan por aquí.</li>
 * </ul>
 */
@Slf4j
@Component
public class ValidadorPagoServicio {

    static final int TIPO_FRONT_RECARGA = 1;
    static final int TIPO_FRONT_SERVICIO = 2;
    static final String TELEFONO_FIJO_SERVICIO = "1111111111";
    static final String TELEFONO_FIJO_CANJEABLE = "#1111111111";
    private static final Set<Integer> TIPOS_SERVICIO_CANJEABLES = Set.of(10, 11);

    private final CatalogoProductoRepository catalogoProductoRepository;
    private final PagosProperties pagosProperties;

    public ValidadorPagoServicio(CatalogoProductoRepository catalogoProductoRepository,
                                 PagosProperties pagosProperties) {
        this.catalogoProductoRepository = catalogoProductoRepository;
        this.pagosProperties = pagosProperties;
    }

    public PagoCotizado validar(PagoServicioRequest solicitud) {
        CatalogoProducto producto = buscarProducto(solicitud.idServicio(), solicitud.idProducto());
        Integer tipoFront = producto.getTipoFront();
        PagoCotizado cotizado;
        if (Integer.valueOf(TIPO_FRONT_RECARGA).equals(tipoFront)) {
            cotizado = cotizarRecarga(solicitud, producto);
        } else if (Integer.valueOf(TIPO_FRONT_SERVICIO).equals(tipoFront)) {
            cotizado = cotizarServicio(solicitud, producto);
        } else {
            throw new ProductoNoDisponibleException("El producto " + solicitud.idProducto() + " del servicio "
                    + solicitud.idServicio() + " no se puede pagar por este medio (tipo de operación no soportado)");
        }
        if (cotizado.total().compareTo(pagosProperties.montoMaximo()) > 0) {
            throw new LimiteExcedidoException("El total del pago (" + cotizado.total()
                    + ") supera el máximo permitido por operación (" + pagosProperties.montoMaximo() + ")");
        }
        return cotizado;
    }

    private CatalogoProducto buscarProducto(Integer idServicio, Integer idProducto) {
        try {
            return catalogoProductoRepository.findFirstByIdServicioAndIdProducto(idServicio, idProducto)
                    .orElseThrow(() -> new ProductoNoDisponibleException("El producto " + idProducto
                            + " del servicio " + idServicio + " no existe en el catálogo de productos"));
        } catch (DataAccessException e) {
            log.error("No fue posible consultar el catálogo en MongoDB ({})", e.getClass().getSimpleName());
            throw new CatalogoCacheException("No fue posible validar el producto contra el catálogo", e);
        }
    }

    private PagoCotizado cotizarRecarga(PagoServicioRequest solicitud, CatalogoProducto producto) {
        BigDecimal precio = importeDelCatalogo(producto.getPrecio());
        if (precio == null || precio.signum() <= 0) {
            throw new ProductoNoDisponibleException("El producto " + producto.getIdProducto()
                    + " no tiene un precio válido en el catálogo");
        }
        if (solicitud.monto().compareTo(precio) != 0) {
            throw new MontoInvalidoException("El monto debe ser igual al precio del producto en el catálogo: " + precio);
        }

        boolean canjeable = TIPOS_SERVICIO_CANJEABLES.contains(producto.getIdCatTipoServicio());
        List<String> errores = new ArrayList<>();
        if (solicitud.referencia() != null) {
            errores.add("referencia: no aplica a recargas ni productos canjeables");
        }
        if (canjeable && solicitud.telefono() != null) {
            errores.add("telefono: no aplica a productos canjeables (el PIN se entrega en la respuesta)");
        }
        if (!canjeable && solicitud.telefono() == null) {
            errores.add("telefono: es obligatorio para recargas");
        }
        exigirSinErrores(errores);

        String telefono = canjeable ? TELEFONO_FIJO_CANJEABLE : solicitud.telefono();
        return new PagoCotizado(producto, precio, BigDecimal.ZERO.setScale(2), precio, telefono, null,
                pagosProperties.ventanaDuplicadoRecarga());
    }

    private PagoCotizado cotizarServicio(PagoServicioRequest solicitud, CatalogoProducto producto) {
        List<String> errores = new ArrayList<>();
        if (solicitud.referencia() == null) {
            errores.add("referencia: es obligatoria para pagos de servicio");
        }
        if (solicitud.telefono() != null) {
            errores.add("telefono: no aplica a pagos de servicio");
        }
        exigirSinErrores(errores);

        BigDecimal comision = importeDelCatalogo(producto.getPrecio());
        if (comision == null || comision.signum() < 0) {
            throw new ProductoNoDisponibleException("El producto " + producto.getIdProducto()
                    + " no tiene una comisión válida en el catálogo");
        }
        BigDecimal monto = solicitud.monto().setScale(2, RoundingMode.UNNECESSARY);
        return new PagoCotizado(producto, monto, comision, monto.add(comision), TELEFONO_FIJO_SERVICIO,
                solicitud.referencia(), pagosProperties.ventanaDuplicadoServicio());
    }

    private static void exigirSinErrores(List<String> errores) {
        if (!errores.isEmpty()) {
            throw new ValidacionException("Los datos no corresponden al tipo de producto", errores);
        }
    }

    private static BigDecimal importeDelCatalogo(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP);
    }
}
