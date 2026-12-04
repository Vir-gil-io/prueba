package com.proyecto.servicios.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties({OnboardingProperties.class, SeguridadProperties.class, PagosProperties.class,
        CorreoProperties.class, SesionProperties.class,
        SegundoFactorProperties.class, AbonosProperties.class,
        CatalogoProperties.class})
public class OnboardingConfig {

    /** Reloj inyectable: las pruebas fijan la fecha sin depender del reloj del sistema. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
