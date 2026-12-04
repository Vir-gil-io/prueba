package com.proyecto.servicios.soporte;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Sustituye el proveedor de correo por {@link BuzonCorreoPrueba} en las pruebas de integración. */
@TestConfiguration
public class CorreoPruebaConfig {

    @Bean
    @Primary
    public BuzonCorreoPrueba buzonCorreoPrueba() {
        return new BuzonCorreoPrueba();
    }
}
