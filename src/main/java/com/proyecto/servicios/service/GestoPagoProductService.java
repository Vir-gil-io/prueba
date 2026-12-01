package com.proyecto.servicios.service;

import com.proyecto.servicios.model.gestopago.ProductoResponse;

import java.util.List;

/** Servicio de negocio para el catálogo de productos de GestoPago. */
public interface GestoPagoProductService {

    /**
     * Consulta el catálogo almacenado en la caché de MongoDB.
     *
     * <p>Si la caché está vacía, intenta sincronizar una vez desde la API externa y guarda
     * el resultado. Las consultas posteriores se resuelven únicamente desde MongoDB.</p>
     *
     * @return productos disponibles en la caché.
     */
    List<ProductoResponse> obtenerProductos();

    /**
     * Fuerza una sincronización con {@code getProductList.do} y actualiza la caché MongoDB.
     *
     * @return productos guardados en MongoDB.
     */
    List<ProductoResponse> sincronizarProductos();
}
