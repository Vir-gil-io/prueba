package com.proyecto.servicios.security;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.onboarding.DatosPrueba;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRETO = "clave-de-pruebas-de-al-menos-32-bytes!!";
    private static final Instant AHORA = Instant.parse("2026-12-01T18:00:00Z");

    private final Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");

    @Test
    void elTokenGeneradoIdentificaAlUsuario() {
        JwtService servicio = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC));

        JwtService.TokenGenerado token = servicio.generar(usuario);

        assertThat(token.expiraEnSegundos()).isEqualTo(3600);
        assertThat(servicio.obtenerUsuarioId(token.token())).isEqualTo(20);
    }

    @Test
    void unTokenExpiradoSeRechaza() {
        String token = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC)).generar(usuario).token();
        JwtService dosHorasDespues = servicio(SECRETO, Clock.fixed(AHORA.plus(Duration.ofHours(2)), ZoneOffset.UTC));

        assertThatThrownBy(() -> dosHorasDespues.obtenerUsuarioId(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        String token = servicio("otra-clave-distinta-de-al-menos-32-bytes", Clock.fixed(AHORA, ZoneOffset.UTC))
                .generar(usuario).token();

        assertThatThrownBy(() -> servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC)).obtenerUsuarioId(token))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void unTokenAlteradoSeRechaza() {
        JwtService servicio = servicio(SECRETO, Clock.fixed(AHORA, ZoneOffset.UTC));
        String token = servicio.generar(usuario).token();
        String alterado = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertThatThrownBy(() -> servicio.obtenerUsuarioId(alterado)).isInstanceOf(JwtException.class);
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

        assertThat(servicio.obtenerUsuarioId(servicio.generar(usuario).token())).isEqualTo(20);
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
