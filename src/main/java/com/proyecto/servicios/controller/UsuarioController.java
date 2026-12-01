package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuarios", description = "Usuarios de acceso de los clientes")
@RestController
@RequestMapping(value = "/usuarios", produces = MediaType.APPLICATION_JSON_VALUE)
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @Operation(summary = "Filtrar usuarios", description = "Filtros opcionales combinables: correo, activo y clienteId. Paginado.")
    @GetMapping("/filtro")
    public ResponseEntity<PaginaResponse<UsuarioResponse>> filtrar(
            @RequestParam(required = false) @Size(max = 100, message = "no debe exceder 100 caracteres") String correo,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(required = false) @Positive(message = "debe ser mayor a cero") Integer clienteId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "no puede ser negativa") int pagina,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "debe ser al menos 1")
            @Max(value = 100, message = "no puede ser mayor a 100") int tamanio) {
        return ResponseEntity.ok(usuarioService.filtrar(correo, activo, clienteId, pagina, tamanio));
    }

    @Operation(summary = "Agregar el usuario de acceso de un cliente",
            description = "Para un cliente activo que aún no tiene usuario; el correo del cliente es el nombre de usuario.")
    @PutMapping(value = "/agregar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UsuarioResponse> agregar(@Valid @RequestBody AgregarUsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.agregar(request));
    }
}
