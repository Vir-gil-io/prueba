package com.proyecto.servicios.service.correo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

/**
 * Envía correos con la API HTTP transaccional de Brevo. Render bloquea los puertos SMTP, por eso no
 * se usa JavaMail. La llave nunca se registra en el log; de cada falla solo se registra el estado HTTP.
 */
@Slf4j
public class NotificadorBrevo implements NotificadorCorreo {

    private final RestClient cliente;
    private final CorreoProperties propiedades;

    public NotificadorBrevo(RestClient cliente, CorreoProperties propiedades) {
        this.cliente = cliente;
        this.propiedades = propiedades;
    }

    @Override
    public String enviar(MensajeCorreo mensaje) {
        String apiKey = propiedades.brevo().apiKey();
        if (apiKey == null || apiKey.isBlank() || propiedades.remitente().isBlank()) {
            log.warn("Correo no enviado: falta configurar BREVO_API_KEY o CORREO_REMITENTE");
            throw new CorreoNoDisponibleException();
        }
        SolicitudBrevo solicitud = new SolicitudBrevo(
                new Contacto(propiedades.nombreRemitente(), propiedades.remitente()),
                List.of(new Contacto(null, mensaje.destinatario())),
                mensaje.asunto(), mensaje.html(), mensaje.texto());
        try {
            RespuestaBrevo respuesta = cliente.post()
                    .uri(propiedades.brevo().url())
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(solicitud)
                    .retrieve()
                    .body(RespuestaBrevo.class);
            return respuesta == null ? null : respuesta.messageId();
        } catch (RestClientResponseException e) {
            log.error("Brevo rechazó el envío del correo: HTTP {}", e.getStatusCode().value());
            throw new CorreoNoDisponibleException();
        } catch (RestClientException e) {
            log.error("No fue posible comunicarse con Brevo: {}", e.getClass().getSimpleName());
            throw new CorreoNoDisponibleException();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Contacto(String name, String email) {
    }

    private record SolicitudBrevo(Contacto sender, List<Contacto> to, String subject,
                                  String htmlContent, String textContent) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RespuestaBrevo(String messageId) {
    }
}
