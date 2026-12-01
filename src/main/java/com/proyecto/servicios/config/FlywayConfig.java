package com.proyecto.servicios.config;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Configuration
public class FlywayConfig {

    /** Migraciones exclusivas de un motor, p. ej. índices parciales de PostgreSQL. */
    private static final String VENDOR_LOCATION = "classpath:db/vendor/";

    @Value("${spring.flyway.locations:classpath:db/migration}")
    private String[] locations;

    @Value("${spring.flyway.table:flyway_schema_history}")
    private String historyTable;

    @Value("${spring.flyway.schemas:}")
    private String schema;

    @Bean(name = "flyway")
    public Flyway flyway(@Qualifier("sfDatasource") DataSource dataSource) {
        log.info("Iniciando migraciones Flyway{}", StringUtils.hasText(schema) ? " en schema '" + schema + "'" : "");
        FluentConfiguration configuration = Flyway.configure()
                .dataSource(dataSource)
                .locations(resolverLocations(dataSource))
                .table(historyTable)
                .baselineOnMigrate(true)
                .baselineVersion("0");
        if (StringUtils.hasText(schema)) {
            configuration.schemas(schema);
        }
        Flyway flyway = configuration.load();
        flyway.migrate();
        return flyway;
    }

    /** Agrega a las ubicaciones comunes la carpeta del motor detectado (postgresql, h2). */
    private String[] resolverLocations(DataSource dataSource) {
        List<String> resultado = new ArrayList<>(List.of(locations));
        String vendor = detectarVendor(dataSource);
        if (vendor != null) {
            resultado.add(VENDOR_LOCATION + vendor);
        }
        log.info("Ubicaciones de migración: {}", resultado);
        return resultado.toArray(String[]::new);
    }

    private String detectarVendor(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            String producto = connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT);
            if (producto.contains("postgresql")) {
                return "postgresql";
            }
            if (producto.contains("h2")) {
                return "h2";
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("No fue posible identificar el motor de base de datos", e);
        }
    }
}
