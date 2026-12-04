package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DesafioAutenticacion;
import com.proyecto.servicios.entity.seguridad.EnvioCodigoCorreo;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.seguridad.EnvioCodigoResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.seguridad.EnvioCodigoCorreoRepository;
import com.proyecto.servicios.service.correo.CorreoPropertiesPrueba;
import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.correo.PlantillasCorreo;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import com.proyecto.servicios.service.exception.EsperaReenvioException;
import com.proyecto.servicios.service.exception.LimiteEnviosException;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodigoCorreoServiceTest {

    private static final Pattern CODIGO = Pattern.compile("\\b(\\d{6})\\b");

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T16:00:00Z"));
    private final SegundoFactorProperties propiedades = new SegundoFactorProperties(
            Base64.getEncoder().encodeToString(new byte[32]), Duration.ofMinutes(5), 5, Duration.ofMinutes(5),
            Duration.ofSeconds(60), 5, Duration.ofMinutes(2), "Ventanilla", 10);

    @Mock
    private EnvioCodigoCorreoRepository envios;
    @Mock
    private NotificadorCorreo notificador;

    private CodigoCorreoService service;
    private DesafioAutenticacion desafio;

    @BeforeEach
    void setUp() {
        PlantillasCorreo plantillas = new PlantillasCorreo(CorreoPropertiesPrueba.conLlave("llave"),
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"));
        service = new CodigoCorreoService(envios, notificador, plantillas, new SecretosSegundoFactor(propiedades),
                new GeneradorCodigos(), propiedades, reloj);
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");
        desafio = DesafioAutenticacion.crear(usuario, Plataforma.WEB, null, OffsetDateTime.now(reloj),
                propiedades.vigenciaDesafio());
        lenient().when(envios.findFirstByUsuarioIdOrderByFechaEnvioDesc(20)).thenReturn(Optional.empty());
        lenient().when(notificador.enviar(any())).thenReturn("id-proveedor");
        lenient().when(envios.save(any())).then(returnsFirstArg());
    }

    @Test
    void enviarGuardaSoloElHmacDelCodigo() {
        EnvioCodigoResponse respuesta = enviar();

        String codigo = codigoEnviado(1);
        assertThat(desafio.getCodigoCorreoHmac()).hasSize(44).doesNotContain(codigo);
        assertThat(respuesta.expiraEn()).isEqualTo(300);
        assertThat(respuesta.reenviarEnSegundos()).isEqualTo(60);
        assertThat(respuesta.correoEnmascarado()).contains("***").doesNotContain("juan.perez");
        verify(envios).save(any(EnvioCodigoCorreo.class));
    }

    @Test
    void reenviarAntesDe60sLanzaEsperaReenvio() {
        when(envios.findFirstByUsuarioIdOrderByFechaEnvioDesc(20))
                .thenReturn(Optional.of(new EnvioCodigoCorreo(20, OffsetDateTime.now(reloj).minusSeconds(20))));

        assertThatThrownBy(() -> enviar())
                .isInstanceOfSatisfying(EsperaReenvioException.class,
                        e -> assertThat(e.getSegundosEspera()).isEqualTo(40));
        verify(notificador, never()).enviar(any());
    }

    @Test
    void sextoEnvioEnUnaHoraLanzaLimiteEnvios() {
        when(envios.countByUsuarioIdAndFechaEnvioAfter(eq(20), any())).thenReturn(5L);

        assertThatThrownBy(() -> enviar()).isInstanceOf(LimiteEnviosException.class);
        verify(notificador, never()).enviar(any());
    }

    @Test
    void prepararReservaElEnvioAntesDeEntregarYNoLlamaAlProveedor() {
        service.preparar(desafio);

        verify(envios).save(any(EnvioCodigoCorreo.class));
        verify(notificador, never()).enviar(any());
    }

    @Test
    void anularUnEnvioQueElProveedorRechazoLiberaElLimiteYRestauraElCodigoAnterior() {
        enviar();
        String anterior = codigoEnviado(1);
        reloj.avanzar(Duration.ofSeconds(61));
        when(notificador.enviar(any())).thenThrow(new CorreoNoDisponibleException());
        CodigoCorreoService.EnvioPreparado fallido = service.preparar(desafio);

        assertThatThrownBy(() -> service.entregar(fallido)).isInstanceOf(CorreoNoDisponibleException.class);
        service.anular(fallido, desafio);

        verify(envios).deleteById(fallido.envioId());
        assertThat(service.verificar(desafio, anterior)).isTrue();
        assertThat(fallido.toString()).doesNotContain(fallido.codigo());
    }

    @Test
    void codigoCorrectoVerificaUnaSolaVez() {
        enviar();
        String codigo = codigoEnviado(1);

        assertThat(service.verificar(desafio, codigo)).isTrue();
        assertThat(desafio.getCodigoCorreoHmac()).isNull();
    }

    @Test
    void codigoUsadoNoSirveDosVeces() {
        enviar();
        String codigo = codigoEnviado(1);
        service.verificar(desafio, codigo);

        assertThat(service.verificar(desafio, codigo)).isFalse();
    }

    @Test
    void reenviarInvalidaElCodigoAnterior() {
        enviar();
        String primero = codigoEnviado(1);
        reloj.avanzar(Duration.ofSeconds(61));
        enviar();
        String segundo = codigoEnviado(2);

        if (!primero.equals(segundo)) {
            assertThat(service.verificar(desafio, primero)).isFalse();
        }
        assertThat(service.verificar(desafio, segundo)).isTrue();
    }

    @Test
    void codigoVencidoNoVerifica() {
        enviar();
        String codigo = codigoEnviado(1);
        reloj.avanzar(Duration.ofMinutes(5).plusSeconds(1));

        assertThat(service.verificar(desafio, codigo)).isFalse();
    }

    @Test
    void codigoDeOtroDesafioNoVerifica() {
        enviar();
        String codigo = codigoEnviado(1);
        DesafioAutenticacion otro = DesafioAutenticacion.crear(desafio.getUsuario(), Plataforma.WEB, null,
                OffsetDateTime.now(reloj), propiedades.vigenciaDesafio());
        otro.setCodigoCorreoHmac(desafio.getCodigoCorreoHmac());
        otro.setCodigoCorreoExpira(desafio.getCodigoCorreoExpira());

        assertThat(service.verificar(otro, codigo)).isFalse();
    }

    @Test
    void sinCodigoEnviadoNadaVerifica() {
        assertThat(service.verificar(desafio, "123456")).isFalse();
    }

    private EnvioCodigoResponse enviar() {
        return service.entregar(service.preparar(desafio));
    }

    /** Código del envío número {@code n} (1 = el primero). */
    private String codigoEnviado(int n) {
        ArgumentCaptor<MensajeCorreo> mensajes = ArgumentCaptor.forClass(MensajeCorreo.class);
        verify(notificador, times(n)).enviar(mensajes.capture());
        Matcher encontrado = CODIGO.matcher(mensajes.getAllValues().get(n - 1).texto());
        assertThat(encontrado.find()).isTrue();
        return encontrado.group(1);
    }
}
