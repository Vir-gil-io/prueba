package com.proyecto.servicios.config;

import com.proyecto.servicios.enums.ProveedorCorreo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Parámetros del envío de correo ({@code correo.*}). La llave de Brevo viene del entorno
 * ({@code BREVO_API_KEY}) y nunca se escribe en el código ni en los logs.
 *
 * @param proveedor       cómo se envían los correos
 * @param remitente       correo verificado en Brevo que aparece como remitente
 * @param nombreRemitente nombre que ve el destinatario
 * @param urlWeb          dirección del front, para los enlaces de los correos
 */
@Validated
@ConfigurationProperties(prefix = "correo")
public record CorreoProperties(
        @NotNull @DefaultValue("BREVO") ProveedorCorreo proveedor,
        @DefaultValue("") String remitente,
        @NotBlank @DefaultValue("Ventanilla") String nombreRemitente,
        @NotBlank @DefaultValue("http://localhost:3000") String urlWeb,
        @Valid @NotNull @DefaultValue Brevo brevo,
        @Valid @NotNull @DefaultValue Archivo archivo,
        @Valid @NotNull @DefaultValue Bandeja bandeja) {

    /**
     * @param apiKey  llave de la API de Brevo; vacía = el correo no está disponible (503)
     * @param url     endpoint de envío transaccional
     * @param timeout tiempo máximo de lectura de la respuesta; sumado a los 3 s de conexión debe quedar
     *                por debajo de 10 s
     */
    public record Brevo(
            @DefaultValue("") String apiKey,
            @NotBlank @DefaultValue("https://api.brevo.com/v3/smtp/email") String url,
            @NotNull @DefaultValue("6s") Duration timeout) {

        @Override
        public String toString() {
            return "Brevo[apiKey=" + (apiKey == null || apiKey.isBlank() ? "<vacía>" : "****")
                    + ", url=" + url + ", timeout=" + timeout + "]";
        }
    }

    /** @param ruta archivo JSON Lines donde se escriben los correos (solo pruebas y local). */
    public record Archivo(@NotNull @DefaultValue("build/buzon-correo.jsonl") Path ruta) {
    }

    /**
     * @param habilitada  si el envío programado de la bandeja de salida está activo
     * @param maxIntentos intentos antes de marcar un correo como FALLIDA
     */
    public record Bandeja(
            @DefaultValue("true") boolean habilitada,
            @Min(1) @DefaultValue("6") int maxIntentos) {
    }
}
