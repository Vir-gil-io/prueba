package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CorreoDuplicadoException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.exception.UsuarioNoEncontradoException;
import com.proyecto.servicios.service.exception.UsuarioYaRegistradoException;
import com.proyecto.servicios.validacion.PoliticaContrasena;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    /** Costo mínimo de BCrypt para que las pruebas sean rápidas. */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ClienteRepository clienteRepository;

    private UsuarioServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UsuarioServiceImpl(usuarioRepository, clienteRepository, new UsuarioMapper(), passwordEncoder,
                new PoliticaContrasena());
    }

    @Test
    void crearUsuarioGuardaLaContrasenaCifradaConBcryptYUsaElCorreoComoUsuario() {
        Cliente cliente = DatosPrueba.cliente(1);

        UsuarioResponse respuesta = service.crearParaCliente(cliente, DatosPrueba.PASSWORD);

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        Usuario usuario = guardado.getValue();
        assertThat(usuario.getPassword()).isNotEqualTo(DatosPrueba.PASSWORD).startsWith("$2a$").hasSize(60);
        assertThat(passwordEncoder.matches(DatosPrueba.PASSWORD, usuario.getPassword())).isTrue();
        assertThat(usuario.getCorreo()).isEqualTo(DatosPrueba.CORREO);
        assertThat(usuario.isActivo()).isTrue();
        assertThat(respuesta.correo()).isEqualTo(DatosPrueba.CORREO);
    }

    @Test
    void unClienteSoloPuedeTenerUnUsuario() {
        when(usuarioRepository.existsByCliente_Id(1)).thenReturn(true);

        assertThatThrownBy(() -> service.crearParaCliente(DatosPrueba.cliente(1), DatosPrueba.PASSWORD))
                .isInstanceOf(UsuarioYaRegistradoException.class);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void noPuedenExistirDosUsuariosConElMismoCorreo() {
        when(usuarioRepository.existsByCorreo(DatosPrueba.CORREO)).thenReturn(true);

        assertThatThrownBy(() -> service.crearParaCliente(DatosPrueba.cliente(1), DatosPrueba.PASSWORD))
                .isInstanceOf(CorreoDuplicadoException.class);
    }

    @Test
    void contrasenaQueNoCumpleLaPoliticaReportaTodasLasReglas() {
        assertThatThrownBy(() -> service.crearParaCliente(DatosPrueba.cliente(1), "abc"))
                .isInstanceOfSatisfying(ContrasenaInvalidaException.class, e -> assertThat(e.getDetalles())
                        .contains("Debe tener al menos 8 caracteres",
                                "Debe contener al menos una letra mayúscula",
                                "Debe contener al menos un número",
                                "Debe contener al menos un carácter especial"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void agregarUsuarioAClienteDadoDeBajaNoEstaPermitido() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));

        assertThatThrownBy(() -> service.agregar(new AgregarUsuarioRequest(1, DatosPrueba.PASSWORD)))
                .isInstanceOf(ClienteInactivoException.class);
    }

    @Test
    void laBajaDelClienteInactivaSuUsuario() {
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, "hash");
        cliente.darDeBaja(OffsetDateTime.now());
        cliente.setCorreo("nuevo@correo.com");
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.sincronizarConCliente(cliente);

        assertThat(usuario.isActivo()).isFalse();
        assertThat(usuario.getCorreo()).isEqualTo("nuevo@correo.com");
    }

    @Test
    void usuarioDelTokenInactivo() {
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, "hash");
        usuario.setActivo(false);
        when(usuarioRepository.findById(20)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.obtenerUsuarioActivo(20)).isInstanceOf(UsuarioInactivoException.class);
    }

    @Test
    void usuarioDelTokenInexistente() {
        when(usuarioRepository.findById(20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerUsuarioActivo(20)).isInstanceOf(UsuarioNoEncontradoException.class);
    }
}
