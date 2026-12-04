package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusNotificacion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.enums.TipoNotificacion;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.notificaciones.NotificacionCorreoRepository;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.service.pagos.DatosPago;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BandejaCorreoTest {

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T16:42:00Z"));
    private final Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");

    @Mock
    private NotificacionCorreoRepository repositorio;
    @Mock
    private UsuarioRepository usuarioRepository;

    @Test
    void avisoDeAccesoQuedaPendienteParaEnviarYa() {
        Sesion sesion = Sesion.abrir(usuario, Plataforma.WEB, "Chrome en Windows", OffsetDateTime.now(reloj),
                Duration.ofHours(8));

        new BandejaCorreo(repositorio, usuarioRepository, reloj).encolarAvisoAcceso(sesion, MetodoSegundoFactor.CORREO);

        NotificacionCorreo guardada = guardada();
        assertThat(guardada.getTipo()).isEqualTo(TipoNotificacion.AVISO_ACCESO);
        assertThat(guardada.getEstatus()).isEqualTo(EstatusNotificacion.PENDIENTE);
        assertThat(guardada.getProximoIntento()).isEqualTo(OffsetDateTime.now(reloj));
        assertThat(guardada.getDetalle()).isEqualTo("CORREO");
        assertThat(guardada.getIntentos()).isZero();
        assertThat(guardada.getSesion()).isSameAs(sesion);
        assertThat(guardada.getUsuario()).isSameAs(usuario);
    }

    @Test
    void avisoDeSeguridadGuardaElEventoSinSesion() {
        new BandejaCorreo(repositorio, usuarioRepository, reloj).encolarAvisoSeguridad(usuario, EventoSeguridad.TOTP_ACTIVADO);

        NotificacionCorreo guardada = guardada();
        assertThat(guardada.getTipo()).isEqualTo(TipoNotificacion.AVISO_SEGURIDAD);
        assertThat(guardada.getDetalle()).isEqualTo("TOTP_ACTIVADO");
        assertThat(guardada.getSesion()).isNull();
        assertThat(guardada.getFechaCreacion()).isEqualTo(OffsetDateTime.now(reloj));
    }

    @Test
    void encolarComprobanteDosVecesDejaUnSoloRegistro() {
        PagoServicio pago = DatosPago.pagoPendiente(DatosPago.cuenta(1, "388.01"));
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.of(usuario));
        when(repositorio.existsByPagoIdAndTipo(100L, TipoNotificacion.COMPROBANTE_PAGO)).thenReturn(false, true);
        BandejaCorreo bandeja = new BandejaCorreo(repositorio, usuarioRepository, reloj);

        bandeja.encolarComprobante(pago);
        bandeja.encolarComprobante(pago);

        NotificacionCorreo guardada = guardada();
        assertThat(guardada.getTipo()).isEqualTo(TipoNotificacion.COMPROBANTE_PAGO);
        assertThat(guardada.getPago()).isSameAs(pago);
        assertThat(guardada.getUsuario()).isSameAs(usuario);
        assertThat(guardada.getProximoIntento()).isEqualTo(OffsetDateTime.now(reloj));
    }

    @Test
    void comprobanteDeUnClienteSinUsuarioNoSeEncolaNiFalla() {
        PagoServicio pago = DatosPago.pagoPendiente(DatosPago.cuenta(1, "388.01"));
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.empty());

        new BandejaCorreo(repositorio, usuarioRepository, reloj).encolarComprobante(pago);

        verify(repositorio, never()).save(any());
    }

    private NotificacionCorreo guardada() {
        ArgumentCaptor<NotificacionCorreo> captor = ArgumentCaptor.forClass(NotificacionCorreo.class);
        verify(repositorio).save(captor.capture());
        return captor.getValue();
    }
}
