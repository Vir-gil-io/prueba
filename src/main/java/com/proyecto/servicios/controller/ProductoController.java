package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.gestopago.ConsultaCatalogoRequest;
import com.proyecto.servicios.model.gestopago.DetalleServicioRequest;
import com.proyecto.servicios.model.gestopago.ProductoResponse;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;
import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.service.GestoPagoProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Productos GestoPago", description = "Catálogo de productos, leído desde la caché MongoDB")
@RestController
@RequestMapping("/productos")
public class ProductoController {

    private final GestoPagoProductService gestoPagoProductService;
    private final CatalogoService catalogoService;

    public ProductoController(GestoPagoProductService gestoPagoProductService, CatalogoService catalogoService) {
        this.gestoPagoProductService = gestoPagoProductService;
        this.catalogoService = catalogoService;
    }

    @Operation(operationId = "consultarCatalogo", summary = "Consultar el catálogo de servicios",
            description = "Público. Un servicio por idServicio con sus productos, grupo, logo y descripción. "
                    + "Criterios opcionales y combinables: texto, grupo y soloDisponibles; tamanio máximo 50. "
                    + "Lee la caché MongoDB, nunca la API de GestoPago.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todo", value = "{}"),
            @ExampleObject(name = "Recargas disponibles",
                    value = "{\"grupo\": \"RECARGAS\", \"soloDisponibles\": true, \"tamanio\": 12}"),
            @ExampleObject(name = "Búsqueda", value = "{\"texto\": \"telcel\"}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<ServicioCatalogoResponse>>> consultarCatalogo(
            @Valid @RequestBody ConsultaCatalogoRequest consulta) {
        return ResponseEntity.ok(RespuestaApi.consulta(catalogoService.consultar(consulta)));
    }

    @Operation(operationId = "detalleServicio", summary = "Detalle de un servicio del catálogo",
            description = "Público. Devuelve el servicio con todos sus productos ordenados por precio.")
    @PostMapping(value = "/detalle", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<ServicioCatalogoResponse>> detalleServicio(
            @Valid @RequestBody DetalleServicioRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Detalle del servicio", catalogoService.detalle(request)));
    }

    /**
     * Devuelve el catálogo almacenado en MongoDB. Si la caché está vacía, intenta una
     * sincronización desde GestoPago. El proveedor limita {@code getProductList.do} a
     * 3 invocaciones por día, por lo que las consultas normales no llaman a la API.
     */
    @GetMapping(value = "/gestopago", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<List<ProductoResponse>>> consultarProductos() {
        List<ProductoResponse> productos = gestoPagoProductService.obtenerProductos();
        return ResponseEntity.ok(RespuestaApi.exito("Catálogo de productos: " + productos.size() + " productos", productos));
    }

    /**
     * Fuerza una sincronización desde GestoPago y actualiza la caché MongoDB. Solo EJECUTIVO: consume
     * una de las 3 llamadas diarias que permite el proveedor.
     */
    @PostMapping(value = "/gestopago/sincronizar", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<List<ProductoResponse>>> sincronizarProductos() {
        List<ProductoResponse> productos = gestoPagoProductService.sincronizarProductos();
        return ResponseEntity.ok(RespuestaApi.exito(
                "Catálogo sincronizado con GestoPago: " + productos.size() + " productos", productos));
    }
}
