package com.proyecto.servicios.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Habilita únicamente los repositorios MongoDB del catálogo.
 *
 * <p>El proyecto ya declara {@code @EnableJpaRepositories} con paquetes explícitos; mantener
 * los repositorios Mongo en un paquete propio evita que Spring Data JPA los escanee.</p>
 */
@Configuration
@EnableMongoRepositories(basePackages = "com.proyecto.servicios.repositorys.catalogo")
public class MongoConfig {
}
