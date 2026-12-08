package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.enums.ProveedorCorreo;

import java.nio.file.Path;
import java.time.Duration;

/** Propiedades de correo para pruebas unitarias, sin contexto Spring. */
public final class CorreoPropertiesPrueba {

    static final String REMITENTE = "no-responder@ventanilla.test";
    static final String URL_BREVO = "https://api.brevo.com/v3/smtp/email";

    private CorreoPropertiesPrueba() {
    }

    public static CorreoProperties conLlave(String apiKey) {
        return new CorreoProperties(ProveedorCorreo.BREVO, REMITENTE, "Ventanilla", "http://localhost:3000",
                new CorreoProperties.Brevo(apiKey, URL_BREVO, Duration.ofSeconds(10)),
                new CorreoProperties.Archivo(Path.of("build/buzon-correo.jsonl")),
                new CorreoProperties.Bandeja(true, 6));
    }

    static CorreoProperties conBuzon(Path ruta) {
        return new CorreoProperties(ProveedorCorreo.ARCHIVO, REMITENTE, "Ventanilla", "http://localhost:3000",
                new CorreoProperties.Brevo("", URL_BREVO, Duration.ofSeconds(10)),
                new CorreoProperties.Archivo(ruta),
                new CorreoProperties.Bandeja(true, 6));
    }
}
