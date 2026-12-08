package com.proyecto.servicios.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Segundo factor de autenticación ({@code seguridad.segundo-factor.*}).
 *
 * @param clave                          clave maestra en Base64 (32 bytes) de la que se derivan la
 *                                       llave de los HMAC de códigos y la de cifrado de secretos TOTP;
 *                                       vacía = aleatoria al arrancar (solo desarrollo)
 * @param vigenciaDesafio                tiempo para completar el segundo paso después de la contraseña
 * @param maxIntentos                    códigos incorrectos que bloquean el desafío
 * @param vigenciaCodigoCorreo           vigencia de cada código enviado por correo
 * @param esperaReenvio                  tiempo mínimo entre dos envíos de código al mismo usuario
 * @param maxEnviosPorHora               envíos de código por usuario en una hora
 * @param vigenciaConfirmacionReemplazo  tiempo para confirmar el cierre de la sesión activa
 * @param emisorTotp                     nombre que muestra la app autenticadora
 * @param codigosRecuperacion            códigos de recuperación que se generan
 */
@Validated
@ConfigurationProperties(prefix = "seguridad.segundo-factor")
public record SegundoFactorProperties(
        @DefaultValue("") String clave,
        @NotNull @DefaultValue("5m") Duration vigenciaDesafio,
        @Min(1) @DefaultValue("5") int maxIntentos,
        @NotNull @DefaultValue("5m") Duration vigenciaCodigoCorreo,
        @NotNull @DefaultValue("60s") Duration esperaReenvio,
        @Min(1) @DefaultValue("5") int maxEnviosPorHora,
        @NotNull @DefaultValue("2m") Duration vigenciaConfirmacionReemplazo,
        @NotBlank @DefaultValue("Ventanilla") String emisorTotp,
        @Min(1) @DefaultValue("10") int codigosRecuperacion) {

    @Override
    public String toString() {
        return "SegundoFactorProperties[clave=***, vigenciaDesafio=" + vigenciaDesafio + ", maxIntentos=" + maxIntentos
                + ", vigenciaCodigoCorreo=" + vigenciaCodigoCorreo + ", esperaReenvio=" + esperaReenvio
                + ", maxEnviosPorHora=" + maxEnviosPorHora + ", vigenciaConfirmacionReemplazo="
                + vigenciaConfirmacionReemplazo + ", emisorTotp=" + emisorTotp + ", codigosRecuperacion="
                + codigosRecuperacion + "]";
    }
}
