package com.proyecto.servicios.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;

/** Responde 401/403 con el mismo formato JSON que el resto de errores de la API. */
@Component
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ManejadorErroresSeguridad(ObjectMapper objectMapper, Clock clock) {
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        Object motivo = request.getAttribute(JwtAuthenticationFilter.ATRIBUTO_MOTIVO);
        if (JwtAuthenticationFilter.USUARIO_INACTIVO.equals(motivo)) {
            escribir(request, response, HttpStatus.FORBIDDEN, JwtAuthenticationFilter.USUARIO_INACTIVO,
                    "El usuario está inactivo");
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        if (JwtAuthenticationFilter.TOKEN_EXPIRADO.equals(motivo)) {
            escribir(request, response, HttpStatus.UNAUTHORIZED, JwtAuthenticationFilter.TOKEN_EXPIRADO,
                    "El token expiró; inicie sesión de nuevo");
        } else if (JwtAuthenticationFilter.TOKEN_INVALIDO.equals(motivo)) {
            escribir(request, response, HttpStatus.UNAUTHORIZED, JwtAuthenticationFilter.TOKEN_INVALIDO,
                    "El token no es válido");
        } else {
            escribir(request, response, HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                    "Se requiere iniciar sesión: envíe el header Authorization: Bearer <token>");
        }
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        escribir(request, response, HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tiene permiso para esta operación");
    }

    private void escribir(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                          String tipo, String mensaje) throws IOException {
        ErrorResponse error = new ErrorResponse();
        error.setCodigo(1);
        error.setMensaje(mensaje);
        error.setTipo(tipo);
        error.setRuta(request.getRequestURI());
        error.setFecha(OffsetDateTime.now(clock));

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
