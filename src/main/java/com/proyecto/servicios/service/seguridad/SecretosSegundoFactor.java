package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.SegundoFactorProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Llaves del segundo factor, derivadas de una sola clave maestra ({@code SEGUNDO_FACTOR_CLAVE}) con
 * HMAC-SHA256 y un propósito distinto para cada uso. Los códigos nunca se guardan: solo su HMAC.
 */
@Slf4j
@Component
public class SecretosSegundoFactor {

    static final int BYTES_CLAVE = 32;
    private static final String HMAC = "HmacSHA256";

    private final SecretKeySpec llaveCodigos;

    public SecretosSegundoFactor(SegundoFactorProperties propiedades) {
        this.llaveCodigos = new SecretKeySpec(derivar(claveMaestra(propiedades.clave()), "hmac-codigos"), HMAC);
    }

    /** HMAC-SHA256 de {@code datos} en Base64 (44 caracteres). */
    public String hmac(String datos) {
        return Base64.getEncoder().encodeToString(calcular(llaveCodigos, datos.getBytes(StandardCharsets.UTF_8)));
    }

    static byte[] derivar(byte[] claveMaestra, String proposito) {
        return calcular(new SecretKeySpec(claveMaestra, HMAC), proposito.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] calcular(SecretKeySpec llave, byte[] datos) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(llave);
            return mac.doFinal(datos);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 no está disponible", e);
        }
    }

    private static byte[] claveMaestra(String clave) {
        if (!StringUtils.hasText(clave)) {
            log.warn("SEGUNDO_FACTOR_CLAVE no está configurada: se usa una clave aleatoria y los códigos y "
                    + "secretos del segundo factor dejarán de servir al reiniciar. Configúrala en producción");
            byte[] aleatoria = new byte[BYTES_CLAVE];
            new SecureRandom().nextBytes(aleatoria);
            return aleatoria;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(clave.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("SEGUNDO_FACTOR_CLAVE debe estar en Base64", e);
        }
        if (bytes.length < BYTES_CLAVE) {
            throw new IllegalStateException("SEGUNDO_FACTOR_CLAVE debe tener al menos " + BYTES_CLAVE + " bytes");
        }
        return bytes;
    }
}
