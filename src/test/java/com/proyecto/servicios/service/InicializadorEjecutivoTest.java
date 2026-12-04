package com.proyecto.servicios.service;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.validacion.PoliticaContrasena;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InicializadorEjecutivoTest {

    private static final String CORREO = "Ejecutivo@Banco.test";
    private static final String PASSWORD = "Ejecutivo#2026";

    private static ValidatorFactory fabrica;
    private static Validator validator;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarioRepository;

    @BeforeAll
    static void crearValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validator = fabrica.getValidator();
    }

    @AfterAll
    static void cerrarValidador() {
        fabrica.close();
    }

    private InicializadorEjecutivo inicializador(String correo, String password) {
        SeguridadProperties propiedades = new SeguridadProperties(
                new SeguridadProperties.Jwt("", Duration.ofMinutes(60), "pruebas"),
                new SeguridadProperties.Login(3, Duration.ofMinutes(15)),
                new SeguridadProperties.Cors(List.of()),
                4, new SeguridadProperties.EjecutivoInicial(correo, password));
        return new InicializadorEjecutivo(usuarioRepository, passwordEncoder, new PoliticaContrasena(),
                validator, propiedades);
    }

    @Test
    void creaAlEjecutivoConCorreoNormalizadoYContrasenaCifrada() {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(false);
        when(usuarioRepository.existsByCorreo("ejecutivo@banco.test")).thenReturn(false);

        assertThat(inicializador(CORREO, PASSWORD).crearSiFalta()).isTrue();

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        Usuario ejecutivo = guardado.getValue();
        assertThat(ejecutivo.getRol()).isEqualTo(Rol.EJECUTIVO);
        assertThat(ejecutivo.getCorreo()).isEqualTo("ejecutivo@banco.test");
        assertThat(ejecutivo.getClienteId()).isNull();
        assertThat(ejecutivo.isActivo()).isTrue();
        assertThat(passwordEncoder.matches(PASSWORD, ejecutivo.getPassword())).isTrue();
    }

    @Test
    void sinVariablesNoHaceNada() {
        assertThat(inicializador("", PASSWORD).crearSiFalta()).isFalse();
        assertThat(inicializador(CORREO, " ").crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).existsByRol(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void siYaExisteUnEjecutivoNoCreaOtro() {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(true);

        assertThat(inicializador(CORREO, PASSWORD).crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-arroba", "usuario@localhost", "a b@banco.test"})
    void rechazaUnCorreoConFormatoInvalido(String correo) {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(false);

        assertThat(inicializador(correo, PASSWORD).crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void rechazaUnCorreoDeMasDeCienCaracteres() {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(false);

        assertThat(inicializador("a".repeat(95) + "@banco.test", PASSWORD).crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void noUsaUnCorreoQueYaPerteneceAOtroUsuario() {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(false);
        when(usuarioRepository.existsByCorreo("ejecutivo@banco.test")).thenReturn(true);

        assertThat(inicializador(CORREO, PASSWORD).crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void rechazaUnaContrasenaQueNoCumpleLaPolitica() {
        when(usuarioRepository.existsByRol(Rol.EJECUTIVO)).thenReturn(false);
        when(usuarioRepository.existsByCorreo("ejecutivo@banco.test")).thenReturn(false);

        assertThat(inicializador(CORREO, "debil").crearSiFalta()).isFalse();

        verify(usuarioRepository, never()).save(any());
    }
}
