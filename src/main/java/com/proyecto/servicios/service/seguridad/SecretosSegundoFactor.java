package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.SegundoFactorProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Llaves del segundo factor, derivadas de una sola clave maestra ({@code SEGUNDO_FACTOR_CLAVE}) con
 * HMAC-SHA256 y un propósito distinto para cada uso. Los códigos nunca se guardan: solo su HMAC. Los
 * secretos TOTP se guardan cifrados con AES-256-GCM (IV aleatorio de 12 bytes por cifrado).
 */
@Slf4j
@Component
public class SecretosSegundoFactor {

    static final int BYTES_CLAVE = 32;
    private static final String HMAC = "HmacSHA256";
    private static final String CIFRADO = "AES/GCM/NoPadding";
    private static final int BYTES_IV = 12;
    private static final int BITS_ETIQUETA = 128;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final SecretKeySpec llaveCodigos;
    private final SecretKeySpec llaveCifrado;

    public SecretosSegundoFactor(SegundoFactorProperties propiedades) {
        byte[] maestra = claveMaestra(propiedades.clave());
        this.llaveCodigos = new SecretKeySpec(derivar(maestra, "hmac-codigos"), HMAC);
        this.llaveCifrado = new SecretKeySpec(derivar(maestra, "cifrado-totp"), "AES");
    }

    /** Cifra con AES-256-GCM; devuelve Base64 de IV‖cifrado (el cifrado incluye la etiqueta). */
    public String cifrar(byte[] datos) {
        byte[] iv = new byte[BYTES_IV];
        ALEATORIO.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(CIFRADO);
            cipher.init(Cipher.ENCRYPT_MODE, llaveCifrado, new GCMParameterSpec(BITS_ETIQUETA, iv));
            byte[] cifrado = cipher.doFinal(datos);
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar el secreto", e);
        }
    }

    /**
     * @throws IllegalStateException si el dato se alteró o se cifró con otra clave
     */
    public byte[] descifrar(String guardado) {
        try {
            byte[] todo = Base64.getDecoder().decode(guardado);
            Cipher cipher = Cipher.getInstance(CIFRADO);
            cipher.init(Cipher.DECRYPT_MODE, llaveCifrado,
                    new GCMParameterSpec(BITS_ETIQUETA, Arrays.copyOfRange(todo, 0, BYTES_IV)));
            return cipher.doFinal(todo, BYTES_IV, todo.length - BYTES_IV);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No se pudo descifrar el secreto; ¿cambió SEGUNDO_FACTOR_CLAVE?", e);
        }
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
            ALEATORIO.nextBytes(aleatoria);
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
