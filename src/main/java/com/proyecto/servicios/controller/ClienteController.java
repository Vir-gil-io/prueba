package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ConsultaClientesRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;
import com.proyecto.servicios.service.ClienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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

/**
 * Clientes personas físicas. Toda la información llega en el cuerpo como DTO validado con
 * {@code @Valid}; los errores los responde {@link ManejadorGlobalExcepciones}.
 */
@Tag(name = "Clientes", description = "Registro, consulta, actualización parcial y baja lógica de clientes. Un CLIENTE solo ve y modifica sus propios datos; un EJECUTIVO administra a todos y es el único que da de baja o reactiva")
@RestController
@RequestMapping(value = "/clientes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ClienteController {

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    @Operation(operationId = "registrarCliente", summary = "Registrar un cliente",
            description = "Crea el cliente, su cuenta bancaria ACTIVA con el saldo inicial del sistema y su usuario de acceso. Público.")
    @SecurityRequirements
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<RegistroClienteResponse>> registrar(@Valid @RequestBody RegistroClienteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(RespuestaApi.exito(
                "Cliente registrado con su cuenta bancaria y su usuario de acceso", clienteService.registrar(request)));
    }

    @Operation(operationId = "consultarClientes", summary = "Consultar clientes",
            description = "Consulta única con criterios opcionales y combinables (deben cumplirse todos los enviados): "
                    + "id, curp, rfc, correo, numeroCuenta, nombre, apellidoPaterno, apellidoMaterno, activo y rango "
                    + "de fechas de registro. Envíe {} para consultar todos. Resultado paginado.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todos", value = "{}"),
            @ExampleObject(name = "Por CURP", value = "{\"curp\": \"PELJ900515HDFRPN09\"}"),
            @ExampleObject(name = "Por número de cuenta", value = "{\"numeroCuenta\": \"1234567897\"}"),
            @ExampleObject(name = "Activos por nombre", value = "{\"nombre\": \"juan\", \"activo\": true}"),
            @ExampleObject(name = "Registrados en un rango de fechas",
                    value = "{\"fechaDesde\": \"2026-12-01\", \"fechaHasta\": \"2026-12-31\", \"pagina\": 0, \"tamanio\": 20}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<ClienteResponse>>> consultar(
            @Valid @RequestBody ConsultaClientesRequest consulta,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.consulta(clienteService.consultar(consulta, usuario)));
    }

    @Operation(operationId = "actualizarCliente", summary = "Actualizar parcialmente un cliente",
            description = "El id va en el cuerpo. Solo cambian los campos enviados. CURP, RFC y número de cuenta no se "
                    + "modifican, y los campos que asigna el servidor (fechas, versión) se rechazan. activo=false aplica "
                    + "la baja lógica: inactiva al usuario y las cuentas activas. activo=true reactiva al cliente.")
    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<ClienteResponse>> actualizar(@Valid @RequestBody ActualizacionClienteRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("Cliente actualizado", clienteService.actualizar(request, usuario)));
    }
}
