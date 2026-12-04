package com.proyecto.servicios.service.correo;

import java.util.List;
import java.util.ArrayList;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;
import java.time.Instant;
import java.time.Clock;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.entity.onboarding.Usuario;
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
    void avisoDeAccesoMuestraHoraDeLaCiudadDeMexico() {
        Sesion sesion = sesion(Plataforma.WEB, "Chrome en Windows");

        MensajeCorreo mensaje = plantillas.avisoAcceso("ana@correo.test", sesion, MetodoSegundoFactor.CORREO);

        assertThat(mensaje.asunto()).isEqualTo("Nuevo inicio de sesión en Ventanilla");
        assertThat(mensaje.texto()).contains("4 de diciembre de 2026").contains("10:42").contains("la web")
                .contains("Chrome en Windows").contains("código por correo")
                .contains("Si no fuiste tú, cambia tu contraseña en Seguridad y comunícate con tu ejecutivo")
                .doesNotContain("16:42").doesNotContain("Se cerró tu sesión anterior");
        assertThat(mensaje.html()).contains("10:42").contains("Chrome en Windows");
    }

    @Test
    void avisoDeReemplazoMencionaLaPlataformaAnterior() {
        Sesion nueva = sesion(Plataforma.WEB, "Chrome en Windows");
        nueva.setSesionReemplazada(sesion(Plataforma.MOVIL, "Pixel 8"));

        MensajeCorreo mensaje = plantillas.avisoAcceso("ana@correo.test", nueva, MetodoSegundoFactor.TOTP);

        assertThat(mensaje.texto()).contains("Se cerró tu sesión anterior en la app móvil").contains("app autenticadora");
        assertThat(mensaje.html()).contains("Se cerró tu sesión anterior en la app móvil");
    }

    @Test
    void avisoDeSeguridadDescribeElEventoConHoraLocal() {
        MensajeCorreo mensaje = plantillas.avisoSeguridad("ana@correo.test", EventoSeguridad.TOTP_DESACTIVADO,
                OffsetDateTime.parse("2026-12-04T16:42:00Z"));

        assertThat(mensaje.asunto()).isEqualTo("Aviso de seguridad: se desactivó la app autenticadora");
        assertThat(mensaje.texto()).contains("10:42")
                .contains("Si no fuiste tú, cambia tu contraseña en Seguridad y comunícate con tu ejecutivo");
    }

    @ParameterizedTest
    @EnumSource(EventoSeguridad.class)
    void cadaEventoDeSeguridadTieneSuPropioAsunto(EventoSeguridad evento) {
        MensajeCorreo mensaje = plantillas.avisoSeguridad("ana@correo.test", evento, OffsetDateTime.parse("2026-12-04T16:42:00Z"));

        assertThat(mensaje.asunto()).startsWith("Aviso de seguridad: ").doesNotContain("null");
        assertThat(mensaje.texto()).doesNotContain(evento.name());
    }

    @Test
    void avisosNoIncluyenCodigosNiIp() {
        Sesion sesion = sesion(Plataforma.MOVIL, "Pixel 8");
        List<MensajeCorreo> avisos = new ArrayList<>();
        avisos.add(plantillas.avisoAcceso("ana@correo.test", sesion, MetodoSegundoFactor.RECUPERACION));
        for (EventoSeguridad evento : EventoSeguridad.values()) {
            avisos.add(plantillas.avisoSeguridad("ana@correo.test", evento, OffsetDateTime.parse("2026-12-04T16:42:00Z")));
        }

        assertThat(avisos).allSatisfy(aviso -> {
            assertThat(aviso.asunto() + aviso.texto() + aviso.html())
                    .doesNotContain(sesion.getSid())
                    .doesNotContainPattern("\\b\\d{6}\\b")
                    .doesNotContainPattern("\\bIP\\b");
        });
    }

    @Test
    void toStringNoExponeCodigoNiContenido() {
        MensajeCorreo mensaje = plantillas.codigoVerificacion("ana@correo.test", "482913", Duration.ofMinutes(5));

        assertThat(mensaje.toString()).doesNotContain("482913").doesNotContain("ana@correo.test");
    }

    /** Sesión iniciada el 4 de diciembre de 2026 a las 16:42 UTC (10:42 en la Ciudad de México). */
    private static Sesion sesion(Plataforma plataforma, String dispositivo) {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-04T16:42:00Z"), ZoneOffset.UTC);
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");
        return Sesion.abrir(usuario, plataforma, dispositivo, OffsetDateTime.now(reloj), Duration.ofHours(8));
    }
}
