package com.proyecto.servicios.security;

import com.proyecto.servicios.service.UsuarioService;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.exception.UsuarioNoEncontradoException;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Autentica la petición con el header {@code Authorization: Bearer <jwt>}. Si el token falta o no
 * es válido, la petición sigue sin autenticación y Spring Security responde 401 en las rutas
 * protegidas; el motivo se deja en un atributo para que la respuesta lo explique.
 *
 * <p>Se registra solo dentro de la cadena de Spring Security (no como filtro de servlet).</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String ATRIBUTO_MOTIVO = JwtAuthenticationFilter.class.getName() + ".motivo";
    public static final String TOKEN_EXPIRADO = "TOKEN_EXPIRADO";
    public static final String TOKEN_INVALIDO = "TOKEN_INVALIDO";
    public static final String USUARIO_INACTIVO = "USUARIO_INACTIVO";

    private static final String PREFIJO_BEARER = "Bearer ";
    private static final List<SimpleGrantedAuthority> PERMISOS = List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"));

    private final JwtService jwtService;
    private final UsuarioService usuarioService;
    private final WebAuthenticationDetailsSource detallesSource = new WebAuthenticationDetailsSource();

    public JwtAuthenticationFilter(JwtService jwtService, UsuarioService usuarioService) {
        this.jwtService = jwtService;
        this.usuarioService = usuarioService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, PREFIJO_BEARER, 0, PREFIJO_BEARER.length())) {
            autenticar(header.substring(PREFIJO_BEARER.length()).trim(), request);
        }
        chain.doFilter(request, response);
    }

    private void autenticar(String token, HttpServletRequest request) {
        try {
            Integer usuarioId = jwtService.obtenerUsuarioId(token);
            UsuarioAutenticado usuario = usuarioService.obtenerUsuarioActivo(usuarioId);

            UsernamePasswordAuthenticationToken autenticacion =
                    UsernamePasswordAuthenticationToken.authenticated(usuario, null, PERMISOS);
            autenticacion.setDetails(detallesSource.buildDetails(request));
            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(autenticacion);
            SecurityContextHolder.setContext(contexto);
        } catch (ExpiredJwtException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, TOKEN_EXPIRADO);
        } catch (UsuarioInactivoException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, USUARIO_INACTIVO);
        } catch (JwtException | IllegalArgumentException | UsuarioNoEncontradoException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, TOKEN_INVALIDO);
        }
    }
}
