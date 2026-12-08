package com.proyecto.servicios.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Vigencia de las sesiones ({@code seguridad.sesion.*}).
 *
 * @param inactividad        tiempo sin uso tras el cual la sesión expira
 * @param duracionMaxima     duración máxima de una sesión aunque se use sin parar
 * @param intervaloUltimoUso frecuencia máxima con la que se escribe {@code ultimo_uso}, para no
 *                           actualizar la fila en cada petición
 */
@Validated
@ConfigurationProperties(prefix = "seguridad.sesion")
public record SesionProperties(
        @NotNull @DefaultValue("15m") Duration inactividad,
        @NotNull @DefaultValue("8h") Duration duracionMaxima,
        @NotNull @DefaultValue("1m") Duration intervaloUltimoUso) {
}
