package com.proyecto.servicios.service.correo;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Buzón local: escribe cada correo como una línea JSON en un archivo. Solo existe con
 * {@code correo.proveedor=ARCHIVO}, para que las pruebas funcionales lean el código o el comprobante.
 * Nunca se configura en producción.
 */
@Slf4j
public class NotificadorBuzonArchivo implements NotificadorCorreo {

    private final Path ruta;
    private final ObjectMapper json;
    private final Clock clock;

    public NotificadorBuzonArchivo(CorreoProperties propiedades, ObjectMapper json, Clock clock) {
        this.ruta = propiedades.archivo().ruta();
        this.json = json;
        this.clock = clock;
    }

    @Override
    public synchronized String enviar(MensajeCorreo mensaje) {
        String id = "archivo-" + UUID.randomUUID();
        Map<String, String> linea = new LinkedHashMap<>();
        linea.put("id", id);
        linea.put("fecha", OffsetDateTime.now(clock).toString());
        linea.put("destinatario", mensaje.destinatario());
        linea.put("asunto", mensaje.asunto());
        linea.put("texto", mensaje.texto());
        linea.put("html", mensaje.html());
        try {
            Path carpeta = ruta.toAbsolutePath().getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
            Files.writeString(ruta, json.writeValueAsString(linea) + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return id;
        } catch (JsonProcessingException e) {
            log.error("No fue posible serializar el correo para el buzón de archivo");
            throw new CorreoNoDisponibleException();
        } catch (IOException e) {
            log.error("No fue posible escribir en el buzón de archivo: {}", e.getClass().getSimpleName());
            throw new CorreoNoDisponibleException();
        }
    }
}
