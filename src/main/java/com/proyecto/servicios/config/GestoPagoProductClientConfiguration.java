package com.proyecto.servicios.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

/**
 * Configuración exclusiva del cliente Feign de productos.
 *
 * <p>NO lleva {@code @Configuration}: al ser referenciada desde {@code @FeignClient}
 * se registra sólo en el contexto hijo de ese cliente y no afecta a los demás.</p>
 */
public class GestoPagoProductClientConfiguration {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String API_KEY_HEADER = "X-API-Key";

    @Bean
    public RequestInterceptor gestoPagoProductAuthInterceptor(GestoPagoProperties properties) {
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

    static String withBearerPrefix(String token) {
        String value = token.trim();
        return value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                ? value
                : BEARER_PREFIX + value;
    }
}
