package com.proyecto.servicios.controller;

import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.SaldoResponse;
import com.proyecto.servicios.service.CuentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "Cuentas", description = "Cuentas bancarias de los clientes")
@RestController
@RequestMapping(value = "/cuentas", produces = MediaType.APPLICATION_JSON_VALUE)
public class CuentaController {

    private static final String REGEX_NUMERO_CUENTA = "^\\d{10}$";
    private static final String MENSAJE_NUMERO_CUENTA = "debe contener exactamente 10 dígitos";

    private final CuentaService cuentaService;

    public CuentaController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    @Operation(summary = "Crear una cuenta asociada a un cliente activo")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CuentaResponse> crear(@Valid @RequestBody CrearCuentaRequest request) {
        CuentaResponse cuenta = cuentaService.crear(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{numeroCuenta}").buildAndExpand(cuenta.numeroCuenta()).toUri();
        return ResponseEntity.created(ubicacion).body(cuenta);
    }

    @Operation(summary = "Consultar cuentas", description = "Filtros opcionales combinables: clienteId y estatus "
            + "(p. ej. estatus=ACTIVA para las cuentas activas). Paginado.")
    @GetMapping
    public ResponseEntity<PaginaResponse<CuentaResponse>> buscar(
            @RequestParam(required = false) @Positive(message = "debe ser mayor a cero") Integer clienteId,
            @RequestParam(required = false) EstatusCuenta estatus,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "no puede ser negativa") int pagina,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "debe ser al menos 1")
            @Max(value = 100, message = "no puede ser mayor a 100") int tamanio) {
        return ResponseEntity.ok(cuentaService.buscar(clienteId, estatus, pagina, tamanio));
    }

    @Operation(summary = "Consultar una cuenta por número de cuenta")
    @GetMapping("/{numeroCuenta}")
    public ResponseEntity<CuentaResponse> obtener(
            @PathVariable @Pattern(regexp = REGEX_NUMERO_CUENTA, message = MENSAJE_NUMERO_CUENTA) String numeroCuenta) {
        return ResponseEntity.ok(cuentaService.obtenerPorNumero(numeroCuenta));
    }

    @Operation(summary = "Consultar el saldo de una cuenta")
    @GetMapping("/{numeroCuenta}/saldo")
    public ResponseEntity<SaldoResponse> consultarSaldo(
            @PathVariable @Pattern(regexp = REGEX_NUMERO_CUENTA, message = MENSAJE_NUMERO_CUENTA) String numeroCuenta) {
        return ResponseEntity.ok(cuentaService.consultarSaldo(numeroCuenta));
    }

    @Operation(summary = "Actualizar parcialmente una cuenta",
            description = "Cambia el estatus. El número de cuenta y el saldo no se modifican por este medio.")
    @PatchMapping(value = "/{numeroCuenta}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CuentaResponse> actualizar(
            @PathVariable @Pattern(regexp = REGEX_NUMERO_CUENTA, message = MENSAJE_NUMERO_CUENTA) String numeroCuenta,
            @Valid @RequestBody ActualizacionCuentaRequest request) {
        return ResponseEntity.ok(cuentaService.actualizar(numeroCuenta, request));
    }
}
