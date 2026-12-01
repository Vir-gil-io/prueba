package com.proyecto.servicios.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Propiedades de integración con GestoPago / PuntoRed.
 *
 * <p>Se mantienen los prefijos ya usados por el proyecto: {@code gestopago.auth.*}
 * para autenticación y {@code gestopago.service.*} para los servicios de negocio.</p>
 */
@Component
@ConfigurationProperties(prefix = "gestopago")
public class GestoPagoProperties {

    private final Service service = new Service();

    public Service getService() {
        return service;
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
}
