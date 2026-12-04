package com.proyecto.servicios.client;

import com.proyecto.servicios.config.GestoPagoProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Optional;

/**
 * Cifra la carga JSON de las ventas como lo exige GestoPago: AES-256 en modo CBC con relleno PKCS#5
 * y el resultado en Base64. La llave y el vector los entrega el proveedor y llegan solo por entorno;
 * nunca se registran ni forman parte de un mensaje de error.
 *
 * <p>El vector fijo es una decisión del proveedor (todas las cargas usan el mismo IV), por eso la
 * confidencialidad descansa además en HTTPS. Aquí solo se garantiza que la llave sea de 256 bits.</p>
 */
@Component
public class CifradorGestoPago {

    private static final String TRANSFORMACION = "AES/CBC/PKCS5Padding";
    private static final int BYTES_LLAVE = 32;
    private static final int BYTES_VECTOR = 16;

    private final GestoPagoProperties properties;

    public CifradorGestoPago(GestoPagoProperties properties) {
        this.properties = properties;
    }

    /** {@code true} si la llave (32 bytes) y el vector (16 bytes) están configurados y son válidos. */
    public boolean configurado() {
        return llaves().isPresent();
    }

    public String cifrar(String textoPlano) {
        return Base64.getEncoder().encodeToString(
                ejecutar(Cipher.ENCRYPT_MODE, textoPlano.getBytes(StandardCharsets.UTF_8)));
    }

    /** Operación inversa; la usan las pruebas y las aclaraciones con el proveedor. */
    public String descifrar(String textoCifrado) {
        return new String(ejecutar(Cipher.DECRYPT_MODE, Base64.getDecoder().decode(textoCifrado)), StandardCharsets.UTF_8);
    }

    /*
     * S5542: AES/CBC/PKCS5Padding es el algoritmo que exige el contrato de GestoPago; otro modo o
     * relleno haría que el proveedor no pudiera descifrar la venta. La confidencialidad e integridad
     * del transporte las garantiza HTTPS.
     */
    @SuppressWarnings("java:S5542")
    private byte[] ejecutar(int modo, byte[] entrada) {
        Llaves llaves = llaves().orElseThrow(() ->
                new IllegalStateException("La llave o el vector de cifrado de GestoPago no están configurados"));
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMACION);
            cipher.init(modo, llaves.llave(), llaves.vector());
            return cipher.doFinal(entrada);
        } catch (GeneralSecurityException e) {
            // El mensaje del proveedor de criptografía no incluye la llave; aun así solo se expone el tipo.
            throw new IllegalStateException("No fue posible cifrar la solicitud para GestoPago ("
                    + e.getClass().getSimpleName() + ")", e);
        }
    }

    /*
     * S3329: el vector de inicialización fijo lo entrega el proveedor y lo usa para descifrar; generar
     * uno aleatorio por mensaje rompería la integración (ver la documentación de la clase).
     */
    @SuppressWarnings("java:S3329")
    private Optional<Llaves> llaves() {
        byte[] llave = decodificar(properties.getTransaccion().getClaveCifrado());
        byte[] vector = decodificar(properties.getTransaccion().getVectorCifrado());
        if (llave == null || vector == null || llave.length != BYTES_LLAVE || vector.length != BYTES_VECTOR) {
            return Optional.empty();
        }
        return Optional.of(new Llaves(new SecretKeySpec(llave, "AES"), new IvParameterSpec(vector)));
    }

    private static byte[] decodificar(String base64) {
        if (!StringUtils.hasText(base64)) {
            return null;
        }
        try {
            return Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private record Llaves(SecretKeySpec llave, IvParameterSpec vector) {
    }
}
