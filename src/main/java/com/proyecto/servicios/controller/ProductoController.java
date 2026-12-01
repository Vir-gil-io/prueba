package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.gestopago.ProductoResponse;
import com.proyecto.servicios.service.GestoPagoProductService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/productos")
public class ProductoController {

    private final GestoPagoProductService gestoPagoProductService;

    public ProductoController(GestoPagoProductService gestoPagoProductService) {
        this.gestoPagoProductService = gestoPagoProductService;
    }

    /**
     * Devuelve el catálogo almacenado en MongoDB. Si la caché está vacía, intenta una
     * sincronización desde GestoPago. El proveedor limita {@code getProductList.do} a
     * 3 invocaciones por día, por lo que las consultas normales no llaman a la API.
     */
    @GetMapping(value = "/gestopago", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ProductoResponse>> consultarProductos() {
        return ResponseEntity.ok(gestoPagoProductService.obtenerProductos());
    }

    /**
     * Fuerza una sincronización desde GestoPago y actualiza la caché MongoDB.
     * Debe usarse solo cuando sea necesario, por el límite diario del proveedor.
     */
    @PostMapping(value = "/gestopago/sincronizar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ProductoResponse>> sincronizarProductos() {
        return ResponseEntity.ok(gestoPagoProductService.sincronizarProductos());
    }
}
