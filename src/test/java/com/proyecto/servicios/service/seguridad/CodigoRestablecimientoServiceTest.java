package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.RecuperacionContrasena;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.seguridad.RecuperacionContrasenaRepository;
import com.proyecto.servicios.service.correo.CorreoPropertiesPrueba;
import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.correo.PlantillasCorreo;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoIncorrectoException;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoNoVigenteException;
import com.proyecto.servicios.service.seguridad.CodigoRestablecimientoService.CodigoPreparado;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodigoRestablecimientoServiceTest {

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-08T16:00:00Z"));
    private final SegundoFactorProperties propiedades = new SegundoFactorProperties(
            Base64.getEncoder().encodeToString(new byte[32]), Duration.ofMinutes(5), 5, Duration.ofMinutes(5),
            Duration.ofSeconds(60), 5, Duration.ofMinutes(2), "Ventanilla", 10);

    @Mock
    private RecuperacionContrasenaRepository recuperaciones;
    @Mock
    private NotificadorCorreo notificador;

    private CodigoRestablecimientoService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        PlantillasCorreo plantillas = new PlantillasCorreo(CorreoPropertiesPrueba.conLlave("llave"),
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"));
        service = new CodigoRestablecimientoService(recuperaciones, notificador, plantillas,
                new SecretosSegundoFactor(propiedades), new GeneradorCodigos(), propiedades, reloj);
        usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");
        lenient().when(recuperaciones.findFirstByUsuarioIdOrderByFechaEnvioDesc(anyInt())).thenReturn(Optional.empty());
        lenient().when(recuperaciones.countByUsuarioIdAndFechaEnvioAfter(anyInt(), any())).thenReturn(0L);
        lenient().when(recuperaciones.save(any())).then(returnsFirstArg());
    }

    @Test
    void preparaUnCodigoQueVenceEnDiezMinutosYSoloGuardaSuHmac() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();

        RecuperacionContrasena guardada = guardada();
        assertThat(preparado.codigo()).matches("\\d{6}");
        assertThat(guardada.getUsuarioId()).isEqualTo(usuario.getId());
        assertThat(guardada.getCodigoHmac()).hasSize(44).doesNotContain(preparado.codigo());
        assertThat(guardada.getExpira()).isEqualTo(OffsetDateTime.now(reloj).plusMinutes(10));
        assertThat(preparado.toString()).doesNotContain(preparado.codigo());
        assertThat(service.vigencia()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void dentroDeLaEsperaNoPreparaOtroCodigo() {
        OffsetDateTime hace20s = OffsetDateTime.now(reloj).minusSeconds(20);
        when(recuperaciones.findFirstByUsuarioIdOrderByFechaEnvioDesc(usuario.getId())).thenReturn(Optional.of(
                new RecuperacionContrasena("anterior", usuario.getId(), "hmac", hace20s, hace20s.plusMinutes(10))));

        assertThat(service.preparar(usuario)).isEmpty();
        verify(recuperaciones, never()).save(any());
    }

    @Test
    void alcanzadoElLimitePorHoraNoPreparaOtroCodigo() {
        when(recuperaciones.countByUsuarioIdAndFechaEnvioAfter(usuario.getId(), OffsetDateTime.now(reloj).minusHours(1)))
                .thenReturn(5L);

        assertThat(service.preparar(usuario)).isEmpty();
        verify(recuperaciones, never()).save(any());
    }

    @Test
    void entregarMandaElCodigoSoloEnElCuerpoDelCorreo() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();

        service.entregar(preparado);

        ArgumentCaptor<MensajeCorreo> mensaje = ArgumentCaptor.forClass(MensajeCorreo.class);
        verify(notificador).enviar(mensaje.capture());
        assertThat(mensaje.getValue().destinatario()).isEqualTo(usuario.getCorreo());
        assertThat(mensaje.getValue().texto()).contains(preparado.codigo()).contains("10 minutos");
        assertThat(mensaje.getValue().html()).contains(preparado.codigo());
        assertThat(mensaje.getValue().asunto()).doesNotContain(preparado.codigo());
    }

    @Test
    void elCodigoCorrectoSirveUnaSolaVez() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();
        RecuperacionContrasena guardada = conGuardadaComoUltima();

        service.verificar(usuario.getId(), " " + preparado.codigo() + " ");

        assertThat(guardada.getFechaUso()).isEqualTo(OffsetDateTime.now(reloj));
        assertThatThrownBy(() -> service.verificar(usuario.getId(), preparado.codigo()))
                .isInstanceOf(CodigoRestablecimientoNoVigenteException.class);
    }

    @Test
    void cadaCodigoIncorrectoDescuentaUnIntentoYAlAgotarlosElCodigoDejaDeServir() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();
        conGuardadaComoUltima();
        String incorrecto = preparado.codigo().equals("000000") ? "111111" : "000000";

        for (int restantes = 4; restantes >= 1; restantes--) {
            int esperados = restantes;
            assertThatThrownBy(() -> service.verificar(usuario.getId(), incorrecto))
                    .isInstanceOfSatisfying(CodigoRestablecimientoIncorrectoException.class,
                            e -> assertThat(e.getRestantes()).isEqualTo(esperados));
        }
        assertThatThrownBy(() -> service.verificar(usuario.getId(), incorrecto))
                .isInstanceOf(CodigoRestablecimientoNoVigenteException.class);
        assertThatThrownBy(() -> service.verificar(usuario.getId(), preparado.codigo()))
                .isInstanceOf(CodigoRestablecimientoNoVigenteException.class);
    }

    @Test
    void elCodigoVencidoNoSirve() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();
        conGuardadaComoUltima();
        reloj.avanzar(Duration.ofMinutes(10));

        assertThatThrownBy(() -> service.verificar(usuario.getId(), preparado.codigo()))
                .isInstanceOf(CodigoRestablecimientoNoVigenteException.class);
    }

    @Test
    void sinCodigoPedidoNingunCodigoSirve() {
        assertThatThrownBy(() -> service.verificar(usuario.getId(), "123456"))
                .isInstanceOf(CodigoRestablecimientoNoVigenteException.class);
    }

    @Test
    void anularBorraElCodigoQueElProveedorNoAcepto() {
        CodigoPreparado preparado = service.preparar(usuario).orElseThrow();

        service.anular(preparado);

        verify(recuperaciones).deleteById(preparado.recuperacionId());
    }

    private RecuperacionContrasena guardada() {
        ArgumentCaptor<RecuperacionContrasena> captor = ArgumentCaptor.forClass(RecuperacionContrasena.class);
        verify(recuperaciones).save(captor.capture());
        return captor.getValue();
    }

    private RecuperacionContrasena conGuardadaComoUltima() {
        RecuperacionContrasena guardada = guardada();
        when(recuperaciones.findFirstByUsuarioIdOrderByFechaEnvioDesc(usuario.getId())).thenReturn(Optional.of(guardada));
        return guardada;
    }
}
