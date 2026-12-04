package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoProductClient;
import com.proyecto.servicios.client.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.client.exception.GestoPagoCommunicationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.client.exception.GestoPagoTimeoutException;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.mapper.CatalogoProductoMapper;
import com.proyecto.servicios.mapper.ProductListXmlMapper;
import com.proyecto.servicios.model.gestopago.MensajeResponse;
import com.proyecto.servicios.model.gestopago.ProductListResponse;
import com.proyecto.servicios.model.gestopago.ProductoResponse;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestoPagoProductServiceImplTest {

    private static final String XML = "<RESPONSE><MENSAJE><CODIGO>01</CODIGO></MENSAJE></RESPONSE>";

    @Mock
    private CatalogoProductoRepository catalogoProductoRepository;

    @Mock
    private CatalogoProductoMapper catalogoProductoMapper;

    @Mock
    private GestoPagoProductClient gestoPagoProductClient;

    @Mock
    private ProductListXmlMapper productListXmlMapper;

    @Mock
    private CatalogoService catalogoService;

    @InjectMocks
    private GestoPagoProductServiceImpl service;

    @Test
    void obtenerProductos_cuandoHayCache_devuelveLosProductosDeMongoSinLlamarALaApi() {
        CatalogoProducto documento = documento(185, "Agua Cancun");
        ProductoResponse esperado = producto(185, "Agua Cancun");
        when(catalogoProductoRepository.findAll()).thenReturn(List.of(documento));
        when(catalogoProductoMapper.toResponse(documento)).thenReturn(esperado);

        List<ProductoResponse> resultado = service.obtenerProductos();

        assertThat(resultado).containsExactly(esperado);
        verify(catalogoProductoRepository).findAll();
        verifyNoInteractions(gestoPagoProductClient, productListXmlMapper);
    }

    @Test
    void obtenerProductos_cuandoLaCacheEstaVacia_sincronizaGuardaYDevuelveElCatalogo() {
        ProductoResponse producto = producto(185, "Agua Cancun");
        CatalogoProducto documento = documento(185, "Agua Cancun");
        when(catalogoProductoRepository.findAll()).thenReturn(List.of());
        when(gestoPagoProductClient.getProductList()).thenReturn(XML);
        when(productListXmlMapper.map(XML)).thenReturn(respuestaExitosa(List.of(producto)));
        when(catalogoProductoMapper.toDocument(producto)).thenReturn(documento);
        when(catalogoProductoRepository.saveAll(any())).thenReturn(List.of(documento));
        when(catalogoProductoMapper.toResponse(documento)).thenReturn(producto);

        List<ProductoResponse> resultado = service.obtenerProductos();

        assertThat(resultado).containsExactly(producto);
        verify(gestoPagoProductClient).getProductList();
        verify(productListXmlMapper).map(XML);
        verify(catalogoProductoRepository).saveAll(any());
    }

    @Test
    void sincronizarProductos_cuandoLaRespuestaEsExitosa_guardaElCatalogo() {
        ProductoResponse primero = producto(185, "Agua Cancun");
        ProductoResponse segundo = producto(200, "Amazon $100");
        CatalogoProducto documentoPrimero = documento(185, "Agua Cancun");
        CatalogoProducto documentoSegundo = documento(200, "Amazon $100");
        when(gestoPagoProductClient.getProductList()).thenReturn(XML);
        when(productListXmlMapper.map(XML)).thenReturn(respuestaExitosa(List.of(primero, segundo)));
        when(catalogoProductoMapper.toDocument(primero)).thenReturn(documentoPrimero);
        when(catalogoProductoMapper.toDocument(segundo)).thenReturn(documentoSegundo);
        when(catalogoProductoRepository.findAll()).thenReturn(List.of());
        when(catalogoProductoRepository.saveAll(any())).thenReturn(List.of(documentoPrimero, documentoSegundo));
        when(catalogoProductoMapper.toResponse(documentoPrimero)).thenReturn(primero);
        when(catalogoProductoMapper.toResponse(documentoSegundo)).thenReturn(segundo);

        List<ProductoResponse> resultado = service.sincronizarProductos();

        assertThat(resultado).containsExactly(primero, segundo);
        verify(catalogoProductoRepository).saveAll(any());
        verify(catalogoService).invalidarCache();
    }

    @Test
    void sincronizarProductos_cuandoNoHayProductos_devuelveListaVacia() {
        when(gestoPagoProductClient.getProductList()).thenReturn(XML);
        when(productListXmlMapper.map(XML)).thenReturn(respuestaExitosa(null));

        assertThat(service.sincronizarProductos()).isEmpty();
        verifyNoInteractions(catalogoProductoRepository);
    }

    @Test
    void sincronizarProductos_cuandoElCodigoDeNegocioNoEsExito_lanzaResponseException() {
        ProductListResponse respuesta = new ProductListResponse();
        MensajeResponse mensaje = new MensajeResponse();
        mensaje.setCodigo("00");
        mensaje.setTexto("Distribuidor no autorizado");
        respuesta.setMensaje(mensaje);
        when(gestoPagoProductClient.getProductList()).thenReturn(XML);
        when(productListXmlMapper.map(XML)).thenReturn(respuesta);

        assertThatThrownBy(() -> service.sincronizarProductos())
                .isInstanceOfSatisfying(GestoPagoResponseException.class, exception -> {
                    assertThat(exception.getCodigoProveedor()).isEqualTo("00");
                    assertThat(exception.getMensajeProveedor()).isEqualTo("Distribuidor no autorizado");
                })
                .hasMessageContaining("00")
                .hasMessageContaining("Distribuidor no autorizado");
    }

    @Test
    void sincronizarProductos_cuandoFallalaAutenticacion_propagaLaExcepcion() {
        GestoPagoAuthenticationException fallo =
                new GestoPagoAuthenticationException("Autenticación rechazada (HTTP 403)");
        when(gestoPagoProductClient.getProductList()).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos())
                .isSameAs(fallo)
                .hasMessageContaining("403");
    }

    @Test
    void sincronizarProductos_cuandoHayTimeout_propagaLaExcepcion() {
        GestoPagoTimeoutException fallo = new GestoPagoTimeoutException("Timeout al invocar el servicio externo");
        when(gestoPagoProductClient.getProductList()).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos()).isSameAs(fallo);
    }

    @Test
    void sincronizarProductos_cuandoFallalaComunicacion_propagaLaExcepcion() {
        GestoPagoCommunicationException fallo =
                new GestoPagoCommunicationException("Error de comunicación con el servicio externo");
        when(gestoPagoProductClient.getProductList()).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos()).isSameAs(fallo);
    }

    @Test
    void sincronizarProductos_cuandoLaRespuestaHttpNoEsExitosa_propagaLaExcepcion() {
        GestoPagoResponseException fallo =
                new GestoPagoResponseException("Respuesta no exitosa del servicio externo (HTTP 400)");
        when(gestoPagoProductClient.getProductList()).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos()).isSameAs(fallo);
    }

    @Test
    void sincronizarProductos_cuandoOcurreUnErrorInesperado_loConvierteEnErrorDeComunicacion() {
        IllegalStateException fallo = new IllegalStateException("fallo inesperado");
        when(gestoPagoProductClient.getProductList()).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos())
                .isInstanceOf(GestoPagoCommunicationException.class)
                .hasMessageContaining("Error inesperado")
                .hasCause(fallo);
    }

    @Test
    void sincronizarProductos_cuandoFallaMongo_lanzaCatalogoCacheException() {
        ProductoResponse producto = producto(185, "Agua Cancun");
        CatalogoProducto documento = documento(185, "Agua Cancun");
        DataAccessResourceFailureException fallo =
                new DataAccessResourceFailureException("MongoDB no disponible");
        when(gestoPagoProductClient.getProductList()).thenReturn(XML);
        when(productListXmlMapper.map(XML)).thenReturn(respuestaExitosa(List.of(producto)));
        when(catalogoProductoMapper.toDocument(producto)).thenReturn(documento);
        when(catalogoProductoRepository.findAll()).thenReturn(List.of());
        when(catalogoProductoRepository.saveAll(any())).thenThrow(fallo);

        assertThatThrownBy(() -> service.sincronizarProductos())
                .isInstanceOf(CatalogoCacheException.class)
                .hasCause(fallo);
    }

    @Test
    void obtenerProductos_cuandoFallaLaLecturaDeMongo_lanzaCatalogoCacheException() {
        DataAccessResourceFailureException fallo =
                new DataAccessResourceFailureException("MongoDB no disponible");
        when(catalogoProductoRepository.findAll()).thenThrow(fallo);

        assertThatThrownBy(() -> service.obtenerProductos())
                .isInstanceOf(CatalogoCacheException.class)
                .hasCause(fallo);
        verifyNoInteractions(gestoPagoProductClient, productListXmlMapper);
    }

    private ProductoResponse producto(Integer idProducto, String nombre) {
        ProductoResponse producto = new ProductoResponse();
        producto.setIdProducto(idProducto);
        producto.setProducto(nombre);
        return producto;
    }

    private CatalogoProducto documento(Integer idProducto, String nombre) {
        CatalogoProducto documento = new CatalogoProducto();
        documento.setIdProducto(idProducto);
        documento.setNombreProducto(nombre);
        return documento;
    }

    private ProductListResponse respuestaExitosa(List<ProductoResponse> productos) {
        ProductListResponse respuesta = new ProductListResponse();
        MensajeResponse mensaje = new MensajeResponse();
        mensaje.setCodigo("01");
        mensaje.setTexto("Operacion realizada con exito");
        respuesta.setMensaje(mensaje);
        respuesta.setProductos(productos);
        return respuesta;
    }
}
