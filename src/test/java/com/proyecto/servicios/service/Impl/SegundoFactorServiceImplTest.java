package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.CodigoRecuperacion;
import com.proyecto.servicios.entity.seguridad.SegundoFactorTotp;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.model.seguridad.CodigoTotpRequest;
import com.proyecto.servicios.model.seguridad.CodigosRecuperacionResponse;
import com.proyecto.servicios.model.seguridad.EnrolamientoTotpResponse;
import com.proyecto.servicios.model.seguridad.ReinicioSegundoFactorRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.CodigoRecuperacionRepository;
import com.proyecto.servicios.repositorys.seguridad.SegundoFactorTotpRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CodigoIncorrectoException;
import com.proyecto.servicios.service.exception.TotpNoActivoException;
import com.proyecto.servicios.service.exception.TotpYaActivoException;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.service.seguridad.GeneradorCodigos;
import com.proyecto.servicios.service.seguridad.SecretosSegundoFactor;
import com.proyecto.servicios.service.seguridad.Totp;
import com.proyecto.servicios.soporte.RelojMutable;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SegundoFactorServiceImplTest {

    private static final UsuarioAutenticado CLIENTE =
            new UsuarioAutenticado(20, 1, DatosPrueba.CORREO, Rol.CLIENTE, "sid");
    private static final UsuarioAutenticado EJECUTIVO =
            new UsuarioAutenticado(1, null, "ejecutivo@banco.test", Rol.EJECUTIVO, "sid-e");

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T16:00:00Z"));
    private final SegundoFactorProperties propiedades = new SegundoFactorProperties(
            Base64.getEncoder().encodeToString(new byte[32]), Duration.ofMinutes(5), 5, Duration.ofMinutes(5),
            Duration.ofSeconds(60), 5, Duration.ofMinutes(2), "Ventanilla", 10);
    private final SecretosSegundoFactor secretos = new SecretosSegundoFactor(propiedades);

    @Mock
    private SegundoFactorTotpRepository totps;
    @Mock
    private CodigoRecuperacionRepository codigos;
    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private SesionService sesionService;
    @Mock
    private BandejaCorreo bandejaCorreo;
    @Mock
    private DispositivoRecordadoService dispositivos;

    private final Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");

    private SegundoFactorServiceImpl service;

    @BeforeEach
    void setUp() {
        SeguridadProperties seguridad = new SeguridadProperties(
                new SeguridadProperties.Jwt("clave-de-pruebas-de-al-menos-32-bytes!!", Duration.ofMinutes(15), "pruebas"),
                new SeguridadProperties.Login(3, Duration.ofMinutes(15)),
                new SeguridadProperties.Cors(List.of()),
                4, new SeguridadProperties.EjecutivoInicial("", ""));
        service = new SegundoFactorServiceImpl(totps, codigos, usuarios, sesionService, bandejaCorreo, dispositivos,
                secretos, new GeneradorCodigos(), new ControlIntentosLogin(seguridad, reloj), propiedades, reloj);
        lenient().when(usuarios.getReferenceById(20)).thenReturn(usuario);
        lenient().when(totps.save(any())).then(returnsFirstArg());
        lenient().when(totps.bloquear(20)).thenReturn(Optional.empty());
    }

    @Test
    void enrolarDevuelveLaUriOtpauthYGuardaElSecretoCifradoSinActivar() {
        EnrolamientoTotpResponse respuesta = service.enrolar(CLIENTE);

        String base32 = respuesta.secreto().replace(" ", "");
        assertThat(respuesta.secreto()).matches("^([A-Z2-7]{4} ){7}[A-Z2-7]{4}$");
        assertThat(respuesta.uriOtpauth()).isEqualTo("otpauth://totp/Ventanilla%3Ajuan.perez%40correo.com?secret="
                + base32 + "&issuer=Ventanilla&algorithm=SHA1&digits=6&period=30");
        SegundoFactorTotp guardado = guardado();
        assertThat(guardado.isActivo()).isFalse();
        assertThat(guardado.getSecretoCifrado()).doesNotContain(base32);
        assertThat(secretos.descifrar(guardado.getSecretoCifrado())).isEqualTo(new Base32().decode(base32));
    }

    @Test
    void enrolarConTotpActivoLanzaTotpYaActivo() {
        SegundoFactorTotp activo = totpActivo();
        when(totps.bloquear(20)).thenReturn(Optional.of(activo));

        assertThatThrownBy(() -> service.enrolar(CLIENTE)).isInstanceOf(TotpYaActivoException.class);
    }

    @Test
    void activarConCodigoCorrectoDevuelveDiezCodigosYGuardaSoloSuHmac() {
        byte[] secreto = enrolado();

        CodigosRecuperacionResponse respuesta = service.activar(CLIENTE, codigo(secreto, 0));

        assertThat(respuesta.codigos()).hasSize(10).allMatch(c -> c.matches("^[A-HJKMNP-Z2-9]{5}-[A-HJKMNP-Z2-9]{5}$"));
        List<CodigoRecuperacion> guardados = codigosGuardados();
        assertThat(guardados).hasSize(10).allSatisfy(c -> {
            assertThat(c.getCodigoHmac()).hasSize(44);
            assertThat(c.getUsuarioId()).isEqualTo(20);
            respuesta.codigos().forEach(texto -> assertThat(c.getCodigoHmac())
                    .doesNotContain(texto).doesNotContain(texto.replace("-", "")));
        });
        SegundoFactorTotp totp = guardado();
        assertThat(totp.isActivo()).isTrue();
        assertThat(totp.getUltimoPasoUsado()).isEqualTo(Totp.paso(reloj.instant()));
        verify(codigos).borrarDe(20);
        verify(bandejaCorreo).encolarAvisoSeguridad(usuario, EventoSeguridad.TOTP_ACTIVADO);
    }

    @Test
    void activarConCodigoIncorrectoLanzaCodigoIncorrecto() {
        byte[] secreto = enrolado();
        String correcto = codigo(secreto, 0).codigo();

        assertThatThrownBy(() -> service.activar(CLIENTE, new CodigoTotpRequest(correcto.equals("000000") ? "111111" : "000000")))
                .isInstanceOf(CodigoIncorrectoException.class);
        assertThat(guardado().isActivo()).isFalse();
        verify(codigos, never()).saveAll(anyList());
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void activarSinEnrolarLanzaTotpNoActivo() {
        assertThatThrownBy(() -> service.activar(CLIENTE, new CodigoTotpRequest("123456")))
                .isInstanceOf(TotpNoActivoException.class);
    }

    @Test
    void verificarTotpNoAceptaElMismoPasoDosVeces() {
        byte[] secreto = enrolado();
        service.activar(CLIENTE, codigo(secreto, 0));

        assertThat(service.verificarTotp(20, codigo(secreto, 0).codigo())).isFalse();
        assertThat(service.verificarTotp(20, codigo(secreto, 1).codigo())).isTrue();
        assertThat(service.verificarTotp(20, codigo(secreto, 1).codigo())).isFalse();
    }

    @Test
    void codigoDeRecuperacionSirveUnaSolaVezYAceptaMinusculasSinGuion() {
        byte[] secreto = enrolado();
        String primero = service.activar(CLIENTE, codigo(secreto, 0)).codigos().get(0);
        String hmac = codigosGuardados().get(0).getCodigoHmac();
        when(codigos.marcarUsado(eq(20), eq(hmac), any())).thenReturn(1, 0);

        assertThat(service.usarCodigoRecuperacion(20, primero.toLowerCase().replace("-", " "))).isTrue();
        assertThat(service.usarCodigoRecuperacion(20, primero)).isFalse();
        verify(bandejaCorreo, times(1)).encolarAvisoSeguridad(usuario, EventoSeguridad.CODIGO_RECUPERACION_USADO);
    }

    @Test
    void codigoDeRecuperacionConFormatoInvalidoNiSeBusca() {
        assertThat(service.usarCodigoRecuperacion(20, "abc")).isFalse();
        verify(codigos, never()).marcarUsado(any(), any(), any());
    }

    @Test
    void desactivarBorraSecretoYCodigos() {
        byte[] secreto = enrolado();
        service.activar(CLIENTE, codigo(secreto, 0));
        SegundoFactorTotp totp = guardado();

        service.desactivar(CLIENTE, codigo(secreto, 1));

        verify(totps).delete(totp);
        verify(codigos, org.mockito.Mockito.times(2)).borrarDe(20);
        verify(bandejaCorreo).encolarAvisoSeguridad(usuario, EventoSeguridad.TOTP_DESACTIVADO);
    }

    @Test
    void desactivarConCodigoIncorrectoNoBorraNada() {
        byte[] secreto = enrolado();
        service.activar(CLIENTE, codigo(secreto, 0));

        assertThatThrownBy(() -> service.desactivar(CLIENTE, codigo(secreto, 0)))
                .isInstanceOf(CodigoIncorrectoException.class);
        verify(totps, never()).delete(any());
    }

    @Test
    void desactivarSinTotpActivoLanzaTotpNoActivo() {
        assertThatThrownBy(() -> service.desactivar(CLIENTE, new CodigoTotpRequest("123456")))
                .isInstanceOf(TotpNoActivoException.class);
    }

    @Test
    void regenerarCodigosReemplazaLosAnteriores() {
        byte[] secreto = enrolado();
        service.activar(CLIENTE, codigo(secreto, 0));

        CodigosRecuperacionResponse nuevos = service.regenerarCodigos(CLIENTE, codigo(secreto, 1));

        assertThat(nuevos.codigos()).hasSize(10);
        verify(codigos, org.mockito.Mockito.times(2)).borrarDe(20);
        verify(bandejaCorreo).encolarAvisoSeguridad(usuario, EventoSeguridad.CODIGOS_REGENERADOS);
    }

    @Test
    void reiniciarCierraLasSesionesDelCliente() {
        when(usuarios.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.reiniciar(new ReinicioSegundoFactorRequest(1), EJECUTIVO);

        verify(totps).deleteById(20);
        verify(codigos).borrarDe(20);
        verify(sesionService).cerrarTodas(20, "SEGUNDO_FACTOR_REINICIADO");
        verify(bandejaCorreo).encolarAvisoSeguridad(usuario, EventoSeguridad.SEGUNDO_FACTOR_REINICIADO);
    }

    @Test
    void reiniciarOlvidaLosDispositivos() {
        when(usuarios.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.reiniciar(new ReinicioSegundoFactorRequest(1), EJECUTIVO);

        verify(dispositivos).olvidarTodos(20);
    }

    @Test
    void reiniciarClienteSinUsuarioLanzaNoEncontrado() {
        when(usuarios.findByCliente_Id(9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reiniciar(new ReinicioSegundoFactorRequest(9), EJECUTIVO))
                .isInstanceOf(ClienteNoEncontradoException.class);
        verify(sesionService, never()).cerrarTodas(any(), any());
    }

    /** Enrola al cliente, deja el registro disponible para {@code bloquear} y devuelve el secreto. */
    private byte[] enrolado() {
        EnrolamientoTotpResponse respuesta = service.enrolar(CLIENTE);
        SegundoFactorTotp totp = guardado();
        when(totps.bloquear(20)).thenReturn(Optional.of(totp));
        return new Base32().decode(respuesta.secreto().replace(" ", ""));
    }

    private SegundoFactorTotp guardado() {
        ArgumentCaptor<SegundoFactorTotp> captor = ArgumentCaptor.forClass(SegundoFactorTotp.class);
        verify(totps, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<CodigoRecuperacion> codigosGuardados() {
        ArgumentCaptor<List<CodigoRecuperacion>> captor = ArgumentCaptor.forClass(List.class);
        verify(codigos, org.mockito.Mockito.atLeastOnce()).saveAll(captor.capture());
        return captor.getValue();
    }

    private SegundoFactorTotp totpActivo() {
        SegundoFactorTotp totp = SegundoFactorTotp.pendiente(20, secretos.cifrar(new byte[20]));
        totp.activar(1L, java.time.OffsetDateTime.now(reloj));
        return totp;
    }

    /** Código TOTP del paso actual más {@code desplazamiento}. */
    private CodigoTotpRequest codigo(byte[] secreto, int desplazamiento) {
        return new CodigoTotpRequest(String.format("%06d",
                Totp.codigo(secreto, Totp.paso(reloj.instant()) + desplazamiento)));
    }
}
