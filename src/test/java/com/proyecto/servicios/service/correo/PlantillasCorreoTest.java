package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.OnboardingProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class PlantillasCorreoTest {

    private final PlantillasCorreo plantillas = new PlantillasCorreo(
            CorreoPropertiesPrueba.conLlave("llave"),
            new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"));

    @Test
    void codigoVerificacionIncluyeCodigoYVigencia() {
        MensajeCorreo mensaje = plantillas.codigoVerificacion("ana@correo.test", "482913", Duration.ofMinutes(5));

        assertThat(mensaje.destinatario()).isEqualTo("ana@correo.test");
        assertThat(mensaje.asunto()).isEqualTo("Tu código de verificación: 482913");
        assertThat(mensaje.texto()).contains("482913").contains("5 minutos");
        assertThat(mensaje.html()).contains("482913").contains("5 minutos");
    }

    @Test
    void escapaHtmlEnLosDatos() {
        MensajeCorreo mensaje = plantillas.codigoVerificacion("<b>@x.com", "482913", Duration.ofMinutes(5));

        assertThat(mensaje.html()).doesNotContain("<b>@").contains("&lt;b&gt;@x.com");
    }

    @Test
    void toStringNoExponeCodigoNiContenido() {
        MensajeCorreo mensaje = plantillas.codigoVerificacion("ana@correo.test", "482913", Duration.ofMinutes(5));

        assertThat(mensaje.toString()).doesNotContain("482913").doesNotContain("ana@correo.test");
    }
}
