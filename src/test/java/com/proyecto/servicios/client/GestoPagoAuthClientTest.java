package com.proyecto.servicios.client;

import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.http.HttpMessageConverters;
import org.springframework.cloud.openfeign.support.SpringEncoder;
import org.springframework.cloud.openfeign.support.SpringMvcContract;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica el contrato HTTP de {@link GestoPagoAuthClient} con el mismo contrato y codificador de Spring
 * Cloud OpenFeign: las credenciales van en el cuerpo como formulario y nunca en la URL.
 */
class GestoPagoAuthClientTest {

    private HttpServer servidor;
    private final AtomicReference<String> query = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/sistema/app/jwt-gp/authenticate/", intercambio -> {
            query.set(intercambio.getRequestURI().getRawQuery());
            contentType.set(intercambio.getRequestHeaders().getFirst("Content-Type"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            intercambio.sendResponseHeaders(200, -1);
            intercambio.close();
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @Test
    void enviaLasCredencialesComoFormularioEnElCuerpo() {
        GestoPagoAuthClient cliente = Feign.builder()
                .contract(new SpringMvcContract())
                .encoder(new SpringEncoder(HttpMessageConverters::new))
                .decoder((respuesta, tipo) -> new GestoPagoAuthResponse())
                .target(GestoPagoAuthClient.class, "http://127.0.0.1:" + servidor.getAddress().getPort());

        cliente.authenticate(Map.of("idDistribuidor", 7, "codigoDispositivo", "DISP-1", "password", "P@ss w0rd"));

        assertThat(query.get()).as("nada de credenciales en la URL").isNull();
        assertThat(contentType.get()).startsWith("application/x-www-form-urlencoded");
        assertThat(URLDecoder.decode(cuerpo.get(), StandardCharsets.UTF_8).split("&"))
                .containsExactlyInAnyOrder("idDistribuidor=7", "codigoDispositivo=DISP-1", "password=P@ss w0rd");
    }
}
