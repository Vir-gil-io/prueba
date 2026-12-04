package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.seguridad.CodigoTotpRequest;
import com.proyecto.servicios.model.seguridad.CodigosRecuperacionResponse;
import com.proyecto.servicios.model.seguridad.EnrolamientoTotpResponse;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SegundoFactorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Segundo factor", description = "App autenticadora (TOTP) y códigos de recuperación del usuario autenticado")
@RestController
@RequestMapping(value = "/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class TotpController {

    private final SegundoFactorService segundoFactorService;

    public TotpController(SegundoFactorService segundoFactorService) {
        this.segundoFactorService = segundoFactorService;
    }

    @Operation(operationId = "enrolarTotp", summary = "Configurar la app autenticadora",
            description = "Devuelve la URI para el código QR y el secreto en Base32. No queda activa hasta confirmar un código.")
    @PostMapping("/totp/enrolamiento")
    public ResponseEntity<RespuestaApi<EnrolamientoTotpResponse>> enrolar(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("Escanea el código QR con tu app autenticadora",
                segundoFactorService.enrolar(usuario)));
    }

    @Operation(operationId = "activarTotp", summary = "Activar la app autenticadora",
            description = "Confirma con el primer código de la app y devuelve 10 códigos de recuperación, que solo se muestran una vez.")
    @PostMapping(value = "/totp/activacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<CodigosRecuperacionResponse>> activar(
            @Valid @RequestBody CodigoTotpRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("App autenticadora activada. Guarda tus códigos de recuperación",
                segundoFactorService.activar(usuario, request)));
    }

    @Operation(operationId = "desactivarTotp", summary = "Desactivar la app autenticadora",
            description = "Pide un código vigente de la app; también borra los códigos de recuperación.")
    @PostMapping(value = "/totp/desactivacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<Void>> desactivar(
            @Valid @RequestBody CodigoTotpRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        segundoFactorService.desactivar(usuario, request);
        return ResponseEntity.ok(RespuestaApi.exito("App autenticadora desactivada", null));
    }

    @Operation(operationId = "regenerarCodigosRecuperacion", summary = "Generar códigos de recuperación nuevos",
            description = "Pide un código vigente de la app; los códigos anteriores dejan de servir.")
    @PostMapping(value = "/recuperacion/regeneracion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<CodigosRecuperacionResponse>> regenerar(
            @Valid @RequestBody CodigoTotpRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.exito("Códigos de recuperación nuevos. Los anteriores ya no sirven",
                segundoFactorService.regenerarCodigos(usuario, request)));
    }
}
