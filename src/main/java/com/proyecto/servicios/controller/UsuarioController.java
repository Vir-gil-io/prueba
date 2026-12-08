package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.ConsultaUsuariosRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.model.seguridad.ReinicioSegundoFactorRequest;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SegundoFactorService;
import com.proyecto.servicios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuarios", description = "Usuarios de acceso. Un CLIENTE consulta solo su usuario; agregar usuarios es exclusivo del EJECUTIVO")
@RestController
@RequestMapping(value = "/usuarios", produces = MediaType.APPLICATION_JSON_VALUE)
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final SegundoFactorService segundoFactorService;

    public UsuarioController(UsuarioService usuarioService, SegundoFactorService segundoFactorService) {
        this.usuarioService = usuarioService;
        this.segundoFactorService = segundoFactorService;
    }

    @Operation(operationId = "consultarUsuarios", summary = "Consultar usuarios",
            description = "Consulta única con criterios opcionales y combinables: correo, activo y clienteId. "
                    + "Envíe {} para consultar todos. Resultado paginado; nunca incluye contraseñas.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todos", value = "{}"),
            @ExampleObject(name = "Usuarios activos", value = "{\"activo\": true}"),
            @ExampleObject(name = "Usuario de un cliente", value = "{\"clienteId\": 1}"),
            @ExampleObject(name = "Por correo", value = "{\"correo\": \"juan.perez@correo.com\"}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<UsuarioResponse>>> consultar(
            @Valid @RequestBody ConsultaUsuariosRequest consulta,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.consulta(usuarioService.consultar(consulta, usuario)));
    }

    @Operation(operationId = "agregarUsuario", summary = "Agregar el usuario de acceso de un cliente",
            description = "Para un cliente activo que aún no tiene usuario; el correo del cliente es el nombre de usuario.")
    @PutMapping(value = "/agregar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<UsuarioResponse>> agregar(@Valid @RequestBody AgregarUsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespuestaApi.exito("Usuario de acceso creado", usuarioService.agregar(request)));
    }

    @Operation(operationId = "reiniciarSegundoFactor", summary = "Reiniciar el segundo factor de un cliente",
            description = "Solo EJECUTIVO. Quita la app autenticadora y los códigos de recuperación del cliente y "
                    + "cierra su sesión; vuelve a entrar con el código por correo.")
    @PostMapping(value = "/segundo-factor/reinicio", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<Void>> reiniciarSegundoFactor(
            @Valid @RequestBody ReinicioSegundoFactorRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado ejecutivo) {
        segundoFactorService.reiniciar(request, ejecutivo);
        return ResponseEntity.ok(RespuestaApi.exito("Segundo factor reiniciado; el cliente entrará con código por correo", null));
    }
}
