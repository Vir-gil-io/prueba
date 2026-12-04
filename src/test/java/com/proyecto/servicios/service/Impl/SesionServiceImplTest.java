package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.config.SesionProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusSesion;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.SesionRepository;
import com.proyecto.servicios.security.JwtAuthenticationFilter;
import com.proyecto.servicios.security.JwtService;
import com.proyecto.servicios.security.SesionInvalidaException;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SesionServiceImplTest {

    private static final Instant INSTANTE = Instant.parse("2026-12-04T16:00:00Z");
    private static final OffsetDateTime AHORA = OffsetDateTime.ofInstant(INSTANTE, ZoneOffset.UTC);
    private static final String SID = "6f1c2f8e-3a4b-4c5d-8e9f-0a1b2c3d4e5f";

    private final Clock clock = Clock.fixed(INSTANTE, ZoneOffset.UTC);
    private final SesionProperties propiedades =
            new SesionProperties(Duration.ofMinutes(15), Duration.ofHours(8), Duration.ofMinutes(1));
    private final JwtService jwtService = new JwtService(new SeguridadProperties(
            new SeguridadProperties.Jwt("clave-de-pruebas-de-al-menos-32-bytes!!", Duration.ofMinutes(15), "pruebas"),
            new SeguridadProperties.Login(5, Duration.ofMinutes(15)),
            new SeguridadProperties.Cors(List.of()),
            4, new SeguridadProperties.EjecutivoInicial("", "")), clock);

    @Mock
    private SesionRepository sesionRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private Usuario usuario;
    private SesionServiceImpl service;

    @BeforeEach
    void setUp() {
        usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");
        service = new SesionServiceImpl(sesionRepository, usuarioRepository, jwtService, new UsuarioMapper(),
                propiedades, clock);
        lenient().when(sesionRepository.save(any(Sesion.class))).thenAnswer(returnsFirstArg());
        lenient().when(sesionRepository.saveAndFlush(any(Sesion.class))).thenAnswer(returnsFirstArg());
    }

    @Test
    void iniciarSinSesionPreviaCreaSesionActiva() {
        when(usuarioRepository.bloquearPorId(20)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.activoPorId(20)).thenReturn(Optional.of(true));
        when(sesionRepository.findByUsuarioActivoId(20)).thenReturn(Optional.empty());

        SesionIniciada iniciada = service.iniciar(usuario, Plataforma.WEB, "Chrome en Windows");

        Sesion sesion = iniciada.sesion();
        assertThat(sesion.getEstatus()).isEqualTo(EstatusSesion.ACTIVA);
        assertThat(sesion.getUsuarioActivoId()).isEqualTo(20);
        assertThat(sesion.getSid()).hasSize(36);
        assertThat(sesion.getFechaInicio()).isEqualTo(AHORA);
        assertThat(sesion.getUltimoUso()).isEqualTo(AHORA);
        assertThat(sesion.getExpiraMaximo()).isEqualTo(OffsetDateTime.parse("2026-12-05T00:00:00Z"));
        assertThat(sesion.getDescripcionDispositivo()).isEqualTo("Chrome en Windows");
        assertThat(iniciada.reemplazada()).isNull();
        assertThat(usuario.getUltimoAcceso()).isEqualTo(AHORA);
    }

    @Test
    void iniciarReemplazaLaSesionActiva() {
        Sesion anterior = sesionActiva(Plataforma.MOVIL, AHORA.minusMinutes(5));
        when(usuarioRepository.bloquearPorId(20)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.activoPorId(20)).thenReturn(Optional.of(true));
        when(sesionRepository.findByUsuarioActivoId(20)).thenReturn(Optional.of(anterior));

        SesionIniciada iniciada = service.iniciar(usuario, Plataforma.WEB, "Chrome en Windows");

        assertThat(anterior.getEstatus()).isEqualTo(EstatusSesion.REEMPLAZADA);
        assertThat(anterior.getUsuarioActivoId()).isNull();
        assertThat(anterior.getFechaCierre()).isEqualTo(AHORA);
        assertThat(anterior.getMotivoCierre()).isEqualTo("NUEVO_ACCESO");
        assertThat(iniciada.reemplazada()).isSameAs(anterior);
        assertThat(iniciada.sesion().getSesionReemplazada()).isSameAs(anterior);
        assertThat(iniciada.sesion().getEstatus()).isEqualTo(EstatusSesion.ACTIVA);
    }

    @Test
    void validarAccesoDevuelveElUsuarioConSuSesion() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(5));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        UsuarioAutenticado autenticado = service.validarAcceso(20, SID, true);

        assertThat(autenticado.usuarioId()).isEqualTo(20);
        assertThat(autenticado.clienteId()).isEqualTo(1);
        assertThat(autenticado.sesionId()).isEqualTo(SID);
    }

    @Test
    void validarAccesoRechazaSesionReemplazada() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(5));
        sesion.cerrar(EstatusSesion.REEMPLAZADA, "NUEVO_ACCESO", AHORA.minusMinutes(1));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        assertMotivo(() -> service.validarAcceso(20, SID, true), JwtAuthenticationFilter.SESION_REEMPLAZADA);
    }

    @Test
    void validarAccesoRechazaSesionCerrada() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(5));
        sesion.cerrar(EstatusSesion.CERRADA, "CIERRE_USUARIO", AHORA.minusMinutes(1));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        assertMotivo(() -> service.validarAcceso(20, SID, true), JwtAuthenticationFilter.SESION_CERRADA);
    }

    @Test
    void validarAccesoExpiraPorInactividad() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(16));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        assertMotivo(() -> service.validarAcceso(20, SID, true), JwtAuthenticationFilter.SESION_EXPIRADA);
        assertThat(sesion.getEstatus()).isEqualTo(EstatusSesion.EXPIRADA);
        assertThat(sesion.getUsuarioActivoId()).isNull();
        assertThat(sesion.getMotivoCierre()).isEqualTo("INACTIVIDAD");
    }

    @Test
    void validarAccesoExpiraPorDuracionMaxima() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(1));
        sesion.setExpiraMaximo(AHORA.minusSeconds(1));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        assertMotivo(() -> service.validarAcceso(20, SID, true), JwtAuthenticationFilter.SESION_EXPIRADA);
        assertThat(sesion.getMotivoCierre()).isEqualTo("DURACION_MAXIMA");
    }

    @Test
    void validarAccesoRegistraActividadSoloCadaMinuto() {
        Sesion reciente = sesionActiva(Plataforma.WEB, AHORA.minusSeconds(30));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(reciente));
        service.validarAcceso(20, SID, true);
        assertThat(reciente.getUltimoUso()).isEqualTo(AHORA.minusSeconds(30));

        Sesion antigua = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(2));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(antigua));
        service.validarAcceso(20, SID, false);
        assertThat(antigua.getUltimoUso()).isEqualTo(AHORA.minusMinutes(2));

        service.validarAcceso(20, SID, true);
        assertThat(antigua.getUltimoUso()).isEqualTo(AHORA);
    }

    @Test
    void validarAccesoConSidDeOtroUsuarioEsTokenInvalido() {
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesionActiva(Plataforma.WEB, AHORA)));

        assertMotivo(() -> service.validarAcceso(99, SID, true), JwtAuthenticationFilter.TOKEN_INVALIDO);
    }

    @Test
    void validarAccesoConSidInexistenteEsTokenInvalido() {
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.empty());

        assertMotivo(() -> service.validarAcceso(20, SID, true), JwtAuthenticationFilter.TOKEN_INVALIDO);
    }

    @Test
    void validarAccesoConUsuarioInactivoLanzaUsuarioInactivo() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA.minusMinutes(1));
        sesion.cerrar(EstatusSesion.REEMPLAZADA, "NUEVO_ACCESO", AHORA);
        usuario.setActivo(false);
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        assertThatThrownBy(() -> service.validarAcceso(20, SID, true)).isInstanceOf(UsuarioInactivoException.class);
    }

    @Test
    void activaDeIgnoraYExpiraUnaSesionVencida() {
        Sesion vencida = sesionActiva(Plataforma.MOVIL, AHORA.minusMinutes(20));
        when(sesionRepository.findByUsuarioActivoId(20)).thenReturn(Optional.of(vencida));

        assertThat(service.activaDe(20)).isEmpty();
        assertThat(vencida.getEstatus()).isEqualTo(EstatusSesion.EXPIRADA);
    }

    @Test
    void activaDeDevuelveLaSesionVigente() {
        when(sesionRepository.findByUsuarioActivoId(20))
                .thenReturn(Optional.of(sesionActiva(Plataforma.MOVIL, AHORA.minusMinutes(3))));

        assertThat(service.activaDe(20)).hasValueSatisfying(s -> {
            assertThat(s.plataforma()).isEqualTo(Plataforma.MOVIL);
            assertThat(s.dispositivo()).isEqualTo("Android");
        });
    }

    @Test
    void emitirTokenUsaElSidDeLaSesion() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA);

        LoginResponse respuesta = service.emitirToken(sesion);

        assertThat(respuesta.tipo()).isEqualTo("Bearer");
        assertThat(respuesta.expiraEn()).isEqualTo(900);
        assertThat(jwtService.leer(respuesta.token())).isEqualTo(new JwtService.TokenLeido(20, SID));
        assertThat(respuesta.sesion().plataforma()).isEqualTo(Plataforma.WEB);
        assertThat(respuesta.usuario().id()).isEqualTo(20);
    }

    @Test
    void renovarLimitaLaVigenciaALaDuracionMaxima() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA);
        sesion.setExpiraMaximo(AHORA.plusMinutes(5));
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        LoginResponse respuesta = service.renovar(autenticado());

        assertThat(respuesta.expiraEn()).isEqualTo(300);
    }

    @Test
    void cerrarMarcaCerrada() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA);
        when(sesionRepository.findBySid(SID)).thenReturn(Optional.of(sesion));

        service.cerrar(autenticado());

        assertThat(sesion.getEstatus()).isEqualTo(EstatusSesion.CERRADA);
        assertThat(sesion.getMotivoCierre()).isEqualTo("CIERRE_USUARIO");
        assertThat(sesion.getUsuarioActivoId()).isNull();
    }

    @Test
    void cerrarTodasCierraLaSesionActivaConElMotivo() {
        Sesion sesion = sesionActiva(Plataforma.WEB, AHORA);
        when(sesionRepository.findByUsuarioActivoId(20)).thenReturn(Optional.of(sesion));

        service.cerrarTodas(20, "CLIENTE_INACTIVO");

        assertThat(sesion.getEstatus()).isEqualTo(EstatusSesion.CERRADA);
        assertThat(sesion.getMotivoCierre()).isEqualTo("CLIENTE_INACTIVO");
    }

    private UsuarioAutenticado autenticado() {
        return new UsuarioAutenticado(20, 1, usuario.getCorreo(), usuario.getRol(), SID);
    }

    private Sesion sesionActiva(Plataforma plataforma, OffsetDateTime ultimoUso) {
        Sesion sesion = Sesion.abrir(usuario, plataforma,
                plataforma == Plataforma.MOVIL ? "Android" : "Chrome en Windows",
                AHORA.minusHours(1), Duration.ofHours(8));
        sesion.setSid(SID);
        sesion.setUltimoUso(ultimoUso);
        return sesion;
    }

    private static void assertMotivo(org.assertj.core.api.ThrowableAssert.ThrowingCallable llamada, String motivo) {
        assertThatThrownBy(llamada).isInstanceOfSatisfying(SesionInvalidaException.class,
                e -> assertThat(e.getMotivo()).isEqualTo(motivo));
    }
}
