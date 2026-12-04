package com.proyecto.servicios.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Catálogo para el front ({@code gestopago.catalogo.*}).
 *
 * @param urlLogos      plantilla HTTPS del logo de cada servicio; {@code {idServicio}} se reemplaza por el id
 * @param vigenciaCache tiempo que se reutiliza en memoria el catálogo leído de MongoDB
 */
@Validated
@ConfigurationProperties(prefix = "gestopago.catalogo")
public record CatalogoProperties(
        @NotNull
        @Pattern(regexp = "^https://[^{}\\s]*\\{idServicio\\}[^{}\\s]*$",
                message = "debe ser una URL https sin espacios y con un solo marcador {idServicio}")
        @DefaultValue("https://gestopago.portalventas.net/sistema/images/gestopago/servicios/{idServicio}.png")
        String urlLogos,
        @NotNull @DefaultValue("10m") Duration vigenciaCache) {
}
