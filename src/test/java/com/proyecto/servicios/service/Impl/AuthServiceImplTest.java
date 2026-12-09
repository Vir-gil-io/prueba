package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DesafioAutenticacion;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusDesafio;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.DesafioResponse;
import com.proyecto.servicios.model.seguridad.DispositivoRecordadoResponse;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.DesafioAutenticacionRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.service.SegundoFactorService;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.CodigoInvalidoException;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.DesafioBloqueadoException;
import com.proyecto.servicios.service.exception.DesafioInvalidoException;
import com.proyecto.servicios.service.exception.DispositivoNoRecordadoException;
import com.proyecto.servicios.service.exception.MetodoNoDisponibleException;
import com.proyecto.servicios.service.exception.SesionActivaException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.seguridad.CodigoCorreoService;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService.LlaveEmitida;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String CODIGO = "123456";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T16:00:00Z"));
    private final SeguridadProperties seguridad = new SeguridadProperties(
            new SeguridadProperties.Jwt("clave-de-pruebas-de-al-menos-32-bytes!!", Duration.ofMinutes(15), "pruebas"),
            new SeguridadProperties.Login(3, Duration.ofMinutes(15)),
            new SeguridadProperties.Cors(List.of()),
            4, new SeguridadProperties.EjecutivoInicial("", ""));
    private final SegundoFactorProperties segundoFactor = new SegundoFactorProperties(
            Base64.getEncoder().encodeToString(new byte[32]), Duration.ofMinutes(5), 5, Duration.ofMinutes(5),
            Duration.ofSeconds(60), 5, Duration.ofMinutes(2), "Ventanilla", 10);

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private SesionService sesionService;
    @Mock
    private DesafioAutenticacionRepository desafios;
    @Mock
    private CodigoCorreoService codigoCorreoService;
    @Mock
    private SegundoFactorService segundoFactorService;
    @Mock
    private DispositivoRecordadoService dispositivos;
    @Mock
    private BandejaCorreo bandejaCorreo;
    @Mock
    private PlatformTransactionManager transactionManager;

    private AuthServiceImpl service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(usuarioRepository, passwordEncoder, sesionService,
                new ControlIntentosLogin(seguridad, reloj), desafios, codigoCorreoService, segundoFactorService,
                dispositivos, bandejaCorreo, segundoFactor, transactionManager, reloj);
        usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        lenient().when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));
        lenient().when(desafios.save(any())).then(returnsFirstArg());
        lenient().when(usuarioRepository.bloquearPorId(usuario.getId())).thenReturn(Optional.of(usuario));
    }

    // ------------------------------------------------------------------ primer paso: contraseña

    @Test
    void loginCorrectoCreaDesafioYNoEmiteToken() {
        DesafioResponse respuesta = service.login(
                new LoginRequest(" Juan.Perez@Correo.com ", DatosPrueba.PASSWORD, Plataforma.MOVIL, "Pixel 8"));

        assertThat(respuesta.metodos()).containsExactly(MetodoSegundoFactor.CORREO);
        assertThat(respuesta.expiraEn()).isEqualTo(300);
        assertThat(respuesta.correoEnmascarado()).contains("***").doesNotContain("juan.perez");
        ArgumentCaptor<DesafioAutenticacion> guardado = ArgumentCaptor.forClass(DesafioAutenticacion.class);
        verify(desafios).save(guardado.capture());
        assertThat(guardado.getValue().getId()).isEqualTo(respuesta.desafio());
        assertThat(guardado.getValue().getEstatus()).isEqualTo(EstatusDesafio.PENDIENTE);
        assertThat(guardado.getValue().getPlataforma()).isEqualTo(Plataforma.MOVIL);
        assertThat(guardado.getValue().getDescripcionDispositivo()).isEqualTo("Pixel 8");
        verifyNoInteractions(sesionService);
    }

    @Test
    void conTotpActivoElLoginOfreceLosTresMetodos() {
        when(segundoFactorService.totpActivo(20)).thenReturn(true);
        when(segundoFactorService.tieneCodigosRecuperacion(20)).thenReturn(true);

        DesafioResponse respuesta = service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));

        assertThat(respuesta.metodos()).containsExactly(MetodoSegundoFactor.CORREO, MetodoSegundoFactor.TOTP,
                MetodoSegundoFactor.RECUPERACION);
    }

    @Test
    void demasiadosCodigosIncorrectosEnQuinceMinutosBloqueanNuevosLogins() {
        when(desafios.sumarIntentosFallidos(eq(20), any())).thenReturn(10L);

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .isInstanceOfSatisfying(DemasiadosIntentosException.class,
                        e -> assertThat(e.getSegundosEspera()).isEqualTo(900));
        verify(desafios, never()).save(any());
    }

    @Test
    void loginIncorrectoLanzaCredencialesInvalidasSinCrearDesafio() {
        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, "Otra#2024")))
                .isInstanceOf(CredencialesInvalidasException.class);
        verify(desafios, never()).save(any());
    }

    @Test
    void correoInexistenteRespondeIgualQueContrasenaIncorrecta() {
        when(usuarioRepository.findByCorreo("nadie@correo.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nadie@correo.com", DatosPrueba.PASSWORD)))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos");
    }

    @Test
    void usuarioInactivoNoPuedeIniciarSesion() {
        usuario.setActivo(false);

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .isInstanceOf(UsuarioInactivoException.class);
        verify(desafios, never()).save(any());
    }

    @Test
    void trasVariosFallosElCorreoQuedaBloqueadoAunqueLaContrasenaSeaCorrecta() {
        LoginRequest incorrecto = new LoginRequest(DatosPrueba.CORREO, "Otra#2024");
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> service.login(incorrecto)).isInstanceOf(CredencialesInvalidasException.class);
        }

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .isInstanceOfSatisfying(DemasiadosIntentosException.class,
                        e -> assertThat(e.getSegundosEspera()).isEqualTo(900));
    }

    // ------------------------------------------------------------------ envío del código

    @Test
    void enviarCodigoDeUnDesafioPendienteLoDelegaAlServicioDeCorreo() {
        DesafioAutenticacion desafio = desafioPendiente();

        CodigoCorreoService.EnvioPreparado envio = envioPreparado(desafio);
        when(codigoCorreoService.preparar(desafio)).thenReturn(envio);

        service.enviarCodigoCorreo(new DesafioRequest(desafio.getId()));

        verify(codigoCorreoService).entregar(envio);
        verify(codigoCorreoService, never()).anular(any(), any());
    }

    @Test
    void siElProveedorFallaElEnvioSeAnulaYElErrorLlegaAlCliente() {
        DesafioAutenticacion desafio = desafioPendiente();
        CodigoCorreoService.EnvioPreparado envio = envioPreparado(desafio);
        when(codigoCorreoService.preparar(desafio)).thenReturn(envio);
        when(codigoCorreoService.entregar(envio)).thenThrow(new CorreoNoDisponibleException());

        assertThatThrownBy(() -> service.enviarCodigoCorreo(new DesafioRequest(desafio.getId())))
                .isInstanceOf(CorreoNoDisponibleException.class);
        verify(codigoCorreoService).anular(envio, desafio);
    }

    @Test
    void enviarCodigoDeUnDesafioBloqueadoSeRechaza() {
        DesafioAutenticacion desafio = desafioPendiente();
        for (int i = 0; i < 5; i++) {
            desafio.registrarFallo(5);
        }

        assertThatThrownBy(() -> service.enviarCodigoCorreo(new DesafioRequest(desafio.getId())))
                .isInstanceOf(DesafioBloqueadoException.class);
        verifyNoInteractions(codigoCorreoService);
    }

    @Test
    void desafioInexistenteEsInvalido() {
        when(desafios.bloquear("00000000-0000-0000-0000-000000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.enviarCodigoCorreo(
                new DesafioRequest("00000000-0000-0000-0000-000000000000")))
                .isInstanceOf(DesafioInvalidoException.class);
    }

    // ------------------------------------------------------------------ segundo paso: código

    @Test
    void codigoCorrectoSinSesionActivaIniciaSesion() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        LoginResponse emitido = iniciaSesionCon(desafio);

        LoginResponse respuesta = service.verificarSegundoFactor(correo(desafio, CODIGO));

        assertThat(respuesta).isSameAs(emitido);
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.CONSUMIDO);
        assertThat(desafio.getMetodoVerificado()).isEqualTo(MetodoSegundoFactor.CORREO);
        verify(bandejaCorreo).encolarAvisoAcceso(any(Sesion.class), eq(MetodoSegundoFactor.CORREO));
    }

    @Test
    void codigoCorrectoConSesionActivaLanzaSesionActiva() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        SesionResponse activa = new SesionResponse(Plataforma.MOVIL, "Pixel 8", OffsetDateTime.now(reloj),
                OffsetDateTime.now(reloj), OffsetDateTime.now(reloj).plusHours(8));
        when(sesionService.activaDe(20)).thenReturn(Optional.of(activa));

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, CODIGO)))
                .isInstanceOfSatisfying(SesionActivaException.class,
                        e -> assertThat(e.getSesion().plataforma()).isEqualTo(Plataforma.MOVIL));
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.VERIFICADO);
        verify(sesionService, never()).iniciar(any(), any(), any());
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void codigoIncorrectoInformaIntentosRestantes() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, "000000")).thenReturn(false);

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, "000000")))
                .isInstanceOf(CodigoInvalidoException.class)
                .hasMessageContaining("4");
        assertThat(desafio.getIntentosFallidos()).isEqualTo(1);
    }

    @Test
    void quintoFalloBloqueaYElSextoIntentoAunCorrectoSigueBloqueado() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, "000000")).thenReturn(false);
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, "000000")))
                    .isInstanceOf(CodigoInvalidoException.class);
        }
        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, "000000")))
                .isInstanceOf(DesafioBloqueadoException.class);

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, CODIGO)))
                .isInstanceOf(DesafioBloqueadoException.class);
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.BLOQUEADO);
        verify(codigoCorreoService, never()).verificar(desafio, CODIGO);
    }

    @Test
    void desafioVencidoEsInvalido() {
        DesafioAutenticacion desafio = desafioPendiente();
        reloj.avanzar(Duration.ofMinutes(5).plusSeconds(1));

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, CODIGO)))
                .isInstanceOf(DesafioInvalidoException.class);
        verifyNoInteractions(codigoCorreoService);
    }

    @Test
    void desafioYaConsumidoNoSirveOtraVez() {
        DesafioAutenticacion desafio = desafioPendiente();
        desafio.consumir();

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, CODIGO)))
                .isInstanceOf(DesafioInvalidoException.class);
    }

    @Test
    void codigoTotpCorrectoIniciaSesion() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(segundoFactorService.totpActivo(20)).thenReturn(true);
        when(segundoFactorService.verificarTotp(20, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        LoginResponse emitido = iniciaSesionCon(desafio);

        assertThat(service.verificarSegundoFactor(
                new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.TOTP, CODIGO))).isSameAs(emitido);
        assertThat(desafio.getMetodoVerificado()).isEqualTo(MetodoSegundoFactor.TOTP);
        verifyNoInteractions(codigoCorreoService);
        verify(bandejaCorreo).encolarAvisoAcceso(any(Sesion.class), eq(MetodoSegundoFactor.TOTP));
    }

    @Test
    void codigoTotpIncorrectoCuentaComoIntentoFallido() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(segundoFactorService.totpActivo(20)).thenReturn(true);
        when(segundoFactorService.verificarTotp(20, CODIGO)).thenReturn(false);

        assertThatThrownBy(() -> service.verificarSegundoFactor(
                new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.TOTP, CODIGO)))
                .isInstanceOf(CodigoInvalidoException.class);
        assertThat(desafio.getIntentosFallidos()).isEqualTo(1);
    }

    @Test
    void codigoDeRecuperacionCorrectoIniciaSesion() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(segundoFactorService.tieneCodigosRecuperacion(20)).thenReturn(true);
        when(segundoFactorService.usarCodigoRecuperacion(20, "ABCDE-FGHJK")).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        LoginResponse emitido = iniciaSesionCon(desafio);

        assertThat(service.verificarSegundoFactor(new SegundoFactorRequest(desafio.getId(),
                MetodoSegundoFactor.RECUPERACION, "ABCDE-FGHJK"))).isSameAs(emitido);
    }

    @Test
    void metodoRecuperacionSinCodigosNoEstaDisponible() {
        DesafioAutenticacion desafio = desafioPendiente();

        assertThatThrownBy(() -> service.verificarSegundoFactor(
                new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.RECUPERACION, "ABCDE-FGHJK")))
                .isInstanceOf(MetodoNoDisponibleException.class);
    }

    @Test
    void metodoTotpSinActivarNoEstaDisponible() {
        DesafioAutenticacion desafio = desafioPendiente();

        assertThatThrownBy(() -> service.verificarSegundoFactor(
                new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.TOTP, CODIGO)))
                .isInstanceOf(MetodoNoDisponibleException.class);
        assertThat(desafio.getIntentosFallidos()).isZero();
    }

    @Test
    void usuarioDadoDeBajaDuranteElDesafioNoEntra() {
        DesafioAutenticacion desafio = desafioPendiente();
        usuario.setActivo(false);

        assertThatThrownBy(() -> service.verificarSegundoFactor(correo(desafio, CODIGO)))
                .isInstanceOf(UsuarioInactivoException.class);
    }

    // ------------------------------------------------------------------ reemplazo de la sesión activa

    @Test
    void reemplazoConDesafioVerificadoIniciaSesion() {
        DesafioAutenticacion desafio = desafioPendiente();
        desafio.marcarVerificado(MetodoSegundoFactor.CORREO, reloj.instant());
        LoginResponse emitido = iniciaSesionCon(desafio);

        LoginResponse respuesta = service.reemplazarSesion(new DesafioRequest(desafio.getId()));

        assertThat(respuesta).isSameAs(emitido);
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.CONSUMIDO);
    }

    @Test
    void reemplazoConDesafioPendienteEsInvalido() {
        DesafioAutenticacion desafio = desafioPendiente();

        assertThatThrownBy(() -> service.reemplazarSesion(new DesafioRequest(desafio.getId())))
                .isInstanceOf(DesafioInvalidoException.class);
        verify(sesionService, never()).iniciar(any(), any(), any());
    }

    @Test
    void reemplazoDespuesDeDosMinutosEsInvalido() {
        DesafioAutenticacion desafio = desafioPendiente();
        desafio.marcarVerificado(MetodoSegundoFactor.CORREO, reloj.instant());
        reloj.avanzar(Duration.ofMinutes(2).plusSeconds(1));

        assertThatThrownBy(() -> service.reemplazarSesion(new DesafioRequest(desafio.getId())))
                .isInstanceOf(DesafioInvalidoException.class);
        verify(sesionService, never()).iniciar(any(), any(), any());
    }

    @Test
    void reemplazoUsadoNoSirveDosVeces() {
        DesafioAutenticacion desafio = desafioPendiente();
        desafio.marcarVerificado(MetodoSegundoFactor.CORREO, reloj.instant());
        iniciaSesionCon(desafio);
        service.reemplazarSesion(new DesafioRequest(desafio.getId()));

        assertThatThrownBy(() -> service.reemplazarSesion(new DesafioRequest(desafio.getId())))
                .isInstanceOf(DesafioInvalidoException.class);
    }

    // ------------------------------------------------------------------ dispositivo recordado

    /** Medianoche siguiente en la Ciudad de México: el reloj marca las 10:00 del 4 de diciembre allá. */
    private static final OffsetDateTime MEDIANOCHE = OffsetDateTime.parse("2026-12-05T00:00:00-06:00");

    @Test
    void conCorreoYRecordarElClienteRecibeUnaLlave() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        iniciaSesionCon(desafio);
        when(dispositivos.emitir(usuario, Plataforma.WEB, "Chrome en Windows"))
                .thenReturn(new LlaveEmitida("llave-emitida", MEDIANOCHE));

        LoginResponse respuesta = service.verificarSegundoFactor(recordando(desafio, MetodoSegundoFactor.CORREO, CODIGO));

        assertThat(respuesta.token()).isEqualTo("jwt");
        assertThat(respuesta.dispositivo().llave()).isEqualTo("llave-emitida");
        assertThat(respuesta.dispositivo().venceEn()).isEqualTo(14 * 3600);
        verify(bandejaCorreo).encolarAvisoAcceso(any(Sesion.class), eq(MetodoSegundoFactor.CORREO));
    }

    @Test
    void conTotpYRecordarTambienSeEmiteLlave() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(segundoFactorService.totpActivo(20)).thenReturn(true);
        when(segundoFactorService.verificarTotp(20, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        iniciaSesionCon(desafio);
        when(dispositivos.emitir(usuario, Plataforma.WEB, "Chrome en Windows"))
                .thenReturn(new LlaveEmitida("llave-emitida", MEDIANOCHE));

        LoginResponse respuesta = service.verificarSegundoFactor(recordando(desafio, MetodoSegundoFactor.TOTP, CODIGO));

        assertThat(respuesta.dispositivo()).isNotNull();
    }

    @Test
    void sinRecordarNoSeEmiteLlave() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        iniciaSesionCon(desafio);

        LoginResponse respuesta = service.verificarSegundoFactor(correo(desafio, CODIGO));

        assertThat(respuesta.dispositivo()).isNull();
        verifyNoInteractions(dispositivos);
    }

    @Test
    void elEjecutivoNoRecibeLlaveAunqueLaPida() {
        usuario.setRol(Rol.EJECUTIVO);
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        iniciaSesionCon(desafio);

        LoginResponse respuesta = service.verificarSegundoFactor(recordando(desafio, MetodoSegundoFactor.CORREO, CODIGO));

        assertThat(respuesta.dispositivo()).isNull();
        verify(dispositivos, never()).emitir(any(), any(), any());
    }

    @Test
    void conLlaveReconocidaEntraSinAvisoNiLlaveNueva() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(dispositivos.reconoce(usuario, Plataforma.WEB, "llave-guardada")).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.empty());
        LoginResponse emitido = iniciaSesionCon(desafio);

        LoginResponse respuesta = service.verificarSegundoFactor(
                recordando(desafio, MetodoSegundoFactor.DISPOSITIVO, "llave-guardada"));

        assertThat(respuesta).isSameAs(emitido);
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.CONSUMIDO);
        assertThat(desafio.getMetodoVerificado()).isEqualTo(MetodoSegundoFactor.DISPOSITIVO);
        verifyNoInteractions(bandejaCorreo);
        verify(dispositivos, never()).emitir(any(), any(), any());
    }

    @Test
    void conLlaveNoReconocidaResponde422SinGastarIntentos() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(dispositivos.reconoce(usuario, Plataforma.WEB, "llave-vieja")).thenReturn(false);

        assertThatThrownBy(() -> service.verificarSegundoFactor(dispositivo(desafio, "llave-vieja")))
                .isInstanceOfSatisfying(DispositivoNoRecordadoException.class, e -> {
                    assertThat(e.getTipo()).isEqualTo("DISPOSITIVO_NO_RECORDADO");
                    assertThat(e.getMessage())
                            .isEqualTo("Este dispositivo ya no está recordado. Confirma tu identidad con un código.");
                });
        assertThat(desafio.getIntentosFallidos()).isZero();
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.PENDIENTE);
        verify(sesionService, never()).iniciar(any(), any(), any());
    }

    @Test
    void elEjecutivoConLlaveRecibe422() {
        usuario.setRol(Rol.EJECUTIVO);
        DesafioAutenticacion desafio = desafioPendiente();

        assertThatThrownBy(() -> service.verificarSegundoFactor(dispositivo(desafio, "llave-guardada")))
                .isInstanceOf(DispositivoNoRecordadoException.class);
        verify(dispositivos, never()).reconoce(any(), any(), any());
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.PENDIENTE);
    }

    @Test
    void conLlaveYOtraSesionActivaPideReemplazo() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(dispositivos.reconoce(usuario, Plataforma.WEB, "llave-guardada")).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.of(activaEnMovil()));

        assertThatThrownBy(() -> service.verificarSegundoFactor(dispositivo(desafio, "llave-guardada")))
                .isInstanceOf(SesionActivaException.class);
        assertThat(desafio.getEstatus()).isEqualTo(EstatusDesafio.VERIFICADO);
        assertThat(desafio.getMetodoVerificado()).isEqualTo(MetodoSegundoFactor.DISPOSITIVO);
    }

    @Test
    void alReemplazarTrasVerificarConCorreoYRecordarSeEmiteLlave() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(codigoCorreoService.verificar(desafio, CODIGO)).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.of(activaEnMovil()));
        assertThatThrownBy(() -> service.verificarSegundoFactor(recordando(desafio, MetodoSegundoFactor.CORREO, CODIGO)))
                .isInstanceOf(SesionActivaException.class);
        iniciaSesionCon(desafio);
        when(dispositivos.emitir(usuario, Plataforma.WEB, "Chrome en Windows"))
                .thenReturn(new LlaveEmitida("llave-emitida", MEDIANOCHE));

        LoginResponse respuesta = service.reemplazarSesion(new DesafioRequest(desafio.getId()));

        assertThat(respuesta.dispositivo().llave()).isEqualTo("llave-emitida");
    }

    @Test
    void alReemplazarTrasEntrarConLlaveNoHayAvisoNiLlaveNueva() {
        DesafioAutenticacion desafio = desafioPendiente();
        when(dispositivos.reconoce(usuario, Plataforma.WEB, "llave-guardada")).thenReturn(true);
        when(sesionService.activaDe(20)).thenReturn(Optional.of(activaEnMovil()));
        assertThatThrownBy(() -> service.verificarSegundoFactor(
                recordando(desafio, MetodoSegundoFactor.DISPOSITIVO, "llave-guardada")))
                .isInstanceOf(SesionActivaException.class);
        iniciaSesionCon(desafio);

        LoginResponse respuesta = service.reemplazarSesion(new DesafioRequest(desafio.getId()));

        assertThat(respuesta.dispositivo()).isNull();
        verify(dispositivos, never()).emitir(any(), any(), any());
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void elToStringDeLaRespuestaNoMuestraLaLlaveNiElToken() {
        DispositivoRecordadoResponse dispositivo = new DispositivoRecordadoResponse("llave-secreta", 60);
        LoginResponse respuesta = new LoginResponse("jwt-secreto", "Bearer", 900, null, null).conDispositivo(dispositivo);

        assertThat(respuesta.toString()).doesNotContain("llave-secreta").doesNotContain("jwt-secreto");
        assertThat(dispositivo.toString()).doesNotContain("llave-secreta");
    }

    private SesionResponse activaEnMovil() {
        return new SesionResponse(Plataforma.MOVIL, "Pixel 8", OffsetDateTime.now(reloj),
                OffsetDateTime.now(reloj), OffsetDateTime.now(reloj).plusHours(8));
    }

    private static SegundoFactorRequest recordando(DesafioAutenticacion desafio, MetodoSegundoFactor metodo,
                                                   String codigo) {
        return new SegundoFactorRequest(desafio.getId(), metodo, codigo, true);
    }

    private static SegundoFactorRequest dispositivo(DesafioAutenticacion desafio, String llave) {
        return new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.DISPOSITIVO, llave);
    }

    private static CodigoCorreoService.EnvioPreparado envioPreparado(DesafioAutenticacion desafio) {
        return new CodigoCorreoService.EnvioPreparado(7L, desafio.getId(), 20, DatosPrueba.CORREO, "123456", null, null);
    }

    private DesafioAutenticacion desafioPendiente() {
        DesafioAutenticacion desafio = DesafioAutenticacion.crear(usuario, Plataforma.WEB, "Chrome en Windows",
                OffsetDateTime.now(reloj), segundoFactor.vigenciaDesafio());
        lenient().when(desafios.bloquear(desafio.getId())).thenReturn(Optional.of(desafio));
        return desafio;
    }

    private LoginResponse iniciaSesionCon(DesafioAutenticacion desafio) {
        Sesion sesion = Sesion.abrir(usuario, desafio.getPlataforma(), desafio.getDescripcionDispositivo(),
                OffsetDateTime.now(reloj), Duration.ofHours(8));
        when(sesionService.iniciar(usuario, Plataforma.WEB, "Chrome en Windows"))
                .thenReturn(new SesionIniciada(sesion, null));
        LoginResponse emitido = new LoginResponse("jwt", "Bearer", 900, null, null);
        when(sesionService.emitirToken(sesion)).thenReturn(emitido);
        return emitido;
    }

    private static SegundoFactorRequest correo(DesafioAutenticacion desafio, String codigo) {
        return new SegundoFactorRequest(desafio.getId(), MetodoSegundoFactor.CORREO, codigo);
    }
}
