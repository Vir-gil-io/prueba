package com.proyecto.servicios.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.service.correo.NotificadorBrevo;
import com.proyecto.servicios.service.correo.NotificadorBuzonArchivo;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;

/** Elige cómo se envían los correos según {@code correo.proveedor}. */
@Slf4j
@Configuration
public class CorreoConfig {

    private static final Duration TIMEOUT_CONEXION = Duration.ofSeconds(5);

    @Bean
    public NotificadorCorreo notificadorCorreo(CorreoProperties propiedades, RestClient.Builder restClient,
                                               ObjectMapper json, Clock clock) {
        return switch (propiedades.proveedor()) {
            case ARCHIVO -> {
                log.warn("Los correos se escriben en el archivo {}: no usar en producción",
                        propiedades.archivo().ruta().toAbsolutePath());
                yield new NotificadorBuzonArchivo(propiedades, json, clock);
            }
            case BREVO -> {
                SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
                fabrica.setConnectTimeout(TIMEOUT_CONEXION);
                fabrica.setReadTimeout(propiedades.brevo().timeout());
                yield new NotificadorBrevo(restClient.requestFactory(fabrica).build(), propiedades);
            }
        };
    }
}
