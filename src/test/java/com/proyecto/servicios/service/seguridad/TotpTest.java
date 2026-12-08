package com.proyecto.servicios.service.seguridad;

import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** RFC 6238, apéndice B (SHA-1), truncado a 6 dígitos. */
class TotpTest {

    private static final byte[] SECRETO = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final Instant AHORA = Instant.ofEpochSecond(1111111111);
    private static final long PASO = Totp.paso(AHORA);

    @ParameterizedTest
    @CsvSource({"59, 287082", "1111111109, 81804", "1111111111, 50471", "1234567890, 5924", "2000000000, 279037"})
    void vectoresDelRfc6238(long segundos, int esperado) {
        assertThat(Totp.codigo(SECRETO, Totp.paso(Instant.ofEpochSecond(segundos)))).isEqualTo(esperado);
    }

    @Test
    void base32DelSecretoDePrueba() {
        assertThat(new Base32().encodeAsString(SECRETO)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    }

    @Test
    void elPasoEsDeTreintaSegundos() {
        assertThat(Totp.paso(Instant.ofEpochSecond(59))).isEqualTo(1);
        assertThat(Totp.paso(Instant.ofEpochSecond(60))).isEqualTo(2);
    }

    @Test
    void aceptaElPasoActualElAnteriorYElSiguiente() {
        assertThat(Totp.verificar(SECRETO, texto(PASO), AHORA, -1)).hasValue(PASO);
        assertThat(Totp.verificar(SECRETO, texto(PASO - 1), AHORA, -1)).hasValue(PASO - 1);
        assertThat(Totp.verificar(SECRETO, texto(PASO + 1), AHORA, -1)).hasValue(PASO + 1);
    }

    @Test
    void rechazaDosPasosDeDistancia() {
        assertThat(Totp.verificar(SECRETO, texto(PASO - 2), AHORA, -1)).isEmpty();
        assertThat(Totp.verificar(SECRETO, texto(PASO + 2), AHORA, -1)).isEmpty();
    }

    @Test
    void rechazaPasoYaUsado() {
        assertThat(Totp.verificar(SECRETO, texto(PASO), AHORA, PASO)).isEmpty();
        assertThat(Totp.verificar(SECRETO, texto(PASO - 1), AHORA, PASO)).isEmpty();
        assertThat(Totp.verificar(SECRETO, texto(PASO + 1), AHORA, PASO)).hasValue(PASO + 1);
    }

    @Test
    void rechazaFormatoInvalido() {
        assertThat(Totp.verificar(SECRETO, null, AHORA, -1)).isEmpty();
        assertThat(Totp.verificar(SECRETO, "12345", AHORA, -1)).isEmpty();
        assertThat(Totp.verificar(SECRETO, "12a456", AHORA, -1)).isEmpty();
    }

    @Test
    void cadaSecretoNuevoEsDistintoYDe20Bytes() {
        assertThat(Totp.nuevoSecreto()).hasSize(20).isNotEqualTo(Totp.nuevoSecreto());
    }

    private static String texto(long paso) {
        return String.format("%06d", Totp.codigo(SECRETO, paso));
    }
}
