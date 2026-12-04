package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Sesión")
@RestController
@RequestMapping(value = "/auth/sesion", produces = MediaType.APPLICATION_JSON_VALUE)
public class SesionController {

    private final SesionService sesionService;

    public SesionController(SesionService sesionService) {
        this.sesionService = sesionService;
    }

    @Operation(operationId = "renovarToken", summary = "Renovar el token",
            description = "Emite otro JWT de la misma sesión. La sesión conserva su duración máxima.")
    @PostMapping("/renovacion")
    public ResponseEntity<RespuestaApi<LoginResponse>> renovar(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("Token renovado", sesionService.renovar(usuario)));
    }

    @Operation(operationId = "consultarSesion", summary = "Consultar la sesión",
            description = "Latido del cliente: no cuenta como actividad, así que no evita la expiración por inactividad.")
    @PostMapping("/consulta")
    public ResponseEntity<RespuestaApi<SesionResponse>> consultar(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("Sesión activa", sesionService.consultar(usuario)));
    }

    @Operation(operationId = "cerrarSesion", summary = "Cerrar la sesión",
            description = "Cierra la sesión en el servidor; el token deja de servir de inmediato.")
    @PostMapping("/cierre")
    public ResponseEntity<RespuestaApi<Void>> cerrar(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        sesionService.cerrar(usuario);
        return ResponseEntity.ok(RespuestaApi.exito("Sesión cerrada", null));
    }
}
