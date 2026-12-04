package com.proyecto.servicios.security;

import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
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
import java.util.Set;

/**
 * Autentica la petición con el header {@code Authorization: Bearer <jwt>} y la sesión del claim
 * {@code sid}. Si el token falta, no es válido o su sesión ya no está ACTIVA, la petición sigue sin
 * autenticación y Spring Security responde 401 en las rutas protegidas; el motivo se deja en un
 * atributo para que la respuesta lo explique.
 *
 * <p>Se registra solo dentro de la cadena de Spring Security (no como filtro de servlet).</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String ATRIBUTO_MOTIVO = JwtAuthenticationFilter.class.getName() + ".motivo";
    public static final String TOKEN_EXPIRADO = "TOKEN_EXPIRADO";
    public static final String TOKEN_INVALIDO = "TOKEN_INVALIDO";
    public static final String USUARIO_INACTIVO = "USUARIO_INACTIVO";
    public static final String SESION_REEMPLAZADA = "SESION_REEMPLAZADA";
    public static final String SESION_EXPIRADA = "SESION_EXPIRADA";
    public static final String SESION_CERRADA = "SESION_CERRADA";

    /** El latido del cliente consulta la sesión sin mantenerla viva. */
    public static final String RUTA_LATIDO = "/auth/sesion/consulta";
    /** El BFF renueva el token por su cuenta (también desde el latido): tampoco es actividad del usuario. */
    public static final String RUTA_RENOVACION = "/auth/sesion/renovacion";

    private static final Set<String> RUTAS_SIN_ACTIVIDAD = Set.of(RUTA_LATIDO, RUTA_RENOVACION);

    private static final String PREFIJO_BEARER = "Bearer ";

    private final JwtService jwtService;
    private final SesionService sesionService;
    private final WebAuthenticationDetailsSource detallesSource = new WebAuthenticationDetailsSource();

    public JwtAuthenticationFilter(JwtService jwtService, SesionService sesionService) {
        this.jwtService = jwtService;
        this.sesionService = sesionService;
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
            JwtService.TokenLeido leido = jwtService.leer(token);
            UsuarioAutenticado usuario = sesionService.validarAcceso(leido.usuarioId(), leido.sid(),
                    !RUTAS_SIN_ACTIVIDAD.contains(request.getRequestURI()));

            UsernamePasswordAuthenticationToken autenticacion =
                    UsernamePasswordAuthenticationToken.authenticated(usuario, null,
                            List.of(new SimpleGrantedAuthority(usuario.rol().autoridad())));
            autenticacion.setDetails(detallesSource.buildDetails(request));
            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(autenticacion);
            SecurityContextHolder.setContext(contexto);
        } catch (ExpiredJwtException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, TOKEN_EXPIRADO);
        } catch (UsuarioInactivoException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, USUARIO_INACTIVO);
        } catch (SesionInvalidaException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, e.getMotivo());
        } catch (JwtException | IllegalArgumentException e) {
            request.setAttribute(ATRIBUTO_MOTIVO, TOKEN_INVALIDO);
        }
    }
}
