package com.proyecto.servicios.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Propiedades de integración con GestoPago / PuntoRed.
 *
 * <p>Se mantienen los prefijos ya usados por el proyecto: {@code gestopago.auth.*}
 * para autenticación, {@code gestopago.service.*} para los servicios de negocio (URL, token Bearer,
 * API key) y {@code gestopago.transaccion.*} para las ventas (sendTx/confirmTx).</p>
 *
 * <p>Los secretos (token, API key, llave y vector de cifrado) solo llegan por variables de entorno y
 * {@link #toString()} no se sobrescribe en ninguna clase para no imprimirlos por accidente.</p>
 */
@Component
@ConfigurationProperties(prefix = "gestopago")
public class GestoPagoProperties {

    private final Service service = new Service();
    private final Transaccion transaccion = new Transaccion();

    public Service getService() {
        return service;
    }

    public Transaccion getTransaccion() {
        return transaccion;
    }

    public static class Service {
        private String url;
        private String token;
        private String apiKey;
        private int connectTimeoutMs = 5000;
        private int readTimeoutMs = 10000;

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public int getConnectTimeoutMs() {
            return connectTimeoutMs;
        }

        public void setConnectTimeoutMs(int connectTimeoutMs) {
            this.connectTimeoutMs = connectTimeoutMs;
        }

        public int getReadTimeoutMs() {
            return readTimeoutMs;
        }

        public void setReadTimeoutMs(int readTimeoutMs) {
            this.readTimeoutMs = readTimeoutMs;
        }
    }

    /** Parámetros de las ventas: la carga JSON se cifra con AES-256-CBC antes de enviarse. */
    public static class Transaccion {
        /** Unidad comercial o sucursal que se reporta al proveedor (3 a 25 caracteres). */
        private String unidad = "ONBOARDING";
        /** Llave AES-256 en Base64 (32 bytes) entregada por el proveedor. */
        private String claveCifrado;
        /** Vector de inicialización en Base64 (16 bytes) entregado por el proveedor. */
        private String vectorCifrado;

        public String getUnidad() {
            return unidad;
        }

        public void setUnidad(String unidad) {
            this.unidad = unidad;
        }

        public String getClaveCifrado() {
            return claveCifrado;
        }

        public void setClaveCifrado(String claveCifrado) {
            this.claveCifrado = claveCifrado;
        }

        public String getVectorCifrado() {
            return vectorCifrado;
        }

        public void setVectorCifrado(String vectorCifrado) {
            this.vectorCifrado = vectorCifrado;
        }
    }
}
