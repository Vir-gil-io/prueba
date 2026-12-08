package com.proyecto.servicios.service.seguridad;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Códigos de app autenticadora según el RFC 6238 (TOTP): HMAC-SHA1, pasos de 30 segundos y 6 dígitos,
 * compatibles con Google Authenticator, Microsoft Authenticator y similares.
 */
public final class Totp {

    public static final int DIGITOS = 6;
    public static final int PERIODO_SEGUNDOS = 30;
    private static final int BYTES_SECRETO = 20;
    private static final int MODULO = 1_000_000;
    private static final Pattern FORMATO = Pattern.compile("^\\d{6}$");
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Totp() {
    }

    /** Secreto nuevo de 160 bits, el tamaño que recomienda el RFC 4226 para HMAC-SHA1. */
    public static byte[] nuevoSecreto() {
        byte[] secreto = new byte[BYTES_SECRETO];
        ALEATORIO.nextBytes(secreto);
        return secreto;
    }

    public static long paso(Instant ahora) {
        return ahora.getEpochSecond() / PERIODO_SEGUNDOS;
    }

    /** Código del paso como número (sin ceros a la izquierda). */
    @SuppressWarnings("java:S4790") // HMAC-SHA1 es el algoritmo que fija el RFC 6238 y usan las apps autenticadoras.
    public static int codigo(byte[] secreto, long paso) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secreto, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(paso).array());
            int desplazamiento = hash[hash.length - 1] & 0x0f;
            int binario = ((hash[desplazamiento] & 0x7f) << 24)
                    | ((hash[desplazamiento + 1] & 0xff) << 16)
                    | ((hash[desplazamiento + 2] & 0xff) << 8)
                    | (hash[desplazamiento + 3] & 0xff);
            return binario % MODULO;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA1 no está disponible", e);
        }
    }

    /**
     * Acepta el código del paso actual, el anterior o el siguiente (tolerancia de reloj del teléfono),
     * siempre que sea posterior a {@code ultimoPasoUsado}.
     *
     * @return el paso que coincidió, para guardarlo como usado
     */
    public static OptionalLong verificar(byte[] secreto, String codigo, Instant ahora, long ultimoPasoUsado) {
        if (codigo == null || !FORMATO.matcher(codigo).matches()) {
            return OptionalLong.empty();
        }
        byte[] recibido = codigo.getBytes(StandardCharsets.US_ASCII);
        long actual = paso(ahora);
        for (long candidato = actual - 1; candidato <= actual + 1; candidato++) {
            byte[] esperado = String.format("%06d", codigo(secreto, candidato)).getBytes(StandardCharsets.US_ASCII);
            if (candidato > ultimoPasoUsado && MessageDigest.isEqual(esperado, recibido)) {
                return OptionalLong.of(candidato);
            }
        }
        return OptionalLong.empty();
    }
}
