package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoProductClient;
import com.proyecto.servicios.client.exception.GestoPagoCommunicationException;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.mapper.CatalogoProductoMapper;
import com.proyecto.servicios.mapper.ProductListXmlMapper;
import com.proyecto.servicios.model.gestopago.MensajeResponse;
import com.proyecto.servicios.model.gestopago.ProductListResponse;
import com.proyecto.servicios.model.gestopago.ProductoResponse;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.service.GestoPagoProductService;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class GestoPagoProductServiceImpl implements GestoPagoProductService {

    private static final String OPERACION = "getProductList";

    private final CatalogoProductoRepository catalogoProductoRepository;
    private final CatalogoProductoMapper catalogoProductoMapper;
    private final GestoPagoProductClient gestoPagoProductClient;
    private final ProductListXmlMapper productListXmlMapper;
    private final CatalogoService catalogoService;

    public GestoPagoProductServiceImpl(CatalogoProductoRepository catalogoProductoRepository,
                                       CatalogoProductoMapper catalogoProductoMapper,
                                       GestoPagoProductClient gestoPagoProductClient,
                                       ProductListXmlMapper productListXmlMapper,
                                       CatalogoService catalogoService) {
        this.catalogoProductoRepository = catalogoProductoRepository;
        this.catalogoProductoMapper = catalogoProductoMapper;
        this.gestoPagoProductClient = gestoPagoProductClient;
        this.productListXmlMapper = productListXmlMapper;
        this.catalogoService = catalogoService;
    }

    @Override
    public List<ProductoResponse> obtenerProductos() {
        long inicio = System.nanoTime();
        List<CatalogoProducto> documentos = leerCache();

        if (documentos.isEmpty()) {
            log.warn("La caché MongoDB está vacía; se intentará sincronizar el catálogo desde {}", OPERACION);
            return sincronizarProductos();
        }

        List<ProductoResponse> productos = documentos.stream()
                .map(catalogoProductoMapper::toResponse)
                .toList();

        log.info("Catálogo leído desde MongoDB: {} productos en {} ms",
                productos.size(), elapsedMillis(inicio));
        return productos;
    }

    @Override
    public List<ProductoResponse> sincronizarProductos() {
        long inicio = System.nanoTime();
        log.info("Iniciando sincronización del catálogo desde {}", OPERACION);

        List<ProductoResponse> productos = consultarApiExterna();
        List<CatalogoProducto> guardados = guardarEnMongo(productos);
        catalogoService.invalidarCache();
        List<ProductoResponse> resultado = guardados.stream()
                .map(catalogoProductoMapper::toResponse)
                .toList();

        log.info("Sincronización de {} finalizada: {} productos guardados en MongoDB en {} ms",
                OPERACION, resultado.size(), elapsedMillis(inicio));
        return resultado;
    }

    private List<ProductoResponse> consultarApiExterna() {
        try {
            String xml = gestoPagoProductClient.getProductList();
            ProductListResponse respuesta = productListXmlMapper.map(xml);
            validarRespuesta(respuesta);
            return respuesta.getProductos() == null ? List.of() : respuesta.getProductos();
        } catch (GestoPagoIntegrationException exception) {
            log.error("Error de integración en {} ({}): {}",
                    OPERACION, exception.getClass().getSimpleName(), exception.getMessage());
            throw exception;
        } catch (Exception exception) {
            log.error("Error inesperado en {} ({}): {}",
                    OPERACION, exception.getClass().getSimpleName(), exception.getMessage(), exception);
            throw new GestoPagoCommunicationException("Error inesperado al consultar el catálogo de productos", exception);
        }
    }

    /**
     * Guarda los productos en MongoDB. Si ya existe el mismo par servicio/producto se conserva
     * el {@code _id} y el logo previamente almacenado, de modo que la sincronización sea idempotente.
     */
    private List<CatalogoProducto> guardarEnMongo(List<ProductoResponse> productos) {
        if (productos.isEmpty()) {
            return List.of();
        }

        Map<String, CatalogoProducto> existentes = leerCache().stream()
                .filter(documento -> documento.getIdServicio() != null && documento.getIdProducto() != null)
                .collect(Collectors.toMap(
                        CatalogoProducto::claveProducto,
                        documento -> documento,
                        (primero, duplicado) -> primero,
                        LinkedHashMap::new));

        Map<String, CatalogoProducto> aGuardar = new LinkedHashMap<>();
        for (ProductoResponse producto : productos) {
            CatalogoProducto documento = catalogoProductoMapper.toDocument(producto);
            CatalogoProducto previo = existentes.get(documento.claveProducto());
            if (previo != null) {
                documento.setId(previo.getId());
                if (!StringUtils.hasText(documento.getUrlLogo())) {
                    documento.setUrlLogo(previo.getUrlLogo());
                }
            }
            String clave = documento.getIdServicio() == null && documento.getIdProducto() == null
                    ? "producto-" + aGuardar.size()
                    : documento.claveProducto();
            aGuardar.putIfAbsent(clave, documento);
        }

        try {
            return catalogoProductoRepository.saveAll(aGuardar.values());
        } catch (DataAccessException exception) {
            log.error("No fue posible guardar el catálogo en MongoDB ({}): {}",
                    exception.getClass().getSimpleName(), exception.getMessage());
            throw new CatalogoCacheException("No fue posible guardar el catálogo en MongoDB", exception);
        }
    }

    private List<CatalogoProducto> leerCache() {
        try {
            return catalogoProductoRepository.findAll();
        } catch (DataAccessException exception) {
            log.error("No fue posible leer el catálogo desde MongoDB ({}): {}",
                    exception.getClass().getSimpleName(), exception.getMessage());
            throw new CatalogoCacheException("No fue posible leer el catálogo desde MongoDB", exception);
        }
    }

    private void validarRespuesta(ProductListResponse respuesta) {
        if (!respuesta.isSuccessful()) {
            MensajeResponse mensaje = respuesta.getMensaje();
            String codigo = mensaje == null ? "N/A" : mensaje.getCodigo();
            String texto = mensaje == null ? null : mensaje.getTexto();
            throw new GestoPagoResponseException(
                    "GestoPago devolvió una respuesta no exitosa", codigo, texto);
        }
    }

    private long elapsedMillis(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }
}
