package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.DesafioResponse;
import com.proyecto.servicios.model.seguridad.EnvioCodigoResponse;
import com.proyecto.servicios.model.seguridad.RecuperacionSolicitadaResponse;
import com.proyecto.servicios.model.seguridad.RestablecimientoContrasenaRequest;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.model.seguridad.SolicitudRecuperacionRequest;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.RecuperacionContrasenaService;
import com.proyecto.servicios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación")
@RestController
@RequestMapping(value = "/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

    private final AuthService authService;
    private final UsuarioService usuarioService;
    private final RecuperacionContrasenaService recuperacionContrasenaService;

    public AuthController(AuthService authService, UsuarioService usuarioService,
                          RecuperacionContrasenaService recuperacionContrasenaService) {
        this.authService = authService;
        this.usuarioService = usuarioService;
        this.recuperacionContrasenaService = recuperacionContrasenaService;
    }

    @Operation(operationId = "iniciarSesion", summary = "Iniciar sesión (paso 1: contraseña)",
            description = "Si la contraseña es correcta devuelve un desafío; el token se obtiene al verificar el segundo factor. Público.")
    @SecurityRequirements
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<DesafioResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Confirma tu identidad para continuar", authService.login(request)));
    }

    @Operation(operationId = "enviarCodigoCorreo", summary = "Enviar el código por correo",
            description = "Envía un código de 6 dígitos, válido 5 minutos. Pedir otro invalida el anterior. Público.")
    @SecurityRequirements
    @PostMapping(value = "/segundo-factor/codigo-correo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<EnvioCodigoResponse>> enviarCodigoCorreo(@Valid @RequestBody DesafioRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Te enviamos un código a tu correo", authService.enviarCodigoCorreo(request)));
    }

    @Operation(operationId = "verificarSegundoFactor", summary = "Iniciar sesión (paso 2: segundo factor)",
            description = "Devuelve en datos.token un JWT para el header Authorization: Bearer <token>. Si ya hay una "
                    + "sesión activa responde 409 SESION_ACTIVA con sus datos. Con recordarDispositivo=true y un "
                    + "código correcto, un cliente recibe en datos.dispositivo una llave que vence a la medianoche; "
                    + "con metodo=DISPOSITIVO y esa llave como código entra sin otro código ni aviso por correo. Una "
                    + "llave que ya no sirve responde 422 DISPOSITIVO_NO_RECORDADO y no cuenta como intento. Público.")
    @SecurityRequirements
    @PostMapping(value = "/segundo-factor", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<LoginResponse>> verificarSegundoFactor(@Valid @RequestBody SegundoFactorRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Inicio de sesión exitoso", authService.verificarSegundoFactor(request)));
    }

    @Operation(operationId = "reemplazarSesion", summary = "Cerrar la otra sesión y continuar aquí",
            description = "Con un desafío verificado hace menos de 2 minutos, cierra la sesión activa y abre la nueva. "
                    + "Si al verificar se pidió recordar el dispositivo, datos.dispositivo trae la llave. Público.")
    @SecurityRequirements
    @PostMapping(value = "/sesion/reemplazo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<LoginResponse>> reemplazarSesion(@Valid @RequestBody DesafioRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Cerramos tu otra sesión. Inicio de sesión exitoso",
                authService.reemplazarSesion(request)));
    }

    @Operation(operationId = "cambiarContrasena", summary = "Cambiar la contraseña",
            description = "Pide la contraseña actual. Una actual incorrecta cuenta como intento fallido de inicio de "
                    + "sesión. Se avisa por correo del cambio.")
    @PostMapping(value = "/contrasena/cambio", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<Void>> cambiarContrasena(
            @Valid @RequestBody CambioContrasenaRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        usuarioService.cambiarContrasena(usuario, request);
        return ResponseEntity.ok(RespuestaApi.exito("Contraseña actualizada", null));
    }

    @Operation(operationId = "solicitarRestablecimientoContrasena", summary = "Olvidé mi contraseña (paso 1: pedir el código)",
            description = "Envía al correo un código de 6 dígitos, válido 10 minutos y de un solo uso. Pedir otro "
                    + "invalida el anterior. La respuesta es la misma aunque el correo no esté registrado o esté "
                    + "inactivo, y dentro de la espera entre envíos no se manda otro correo. Público.")
    @SecurityRequirements
    @PostMapping(value = "/contrasena/recuperacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<RecuperacionSolicitadaResponse>> solicitarRestablecimientoContrasena(
            @Valid @RequestBody SolicitudRecuperacionRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito(
                "Si el correo está registrado, te enviamos un código para restablecer tu contraseña",
                recuperacionContrasenaService.solicitar(request)));
    }

    @Operation(operationId = "restablecerContrasena", summary = "Olvidé mi contraseña (paso 2: contraseña nueva)",
            description = "Con el código del correo fija la contraseña nueva, cierra la sesión abierta y avisa por "
                    + "correo. Un código incorrecto responde 422 CODIGO_INCORRECTO con los intentos que quedan; "
                    + "vencido, usado o sin intentos, 422 CODIGO_NO_VIGENTE. Después se entra con el segundo "
                    + "factor de siempre. Público.")
    @SecurityRequirements
    @PostMapping(value = "/contrasena/restablecimiento", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<Void>> restablecerContrasena(
            @Valid @RequestBody RestablecimientoContrasenaRequest request) {
        recuperacionContrasenaService.restablecer(request);
        return ResponseEntity.ok(RespuestaApi.exito("Listo, ya puedes entrar con tu nueva contraseña", null));
    }
}
