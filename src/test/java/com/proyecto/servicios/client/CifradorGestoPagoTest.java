package com.proyecto.servicios.client;

import com.proyecto.servicios.config.GestoPagoProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vector de prueba calculado de forma independiente con Node.js ({@code crypto.createCipheriv('aes-256-cbc')},
 * como el ejemplo del proveedor). La llave (bytes 0..31) y el vector (0xA0..0xAF) son de prueba, no del proveedor.
 */
class CifradorGestoPagoTest {

    static final String LLAVE_PRUEBA = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    static final String VECTOR_PRUEBA = "oKGio6SlpqeoqaqrrK2urw==";
    private static final String TEXTO = "{\"idProducto\":205,\"idServicio\":76,\"telefono\":\"1111111111\","
            + "\"horaLocal\":\"20260101120000\",\"referencia\":\"25720381\",\"montoPago\":601.99,"
            + "\"upc\":\"OBTEST000000001\",\"unidad\":\"ONBOARDING\"}";
    private static final String CIFRADO_NODE = "rBgvG85gl34NXTvq+Jz/GbGDHlJudC8rAeirrWXPNmFwYfh6Yp0Uy+kLXgsmXAKf"
            + "YjhidrT+cTp+Wqx1eNt+ONZVNgpFIBNgFBQJq1uuUDoxT0UCtQdGQGf5wJ2GUvNg6cLy5qFfTSarREiECatc2ThAYIpaNO/XuteB"
            + "Nozs65kFMN3QAcmRl+zYwMNFvf8Ubtd8xrgNQLWMelXyPEaI4yqoH3Olym6/C9s71+A1joMnoaAw0mZc3KsrLRZZANbv";

    private GestoPagoProperties properties;
    private CifradorGestoPago cifrador;

    @BeforeEach
    void setUp() {
        properties = new GestoPagoProperties();
        properties.getTransaccion().setClaveCifrado(LLAVE_PRUEBA);
        properties.getTransaccion().setVectorCifrado(VECTOR_PRUEBA);
        cifrador = new CifradorGestoPago(properties);
    }

    @Test
    void cifraIgualQueLaImplementacionDeReferenciaDelProveedor() {
        assertThat(cifrador.configurado()).isTrue();
        assertThat(cifrador.cifrar(TEXTO)).isEqualTo(CIFRADO_NODE);
        assertThat(cifrador.descifrar(CIFRADO_NODE)).isEqualTo(TEXTO);
    }

    @Test
    void conservaAcentosAlCifrarYDescifrar() {
        String texto = "{\"unidad\":\"Sucursal Peñón Álvaro\"}";
        assertThat(cifrador.descifrar(cifrador.cifrar(texto))).isEqualTo(texto);
    }

    @Test
    void sinLlaveOConLongitudIncorrectaNoQuedaConfiguradoYNoCifra() {
        properties.getTransaccion().setClaveCifrado(null);
        assertThat(cifrador.configurado()).isFalse();
        assertThatThrownBy(() -> cifrador.cifrar(TEXTO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining(VECTOR_PRUEBA);

        // AES-128 (16 bytes) no es aceptable: el proveedor exige AES-256.
        properties.getTransaccion().setClaveCifrado("AAECAwQFBgcICQoLDA0ODw==");
        assertThat(cifrador.configurado()).isFalse();

        properties.getTransaccion().setClaveCifrado("esto no es base64!");
        assertThat(cifrador.configurado()).isFalse();
    }
}
