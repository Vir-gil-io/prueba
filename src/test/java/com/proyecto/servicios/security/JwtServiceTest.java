package com.proyecto.servicios.security;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.onboarding.DatosPrueba;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRETO = "clave-de-pruebas-de-al-menos-32-bytes!!";
    private static final Instant AHORA = Instant.parse("2026-12-01T18:00:00Z");
    private static final String SID = "6f1c2f8e-3a4b-4c5d-8e9f-0a1b2c3d4e5f";

    private final Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");

    @Test
    void generarIncluyeSidYLeerLoDevuelve() {
        JwtService servicio = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC));

        JwtService.TokenGenerado token = servicio.generar(usuario, SID, Duration.ofMinutes(15));

        assertThat(token.expiraEnSegundos()).isEqualTo(900);
        assertThat(servicio.leer(token.token())).isEqualTo(new JwtService.TokenLeido(20, SID));
        assertThat(servicio.vigencia()).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void unTokenSinSidSeRechaza() {
        String sinSid = Jwts.builder().issuer("pruebas").subject("20")
                .expiration(Date.from(AHORA.plus(Duration.ofMinutes(10))))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC)).leer(sinSid))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiradoLanzaExpiredJwtException() {
        String token = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC))
                .generar(usuario, SID, Duration.ofMinutes(15)).token();
        JwtService veinteMinutosDespues =
                servicio(SECRETO, Clock.fixed(AHORA.plus(Duration.ofMinutes(20)), ZoneOffset.UTC));

        assertThatThrownBy(() -> veinteMinutosDespues.leer(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        String token = servicio("otra-clave-distinta-de-al-menos-32-bytes", Clock.fixed(AHORA, ZoneOffset.UTC))
                .generar(usuario, SID, Duration.ofMinutes(15)).token();

        assertThatThrownBy(() -> servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC)).leer(token))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void unTokenAlteradoSeRechaza() {
        JwtService servicio = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC));
        String token = servicio.generar(usuario, SID, Duration.ofMinutes(15)).token();
        String alterado = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertThatThrownBy(() -> servicio.leer(alterado)).isInstanceOf(JwtException.class);
    }

    @Test
    void unSecretoDeMenosDe32BytesImpideArrancar() {
        assertThatThrownBy(() -> servicio("corta", Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void sinSecretoSeGeneraUnaClaveAleatoriaFuncional() {
        JwtService servicio = servicio("", Clock.systemUTC());

        assertThat(servicio.leer(servicio.generar(usuario, SID, Duration.ofMinutes(15)).token()).usuarioId())
                .isEqualTo(20);
    }

    private static JwtService servicio(String secreto, Clock clock) {
        SeguridadProperties propiedades = new SeguridadProperties(
                new SeguridadProperties.Jwt(secreto, Duration.ofMinutes(60), "pruebas"),
                new SeguridadProperties.Login(5, Duration.ofMinutes(15)),
                new SeguridadProperties.Cors(List.of()),
                4, new SeguridadProperties.EjecutivoInicial("", ""));
        return new JwtService(propiedades, clock);
    }
}
