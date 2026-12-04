package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.ConsultaCuentasRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.service.CuentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.proyecto.servicios.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Cuentas", description = "Cuentas bancarias de los clientes. Un CLIENTE consulta solo sus cuentas; crear cuentas y cambiar su estatus es exclusivo del EJECUTIVO")
@RestController
@RequestMapping(value = "/cuentas", produces = MediaType.APPLICATION_JSON_VALUE)
public class CuentaController {

    private final CuentaService cuentaService;

    public CuentaController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    @Operation(operationId = "crearCuenta", summary = "Crear una cuenta asociada a un cliente activo",
            description = "El número de cuenta y el estatus inicial (ACTIVA) los asigna el sistema.")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<CuentaResponse>> crear(@Valid @RequestBody CrearCuentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(RespuestaApi.exito("Cuenta creada", cuentaService.crear(request)));
    }

    @Operation(operationId = "consultarCuentas", summary = "Consultar cuentas",
            description = "Consulta única con criterios opcionales y combinables: numeroCuenta, clienteId y estatus. "
                    + "Cada cuenta incluye su saldo, así que consultar por numeroCuenta también es la consulta de saldo. "
                    + "Envíe {} para consultar todas. Resultado paginado.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todas", value = "{}"),
            @ExampleObject(name = "Saldo de una cuenta", value = "{\"numeroCuenta\": \"1234567897\"}"),
            @ExampleObject(name = "Cuentas de un cliente", value = "{\"clienteId\": 1}"),
            @ExampleObject(name = "Cuentas activas", value = "{\"estatus\": \"ACTIVA\", \"pagina\": 0, \"tamanio\": 20}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<CuentaResponse>>> consultar(
            @Valid @RequestBody ConsultaCuentasRequest consulta,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.consulta(cuentaService.consultar(consulta, usuario)));
    }

    @Operation(operationId = "actualizarCuenta", summary = "Actualizar parcialmente una cuenta",
            description = "El número de cuenta va en el cuerpo e identifica la cuenta; solo cambia el estatus. "
                    + "El saldo no se modifica por este medio.")
    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<CuentaResponse>> actualizar(@Valid @RequestBody ActualizacionCuentaRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Cuenta actualizada", cuentaService.actualizar(request)));
    }
}
