package com.proyecto.servicios.config;

import feign.Logger;
import feign.RequestInterceptor;
import feign.Retryer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

/**
 * Configuración de los clientes Feign de los servicios de GestoPago ({@code gestopago.service.*}):
 * catálogo de productos y transacciones.
 *
 * <p>NO lleva {@code @Configuration}: al ser referenciada desde {@code @FeignClient}
 * se registra sólo en el contexto hijo de cada cliente y no afecta a los demás.</p>
 *
 * <ul>
 *     <li>Agrega el token Bearer y, si existe, el {@code X-API-Key}; ambos salen del entorno.</li>
 *     <li>Sin reintentos automáticos: reenviar una venta por un timeout puede cobrar dos veces y el
 *     catálogo solo admite 3 consultas al día. La recuperación la decide la capa de servicio.</li>
 *     <li>Sin log de Feign: sus niveles BASIC o superiores escribirían headers y cuerpos (token y
 *     carga cifrada).</li>
 * </ul>
 */
public class GestoPagoServiceClientConfiguration {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String API_KEY_HEADER = "X-API-Key";

    @Bean
    public RequestInterceptor gestoPagoServiceAuthInterceptor(GestoPagoProperties properties) {
        return template -> {
            String token = properties.getService().getToken();
            if (StringUtils.hasText(token)) {
                template.header(HttpHeaders.AUTHORIZATION, withBearerPrefix(token));
            }

            String apiKey = properties.getService().getApiKey();
            if (StringUtils.hasText(apiKey)) {
                template.header(API_KEY_HEADER, apiKey);
            }
        };
    }

    @Bean
    public Retryer gestoPagoSinReintentos() {
        return Retryer.NEVER_RETRY;
    }

    @Bean
    public Logger.Level gestoPagoSinLogDeFeign() {
        return Logger.Level.NONE;
    }

    static String withBearerPrefix(String token) {
        String value = token.trim();
        return value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                ? value
                : BEARER_PREFIX + value;
    }
}
