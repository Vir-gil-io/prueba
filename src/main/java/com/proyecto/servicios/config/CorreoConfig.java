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

    /**
     * Con la lectura por omisión ({@code correo.brevo.timeout}, 6 s) un proveedor que no contesta se
     * abandona en 9 s como máximo: el código por correo responde 503 antes de 10 s.
     */
    private static final Duration TIMEOUT_CONEXION = Duration.ofSeconds(3);

    @Bean
    public NotificadorCorreo notificadorCorreo(CorreoProperties propiedades, ObjectMapper json, Clock clock) {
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
                // RestClient propio con la fábrica del JDK: el RestClient.Builder de Boot elegiría Apache
                // HttpClient 5, cuya versión en el classpath (la que trae Feign) no es compatible.
                yield new NotificadorBrevo(RestClient.builder().requestFactory(fabrica).build(), propiedades);
            }
        };
    }
}
