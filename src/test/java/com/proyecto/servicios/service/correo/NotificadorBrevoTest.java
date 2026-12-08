package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class NotificadorBrevoTest {

    private static final MensajeCorreo MENSAJE =
            new MensajeCorreo("ana@correo.test", "Asunto de prueba", "<p>Hola</p>", "Hola");

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();

    @Test
    void enviaElMensajeConLaLlaveYDevuelveElIdDelProveedor() {
        servidor.expect(requestTo(CorreoPropertiesPrueba.URL_BREVO))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "llave-de-prueba"))
                .andExpect(jsonPath("$.sender.email").value(CorreoPropertiesPrueba.REMITENTE))
                .andExpect(jsonPath("$.sender.name").value("Ventanilla"))
                .andExpect(jsonPath("$.to[0].email").value("ana@correo.test"))
                .andExpect(jsonPath("$.subject").value("Asunto de prueba"))
                .andExpect(jsonPath("$.htmlContent").value("<p>Hola</p>"))
                .andExpect(jsonPath("$.textContent").value("Hola"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"messageId\":\"<abc@smtp>\",\"otroCampo\":1}"));

        String id = new NotificadorBrevo(builder.build(), CorreoPropertiesPrueba.conLlave("llave-de-prueba"))
                .enviar(MENSAJE);

        assertThat(id).isEqualTo("<abc@smtp>");
        servidor.verify();
    }

    @Test
    void errorDelProveedorLanzaCorreoNoDisponible() {
        servidor.expect(requestTo(CorreoPropertiesPrueba.URL_BREVO)).andRespond(withServerError());
        NotificadorBrevo notificador =
                new NotificadorBrevo(builder.build(), CorreoPropertiesPrueba.conLlave("llave-de-prueba"));

        assertThatThrownBy(() -> notificador.enviar(MENSAJE))
                .isInstanceOf(CorreoNoDisponibleException.class)
                .extracting("tipo").isEqualTo("CORREO_NO_DISPONIBLE");
    }

    @Test
    void sinLlaveNoLlamaAlProveedor() {
        NotificadorBrevo notificador = new NotificadorBrevo(builder.build(), CorreoPropertiesPrueba.conLlave(""));

        assertThatThrownBy(() -> notificador.enviar(MENSAJE)).isInstanceOf(CorreoNoDisponibleException.class);
        servidor.verify();
    }
}
