package com.proyecto.servicios.service.correo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Revisa la bandeja de salida cada {@code correo.bandeja.intervalo-ms}. Las pruebas lo apagan con
 * {@code correo.bandeja.habilitada=false} y llaman a {@link EnvioBandejaCorreo#procesar()} a mano.
 */
@Component
@ConditionalOnProperty(name = "correo.bandeja.habilitada", havingValue = "true", matchIfMissing = true)
public class EnvioBandejaProgramado {

    private final EnvioBandejaCorreo envio;

    public EnvioBandejaProgramado(EnvioBandejaCorreo envio) {
        this.envio = envio;
    }

    @Scheduled(fixedDelayString = "${correo.bandeja.intervalo-ms:30000}",
            initialDelayString = "${correo.bandeja.intervalo-ms:30000}")
    public void enviarPendientes() {
        envio.procesar();
    }
}
