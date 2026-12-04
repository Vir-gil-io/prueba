package com.proyecto.servicios.service.correo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificadorBuzonArchivoTest {

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-04T16:42:00Z"), ZoneOffset.UTC);

    @TempDir
    Path carpeta;

    @Test
    void agregaUnaLineaJsonPorMensaje() throws IOException {
        Path ruta = carpeta.resolve("buzon.jsonl");
        NotificadorBuzonArchivo buzon =
                new NotificadorBuzonArchivo(CorreoPropertiesPrueba.conBuzon(ruta), json, reloj);

        String id = buzon.enviar(new MensajeCorreo("ana@correo.test", "Primero", "<p>Uno</p>", "Uno"));
        buzon.enviar(new MensajeCorreo("luis@correo.test", "Segundo", "<p>Dos</p>", "Dos"));

        List<String> lineas = Files.readAllLines(ruta, StandardCharsets.UTF_8);
        assertThat(id).startsWith("archivo-");
        assertThat(lineas).hasSize(2);
        JsonNode primera = json.readTree(lineas.get(0));
        assertThat(primera.get("destinatario").asText()).isEqualTo("ana@correo.test");
        assertThat(primera.get("asunto").asText()).isEqualTo("Primero");
        assertThat(primera.get("texto").asText()).isEqualTo("Uno");
        assertThat(primera.get("fecha").asText()).startsWith("2026-12-04T16:42");
        assertThat(json.readTree(lineas.get(1)).get("destinatario").asText()).isEqualTo("luis@correo.test");
    }

    @Test
    void creaLaCarpetaSiNoExiste() {
        Path ruta = carpeta.resolve("anidada/otra/buzon.jsonl");
        NotificadorBuzonArchivo buzon =
                new NotificadorBuzonArchivo(CorreoPropertiesPrueba.conBuzon(ruta), json, reloj);

        buzon.enviar(new MensajeCorreo("ana@correo.test", "Asunto", "<p>x</p>", "x"));

        assertThat(ruta).exists();
    }
}
