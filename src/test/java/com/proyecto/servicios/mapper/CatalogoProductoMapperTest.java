package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.model.gestopago.ProductoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogoProductoMapperTest {

    private CatalogoProductoMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CatalogoProductoMapper();
    }

    @Test
    void toResponse_convierteNombreProductoYConservaTodosLosCampos() {
        CatalogoProducto documento = new CatalogoProducto();
        documento.setServicio("ABIB");
        documento.setNombreProducto("ABIB 100");
        documento.setIdServicio(2284);
        documento.setIdProducto(14302);
        documento.setIdCatTipoServicio(13);
        documento.setTipoFront(1);
        documento.setHasDigitoVerificador(false);
        documento.setPrecio(new BigDecimal("100.0"));
        documento.setShowAyuda(false);
        documento.setTipoReferencia("a");
        documento.setLegend("Soporte 24h");
        documento.setUrlLogo("/gestopago/logo/2284");

        ProductoResponse respuesta = mapper.toResponse(documento);

        assertThat(respuesta.getProducto()).isEqualTo("ABIB 100");
        assertThat(respuesta.getIdServicio()).isEqualTo(2284);
        assertThat(respuesta.getIdProducto()).isEqualTo(14302);
        assertThat(respuesta.getPrecio()).isEqualByComparingTo("100.0");
        assertThat(respuesta.getLegend()).isEqualTo("Soporte 24h");
        assertThat(respuesta.getUrlLogo()).isEqualTo("/gestopago/logo/2284");
    }

    @Test
    void toDocument_usaNombreProductoYConstruyeElLogoSiNoViene() {
        ProductoResponse respuesta = new ProductoResponse();
        respuesta.setServicio("Amazon");
        respuesta.setProducto("Amazon $100");
        respuesta.setIdServicio(71);
        respuesta.setIdProducto(200);
        respuesta.setPrecio(new BigDecimal("100.0"));

        CatalogoProducto documento = mapper.toDocument(respuesta);

        assertThat(documento.getNombreProducto()).isEqualTo("Amazon $100");
        assertThat(documento.getUrlLogo()).isEqualTo("/gestopago/logo/71");
        assertThat(documento.claveProducto()).isEqualTo("71:200");
    }
}
