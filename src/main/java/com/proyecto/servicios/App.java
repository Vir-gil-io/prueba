package com.proyecto.servicios;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.info.BuildProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

// Sin usuario en memoria por defecto: la autenticación es propia (POST /auth/login + JWT).
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
@EnableFeignClients
@Slf4j
public class App implements CommandLineRunner {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /** Lo genera la tarea {@code bootBuildInfo}; puede faltar al ejecutar desde un IDE. */
    private final ObjectProvider<BuildProperties> buildProperties;

    public App(ObjectProvider<BuildProperties> buildProperties) {
        this.buildProperties = buildProperties;
    }

    public static void main(String[] args) {
        // HttpURLConnection (cliente HTTP de Feign) reenvía en silencio un POST si una conexión reutilizada
        // se cierra sin respuesta. En una venta eso podría duplicar el cobro: se desactiva antes de usarla.
        System.setProperty("sun.net.http.retryPost", "false");
        SpringApplication.run(App.class, args);
    }

    /** Registra al arrancar qué versión del artefacto se está ejecutando. */
    @Override
    public void run(String... args) {
        buildProperties.ifAvailable(info -> log.info("Artefacto {}:{} versión {} compilado el {}",
                info.getGroup(), info.getArtifact(), info.getVersion(), FORMATO_FECHA.format(info.getTime())));
    }
}
