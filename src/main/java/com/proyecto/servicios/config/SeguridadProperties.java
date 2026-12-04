package com.proyecto.servicios.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Parámetros de seguridad ({@code seguridad.*}). El secreto del JWT viene del entorno
 * ({@code JWT_SECRET}); nunca se escribe en el código ni en los properties.
 */
@Validated
@ConfigurationProperties(prefix = "seguridad")
public record SeguridadProperties(
        @Valid @NotNull @DefaultValue Jwt jwt,
        @Valid @NotNull @DefaultValue Login login,
        @Valid @NotNull @DefaultValue Cors cors,
        @Min(4) @Max(16) @DefaultValue("10") int bcryptCosto,
        @NotNull @DefaultValue EjecutivoInicial ejecutivoInicial) {

    /**
     * @param secreto    clave HMAC de al menos 32 bytes; si está vacía se genera una aleatoria
     *                   al arrancar (solo para desarrollo: los tokens no sobreviven un reinicio)
     * @param expiracion vigencia de cada token
     * @param emisor     valor del claim {@code iss}, verificado al validar el token
     */
    public record Jwt(
            @DefaultValue("") String secreto,
            @NotNull @DefaultValue("60m") Duration expiracion,
            @NotBlank @DefaultValue("servicios-proyecto") String emisor) {
    }

    /**
     * @param maxIntentos intentos fallidos permitidos por correo antes de bloquear
     * @param bloqueo     tiempo de bloqueo y ventana en la que se cuentan los intentos
     */
    public record Login(
            @Min(1) @DefaultValue("5") int maxIntentos,
            @NotNull @DefaultValue("15m") Duration bloqueo) {
    }

    /** @param origenesPermitidos orígenes que pueden llamar a la API desde un navegador; vacío = ninguno */
    public record Cors(@NotNull @DefaultValue List<String> origenesPermitidos) {
    }

    /**
     * Primer usuario EJECUTIVO, que se crea al arrancar si todavía no existe ninguno
     * ({@code EJECUTIVO_INICIAL_CORREO} y {@code EJECUTIVO_INICIAL_PASSWORD}). Si ya hay un ejecutivo
     * no se modifica, así que la contraseña del entorno no sobrescribe la vigente.
     */
    public record EjecutivoInicial(@DefaultValue("") String correo, @DefaultValue("") String password) {

        /** Sin la contraseña: evita que termine en un log por accidente. */
        @Override
        public String toString() {
            return "EjecutivoInicial[correo=" + correo + ", password=***]";
        }
    }
}
