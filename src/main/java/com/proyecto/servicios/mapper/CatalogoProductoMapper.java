package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.model.gestopago.ProductoResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Convierte entre el documento de MongoDB y el DTO que expone el endpoint.
 *
 * <p>El CSV usa {@code nombreProducto}, mientras que la respuesta XML original de
 * GestoPago usa {@code producto}; el mapper conserva el contrato JSON existente y
 * agrega {@code urlLogo}, dato que solo viene en el catálogo almacenado.</p>
 */
@Component
public class CatalogoProductoMapper {

    private static final String URL_LOGO_BASE = "/gestopago/logo/";

    public ProductoResponse toResponse(CatalogoProducto documento) {
        ProductoResponse respuesta = new ProductoResponse();
        respuesta.setServicio(documento.getServicio());
        respuesta.setProducto(documento.getNombreProducto());
        respuesta.setIdServicio(documento.getIdServicio());
        respuesta.setIdProducto(documento.getIdProducto());
        respuesta.setIdCatTipoServicio(documento.getIdCatTipoServicio());
        respuesta.setTipoFront(documento.getTipoFront());
        respuesta.setHasDigitoVerificador(documento.getHasDigitoVerificador());
        respuesta.setTipoReferencia(documento.getTipoReferencia());
        respuesta.setPrecio(documento.getPrecio());
        respuesta.setShowAyuda(documento.getShowAyuda());
        respuesta.setLegend(documento.getLegend());
        respuesta.setUrlLogo(StringUtils.hasText(documento.getUrlLogo())
                ? documento.getUrlLogo()
                : construirUrlLogo(documento.getIdServicio()));
        return respuesta;
    }

    public CatalogoProducto toDocument(ProductoResponse producto) {
        CatalogoProducto documento = new CatalogoProducto();
        documento.setServicio(producto.getServicio());
        documento.setNombreProducto(producto.getProducto());
        documento.setIdServicio(producto.getIdServicio());
        documento.setIdProducto(producto.getIdProducto());
        documento.setIdCatTipoServicio(producto.getIdCatTipoServicio());
        documento.setTipoFront(producto.getTipoFront());
        documento.setHasDigitoVerificador(producto.getHasDigitoVerificador());
        documento.setTipoReferencia(producto.getTipoReferencia());
        documento.setPrecio(producto.getPrecio());
        documento.setShowAyuda(producto.getShowAyuda());
        documento.setLegend(producto.getLegend());
        documento.setUrlLogo(StringUtils.hasText(producto.getUrlLogo())
                ? producto.getUrlLogo()
                : construirUrlLogo(producto.getIdServicio()));
        return documento;
    }

    private String construirUrlLogo(Integer idServicio) {
        return idServicio == null ? null : URL_LOGO_BASE + idServicio;
    }
}
