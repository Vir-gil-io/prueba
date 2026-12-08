package com.proyecto.servicios.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorreoConfigTest {

    /** El código de verificación debe fallar con 503 en menos de 10 s aunque Brevo no conteste. */
    private static final Duration PRESUPUESTO = Duration.ofSeconds(8);

    @Test
    void brevoQueNoContestaSeAbandonaDentroDelPresupuestoConLosValoresPorOmision() throws Exception {
        ExecutorService hilos = Executors.newCachedThreadPool();
        HttpServer brevoLento = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        brevoLento.createContext("/v3/smtp/email", intercambio -> {
            try {
                Thread.sleep(20_000);
                intercambio.sendResponseHeaders(201, -1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                intercambio.close();
            }
        });
        brevoLento.setExecutor(hilos);
        brevoLento.start();
        try {
            NotificadorCorreo notificador = new CorreoConfig().notificadorCorreo(
                    propiedadesPorOmision("http://127.0.0.1:" + brevoLento.getAddress().getPort() + "/v3/smtp/email"),
                    new ObjectMapper(), Clock.systemUTC());
            MensajeCorreo mensaje = new MensajeCorreo("cliente@ejemplo.test", "Código", "<p>123456</p>", "123456");

            long inicio = System.nanoTime();
            assertThatThrownBy(() -> notificador.enviar(mensaje)).isInstanceOf(CorreoNoDisponibleException.class);

            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(PRESUPUESTO);
        } finally {
            brevoLento.stop(0);
            hilos.shutdownNow();
        }
    }

    /** Solo se fijan la llave, el remitente y la URL; los tiempos de espera son los de omisión. */
    private static CorreoProperties propiedadesPorOmision(String url) {
        return new Binder(new MapConfigurationPropertySource(Map.of(
                "correo.remitente", "remitente@ejemplo.test",
                "correo.brevo.api-key", "llave-de-prueba",
                "correo.brevo.url", url)))
                .bind("correo", CorreoProperties.class)
                .get();
    }
}
