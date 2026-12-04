package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.SegundoFactorProperties;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretosSegundoFactorTest {

    private final SecretosSegundoFactor secretos = new SecretosSegundoFactor(propiedades(new byte[32]));

    @Test
    void cifrarYDescifrarRecuperaLosBytes() {
        byte[] secreto = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

        String guardado = secretos.cifrar(secreto);

        assertThat(guardado).doesNotContain("MTIzNDU2Nzg5MDEyMzQ1Njc4OTA").hasSizeLessThanOrEqualTo(120);
        assertThat(secretos.descifrar(guardado)).isEqualTo(secreto);
    }

    @Test
    void cadaCifradoUsaUnIvDistinto() {
        byte[] secreto = new byte[20];

        assertThat(secretos.cifrar(secreto)).isNotEqualTo(secretos.cifrar(secreto));
    }

    @Test
    void otraClaveNoPuedeDescifrar() {
        byte[] otra = new byte[32];
        otra[0] = 1;
        String guardado = secretos.cifrar(new byte[20]);

        assertThatThrownBy(() -> new SecretosSegundoFactor(propiedades(otra)).descifrar(guardado))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void hmacEsEstableYDependeDeLaClave() {
        byte[] otra = new byte[32];
        otra[0] = 1;

        assertThat(secretos.hmac("dato")).hasSize(44).isEqualTo(secretos.hmac("dato"));
        assertThat(new SecretosSegundoFactor(propiedades(otra)).hmac("dato")).isNotEqualTo(secretos.hmac("dato"));
    }

    @Test
    void claveCortaONoBase64ImpideArrancar() {
        assertThatThrownBy(() -> new SecretosSegundoFactor(propiedades(new byte[16])))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 bytes");
        assertThatThrownBy(() -> new SecretosSegundoFactor(conClave("no es base64!")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Base64");
    }

    @Test
    void sinClaveFuncionaConUnaAleatoria() {
        SecretosSegundoFactor aleatorios = new SecretosSegundoFactor(conClave(""));

        assertThat(aleatorios.descifrar(aleatorios.cifrar(new byte[]{1, 2, 3}))).containsExactly(1, 2, 3);
    }

    private static SegundoFactorProperties propiedades(byte[] clave) {
        return conClave(Base64.getEncoder().encodeToString(clave));
    }

    private static SegundoFactorProperties conClave(String clave) {
        return new SegundoFactorProperties(clave, Duration.ofMinutes(5), 5, Duration.ofMinutes(5),
                Duration.ofSeconds(60), 5, Duration.ofMinutes(2), "Ventanilla", 10);
    }
}
