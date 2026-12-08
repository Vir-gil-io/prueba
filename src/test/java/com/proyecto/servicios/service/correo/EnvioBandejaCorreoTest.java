package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusNotificacion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.notificaciones.NotificacionCorreoRepository;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnvioBandejaCorreoTest {

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T16:42:00Z"));
    private final Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");

    @Mock
    private NotificacionCorreoRepository repositorio;
    @Mock
    private NotificadorCorreo notificador;
    @Mock
    private PlatformTransactionManager transacciones;

    private EnvioBandejaCorreo envio;

    @BeforeEach
    void setUp() {
        PlantillasCorreo plantillas = new PlantillasCorreo(CorreoPropertiesPrueba.conLlave("llave"),
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"));
        envio = new EnvioBandejaCorreo(repositorio, notificador, plantillas, CorreoPropertiesPrueba.conLlave("llave"),
                transacciones, reloj);
    }

    @Test
    void envioExitosoMarcaEnviada() {
        NotificacionCorreo aviso = enBandeja(1L, avisoAcceso());
        when(notificador.enviar(any())).thenReturn("brevo-123");

        assertThat(envio.procesar()).isEqualTo(1);

        assertThat(aviso.getEstatus()).isEqualTo(EstatusNotificacion.ENVIADA);
        assertThat(aviso.getIdMensajeProveedor()).isEqualTo("brevo-123");
        assertThat(aviso.getFechaEnvio()).isEqualTo(OffsetDateTime.now(reloj));
        ArgumentCaptor<MensajeCorreo> mensaje = ArgumentCaptor.forClass(MensajeCorreo.class);
        verify(notificador).enviar(mensaje.capture());
        assertThat(mensaje.getValue().destinatario()).isEqualTo(DatosPrueba.CORREO);
        assertThat(mensaje.getValue().asunto()).isEqualTo("Nuevo inicio de sesión en Ventanilla");
    }

    @Test
    void falloProgramaReintentoAlMinuto() {
        NotificacionCorreo aviso = enBandeja(1L, avisoAcceso());
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException());

        assertThat(envio.procesar()).isZero();

        assertThat(aviso.getEstatus()).isEqualTo(EstatusNotificacion.PENDIENTE);
        assertThat(aviso.getIntentos()).isEqualTo(1);
        assertThat(aviso.getProximoIntento()).isEqualTo(OffsetDateTime.now(reloj).plusMinutes(1));
        assertThat(aviso.getUltimoError()).isEqualTo("CorreoNoDisponibleException");
    }

    @Test
    void losReintentosSeEspacianCadaVezMas() {
        NotificacionCorreo aviso = enBandeja(1L, avisoAcceso());
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException());

        for (long minutos : new long[]{1, 5, 15, 60, 60}) {
            OffsetDateTime ahora = OffsetDateTime.now(reloj);
            envio.procesar();
            assertThat(aviso.getProximoIntento()).isEqualTo(ahora.plusMinutes(minutos));
            reloj.avanzar(Duration.ofMinutes(minutos));
        }
    }

    @Test
    void sextoFalloMarcaFallida() {
        NotificacionCorreo aviso = enBandeja(1L, avisoAcceso());
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException());

        for (int i = 0; i < 6; i++) {
            envio.procesar();
            reloj.avanzar(Duration.ofHours(1));
        }

        assertThat(aviso.getEstatus()).isEqualTo(EstatusNotificacion.FALLIDA);
        assertThat(aviso.getIntentos()).isEqualTo(6);
        envio.procesar();
        verify(notificador, times(6)).enviar(any());
    }

    @Test
    void noEnviaLasQueAunNoVencen() {
        enBandeja(1L, avisoAcceso());
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException());

        envio.procesar();
        reloj.avanzar(Duration.ofSeconds(59));
        envio.procesar();

        verify(notificador, times(1)).enviar(any());
    }

    @Test
    void errorDeUnMensajeNoDetieneLosDemas() {
        NotificacionCorreo primero = avisoAcceso();
        NotificacionCorreo segundo = NotificacionCorreo.avisoSeguridad(usuario, EventoSeguridad.TOTP_ACTIVADO,
                OffsetDateTime.now(reloj));
        ReflectionTestUtils.setField(primero, "id", 1L);
        ReflectionTestUtils.setField(segundo, "id", 2L);
        when(repositorio.idsPorEnviar(any(), any())).thenReturn(List.of(1L, 2L));
        when(repositorio.findById(1L)).thenReturn(Optional.of(primero));
        when(repositorio.findById(2L)).thenReturn(Optional.of(segundo));
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException()).thenReturn("brevo-2");

        assertThat(envio.procesar()).isEqualTo(1);

        assertThat(primero.getEstatus()).isEqualTo(EstatusNotificacion.PENDIENTE);
        assertThat(primero.getIntentos()).isEqualTo(1);
        assertThat(segundo.getEstatus()).isEqualTo(EstatusNotificacion.ENVIADA);
    }

    private NotificacionCorreo avisoAcceso() {
        Sesion sesion = Sesion.abrir(usuario, Plataforma.WEB, "Chrome en Windows", OffsetDateTime.now(reloj),
                Duration.ofHours(8));
        return NotificacionCorreo.avisoAcceso(sesion, MetodoSegundoFactor.CORREO, OffsetDateTime.now(reloj));
    }

    private NotificacionCorreo enBandeja(Long id, NotificacionCorreo notificacion) {
        ReflectionTestUtils.setField(notificacion, "id", id);
        when(repositorio.idsPorEnviar(any(), any())).thenReturn(List.of(id));
        when(repositorio.findById(id)).thenReturn(Optional.of(notificacion));
        return notificacion;
    }
}
