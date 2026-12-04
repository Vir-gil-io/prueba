package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T18:00:00Z"), ZoneOffset.UTC);
    private final SeguridadProperties propiedades = new SeguridadProperties(
            new SeguridadProperties.Jwt("clave-de-pruebas-de-al-menos-32-bytes!!", Duration.ofMinutes(15), "pruebas"),
            new SeguridadProperties.Login(3, Duration.ofMinutes(15)),
            new SeguridadProperties.Cors(List.of()),
            4, new SeguridadProperties.EjecutivoInicial("", ""));

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private SesionService sesionService;

    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(usuarioRepository, passwordEncoder, sesionService,
                new ControlIntentosLogin(propiedades, clock));
    }

    @Test
    void loginCorrectoAbreLaSesionDelUsuarioYDevuelveSuToken() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));
        Sesion sesion = Sesion.abrir(usuario, Plataforma.MOVIL, "Pixel 8", OffsetDateTime.now(clock), Duration.ofHours(8));
        when(sesionService.iniciar(usuario, Plataforma.MOVIL, "Pixel 8")).thenReturn(new SesionIniciada(sesion, null));
        LoginResponse emitido = new LoginResponse("jwt", "Bearer", 900, null, null);
        when(sesionService.emitirToken(sesion)).thenReturn(emitido);

        LoginResponse respuesta = service.login(
                new LoginRequest(" Juan.Perez@Correo.com ", DatosPrueba.PASSWORD, Plataforma.MOVIL, "Pixel 8"));

        assertThat(respuesta).isSameAs(emitido);
    }

    @Test
    void contrasenaIncorrectaSeRechazaSinAbrirSesion() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, "Otra#2024")))
                .isInstanceOf(CredencialesInvalidasException.class);
        verify(sesionService, never()).iniciar(any(), any(), any());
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
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, passwordEncoder.encode(DatosPrueba.PASSWORD));
        usuario.setActivo(false);
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .isInstanceOf(UsuarioInactivoException.class);
        verify(sesionService, never()).iniciar(any(), any(), any());
    }

    @Test
    void trasVariosFallosElCorreoQuedaBloqueadoAunqueLaContrasenaSeaCorrecta() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));
        LoginRequest incorrecto = new LoginRequest(DatosPrueba.CORREO, "Otra#2024");
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> service.login(incorrecto)).isInstanceOf(CredencialesInvalidasException.class);
        }

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .isInstanceOfSatisfying(DemasiadosIntentosException.class,
                        e -> assertThat(e.getSegundosEspera()).isEqualTo(900));
    }
}
