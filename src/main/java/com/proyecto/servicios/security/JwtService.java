package com.proyecto.servicios.security;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Emite y valida los JWT de acceso (HMAC-SHA256). El token solo lleva identificadores (usuario,
 * sesión, cliente y correo): nunca datos sensibles. En cada petición el filtro vuelve a consultar la
 * sesión y el usuario, así que cerrar la sesión o desactivar al usuario quita el acceso aunque el
 * token no haya expirado.
 */
@Slf4j
@Component
public class JwtService {

    static final int BYTES_MINIMOS_CLAVE = 32;

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final long TOLERANCIA_RELOJ_SEGUNDOS = 30;
    private static final String CLAIM_SID = "sid";

    private final SecretKey clave;
    private final Duration expiracion;
    private final String emisor;
    private final Clock clock;
    private final JwtParser parser;

    public JwtService(SeguridadProperties seguridadProperties, Clock clock) {
        SeguridadProperties.Jwt jwt = seguridadProperties.jwt();
        this.clave = crearClave(jwt.secreto());
        this.expiracion = jwt.expiracion();
        this.emisor = jwt.emisor();
        this.clock = clock;
        this.parser = Jwts.parser()
                .verifyWith(clave)
                .requireIssuer(emisor)
                .clock(() -> Date.from(clock.instant()))
                .clockSkewSeconds(TOLERANCIA_RELOJ_SEGUNDOS)
                .build();
    }

    /**
     * Emite un token ligado a la sesión {@code sid}.
     *
     * @param vigencia tiempo de vida del token; nunca más que lo que le queda a la sesión
     */
    public TokenGenerado generar(Usuario usuario, String sid, Duration vigencia) {
        Instant ahora = clock.instant();
        String token = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(emisor)
                .subject(String.valueOf(usuario.getId()))
                .claim(CLAIM_SID, sid)
                .claim("clienteId", usuario.getClienteId())
                .claim("rol", usuario.getRol().name())
                .claim("correo", usuario.getCorreo())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(vigencia)))
                .signWith(clave, Jwts.SIG.HS256)
                .compact();
        return new TokenGenerado(token, vigencia.toSeconds());
    }

    /** Vigencia configurada de cada token ({@code JWT_EXPIRACION}). */
    public Duration vigencia() {
        return expiracion;
    }

    /**
     * Verifica firma, emisor y vigencia, y devuelve el usuario y la sesión del token.
     *
     * @throws JwtException si el token es inválido, expiró o no trae sesión
     */
    public TokenLeido leer(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String sid = claims.get(CLAIM_SID, String.class);
        if (!StringUtils.hasText(sid)) {
            throw new MalformedJwtException("El token no identifica una sesión");
        }
        try {
            return new TokenLeido(Integer.valueOf(claims.getSubject()), sid);
        } catch (NumberFormatException e) {
            throw new MalformedJwtException("El token no identifica a un usuario");
        }
    }

    private static SecretKey crearClave(String secreto) {
        if (!StringUtils.hasText(secreto)) {
            log.warn("JWT_SECRET no está configurado: se generó una clave aleatoria. Los tokens dejan de ser válidos "
                    + "al reiniciar la aplicación; configure JWT_SECRET en cualquier entorno compartido.");
            byte[] aleatoria = new byte[BYTES_MINIMOS_CLAVE];
            ALEATORIO.nextBytes(aleatoria);
            return Keys.hmacShaKeyFor(aleatoria);
        }
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < BYTES_MINIMOS_CLAVE) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 bytes (256 bits)");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    public record TokenGenerado(String token, long expiraEnSegundos) {
    }

    /** Usuario y sesión que identifica un token válido. */
    public record TokenLeido(Integer usuarioId, String sid) {
    }
}
