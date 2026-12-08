package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.catalogos.CodigoPostalResponse;
import com.proyecto.servicios.model.catalogos.ConsultaCodigoPostalRequest;
import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;
import com.proyecto.servicios.service.CatalogoGeograficoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Catálogos", description = "Países, entidades federativas y códigos postales para los formularios de registro y domicilio")
@RestController
@RequestMapping("/catalogos")
public class CatalogoController {

    private final CatalogoGeograficoService catalogoGeograficoService;

    public CatalogoController(CatalogoGeograficoService catalogoGeograficoService) {
        this.catalogoGeograficoService = catalogoGeograficoService;
    }

    @Operation(operationId = "consultarPaises", summary = "Consultar países",
            description = "Público y sin cuerpo. Códigos ISO 3166-1 con nombre en español; México primero y "
                    + "el resto en orden alfabético.")
    @PostMapping(value = "/paises/consulta", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<List<PaisResponse>>> consultarPaises() {
        List<PaisResponse> paises = catalogoGeograficoService.paises();
        return ResponseEntity.ok(RespuestaApi.exito("Países: " + paises.size(), paises));
    }

    @Operation(operationId = "consultarEstados", summary = "Consultar entidades federativas",
            description = "Público y sin cuerpo. Las 32 entidades con su clave INEGI y su código de CURP.")
    @PostMapping(value = "/estados/consulta", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<List<EstadoResponse>>> consultarEstados() {
        List<EstadoResponse> estados = catalogoGeograficoService.estados();
        return ResponseEntity.ok(RespuestaApi.exito("Entidades federativas: " + estados.size(), estados));
    }

    @Operation(operationId = "consultarCodigoPostal", summary = "Consultar un código postal",
            description = "Público. Estado, municipio, ciudad y asentamientos (colonias) del código postal, según "
                    + "el catálogo de SEPOMEX. 404 CODIGO_POSTAL_NO_ENCONTRADO si no existe.")
    @PostMapping(value = "/codigos-postales/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<CodigoPostalResponse>> consultarCodigoPostal(
            @Valid @RequestBody ConsultaCodigoPostalRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Código postal encontrado",
                catalogoGeograficoService.codigoPostal(request)));
    }
}
