package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.JwtService;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String SECRETO = "clave-de-pruebas-de-al-menos-32-bytes!!";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T18:00:00Z"), ZoneOffset.UTC);
    private final SeguridadProperties propiedades = new SeguridadProperties(
            new SeguridadProperties.Jwt(SECRETO, Duration.ofMinutes(60), "pruebas"),
            new SeguridadProperties.Login(3, Duration.ofMinutes(15)),
            new SeguridadProperties.Cors(List.of()),
            4, new SeguridadProperties.EjecutivoInicial("", ""));

    @Mock
    private UsuarioRepository usuarioRepository;

    private JwtService jwtService;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(propiedades, clock);
        service = new AuthServiceImpl(usuarioRepository, new UsuarioMapper(), passwordEncoder, jwtService,
                new ControlIntentosLogin(propiedades, clock), clock);
    }

    @Test
    void loginCorrectoEmiteUnJwtDelUsuarioYRegistraElAcceso() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));

        LoginResponse respuesta = service.login(new LoginRequest(" Juan.Perez@Correo.com ", DatosPrueba.PASSWORD));

        assertThat(respuesta.tipo()).isEqualTo("Bearer");
        assertThat(respuesta.expiraEn()).isEqualTo(3600);
        assertThat(jwtService.obtenerUsuarioId(respuesta.token())).isEqualTo(20);
        assertThat(usuario.getUltimoAcceso()).isNotNull();
    }

    @Test
    void contrasenaIncorrectaSeRechaza() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findByCorreo(DatosPrueba.CORREO)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.login(new LoginRequest(DatosPrueba.CORREO, "Otra#2024")))
                .isInstanceOf(CredencialesInvalidasException.class);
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
