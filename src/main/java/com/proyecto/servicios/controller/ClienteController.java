package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.FiltroClientes;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;
import com.proyecto.servicios.service.ClienteService;
import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.Curp;
import com.proyecto.servicios.validacion.Rfc;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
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
import java.time.LocalDate;

/**
 * Clientes personas físicas. Las búsquedas por una clave única (CURP, RFC, correo o número de
 * cuenta) devuelven un cliente o 404; si llegan varias, la precedencia es
 * CURP &gt; RFC &gt; correo &gt; número de cuenta. Sin clave única se listan los clientes paginados
 * con filtros opcionales combinables.
 */
@Tag(name = "Clientes", description = "Registro, consulta, actualización parcial y baja lógica de clientes")
@RestController
@RequestMapping(value = "/clientes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ClienteController {

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    @Operation(summary = "Registrar un cliente",
            description = "Crea el cliente, su cuenta bancaria ACTIVA con el saldo inicial del sistema y su usuario de acceso. Público.")
    @SecurityRequirements
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistroClienteResponse> registrar(@Valid @RequestBody RegistroClienteRequest request) {
        RegistroClienteResponse respuesta = clienteService.registrar(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(respuesta.cliente().id()).toUri();
        return ResponseEntity.created(ubicacion).body(respuesta);
    }

    @Operation(summary = "Consultar clientes", description = "Todos los parámetros son opcionales. "
            + "Sin curp, rfc, correo ni numeroCuenta devuelve la lista paginada, filtrada por nombre, apellidoPaterno, "
            + "apellidoMaterno (coincidencia exacta sin distinguir acentos ni mayúsculas), activo y rango de fechas de "
            + "registro. Con alguno de esos cuatro devuelve un solo cliente buscado por esa clave única e ignora los "
            + "demás filtros; si se envían varios, la prioridad es curp, rfc, correo y numeroCuenta.")
    @GetMapping(params = {"!curp", "!rfc", "!correo", "!numeroCuenta"})
    public ResponseEntity<PaginaResponse<ClienteResponse>> buscar(
            @RequestParam(required = false) @Size(max = 50, message = "no debe exceder 50 caracteres") String nombre,
            @RequestParam(required = false) @Size(max = 50, message = "no debe exceder 50 caracteres") String apellidoPaterno,
            @RequestParam(required = false) @Size(max = 50, message = "no debe exceder 50 caracteres") String apellidoMaterno,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "no puede ser negativa") int pagina,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "debe ser al menos 1")
            @Max(value = 100, message = "no puede ser mayor a 100") int tamanio) {
        FiltroClientes filtro = new FiltroClientes(nombre, apellidoPaterno, apellidoMaterno, activo, fechaDesde, fechaHasta);
        return ResponseEntity.ok(clienteService.buscar(filtro, pagina, tamanio));
    }

    // En las búsquedas por clave única, required = false solo afecta a la documentación: la condición
    // params de @GetMapping ya garantiza que el parámetro llega. Springdoc junta estos métodos con buscar()
    // en una sola operación GET /clientes; si quedaran obligatorios, Swagger UI no dejaría consultar la lista.
    @Operation(summary = "Buscar un cliente por CURP")
    @GetMapping(params = "curp")
    public ResponseEntity<ClienteResponse> buscarPorCurp(@RequestParam(required = false) @Curp String curp) {
        return ResponseEntity.ok(clienteService.obtenerPorCurp(curp));
    }

    @Operation(summary = "Buscar un cliente por RFC")
    @GetMapping(params = {"rfc", "!curp"})
    public ResponseEntity<ClienteResponse> buscarPorRfc(@RequestParam(required = false) @Rfc String rfc) {
        return ResponseEntity.ok(clienteService.obtenerPorRfc(rfc));
    }

    @Operation(summary = "Buscar un cliente por correo electrónico")
    @GetMapping(params = {"correo", "!curp", "!rfc"})
    public ResponseEntity<ClienteResponse> buscarPorCorreo(@RequestParam(required = false) @CorreoElectronico String correo) {
        return ResponseEntity.ok(clienteService.obtenerPorCorreo(correo));
    }

    @Operation(summary = "Buscar el cliente dueño de un número de cuenta")
    @GetMapping(params = {"numeroCuenta", "!curp", "!rfc", "!correo"})
    public ResponseEntity<ClienteResponse> buscarPorNumeroCuenta(
            @RequestParam(required = false) @Pattern(regexp = "^\\d{10}$", message = "debe contener exactamente 10 dígitos")
            String numeroCuenta) {
        return ResponseEntity.ok(clienteService.obtenerPorNumeroCuenta(numeroCuenta));
    }

    @Operation(summary = "Consultar un cliente por id")
    @GetMapping("/{id}")
    public ResponseEntity<ClienteResponse> obtener(@PathVariable @Positive(message = "debe ser mayor a cero") Integer id) {
        return ResponseEntity.ok(clienteService.obtenerPorId(id));
    }

    @Operation(summary = "Actualizar parcialmente un cliente",
            description = "Solo cambia lo enviado. CURP, RFC y número de cuenta no se pueden modificar. "
                    + "activo=false aplica la baja lógica (inactiva usuario y cuentas activas); activo=true reactiva.")
    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClienteResponse> actualizar(@PathVariable @Positive(message = "debe ser mayor a cero") Integer id,
                                                      @Valid @RequestBody ActualizacionClienteRequest request) {
        return ResponseEntity.ok(clienteService.actualizar(id, request));
    }
}
