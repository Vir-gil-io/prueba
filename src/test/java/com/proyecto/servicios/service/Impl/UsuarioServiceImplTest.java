package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ContrasenaActualIncorrectaException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CorreoDuplicadoException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.UsuarioYaRegistradoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    /** Costo mínimo de BCrypt para que las pruebas sean rápidas. */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private SesionService sesionService;
    @Mock
    private ControlIntentosLogin controlIntentosLogin;
    @Mock
    private BandejaCorreo bandejaCorreo;
    @Mock
    private DispositivoRecordadoService dispositivos;

    private UsuarioServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UsuarioServiceImpl(usuarioRepository, clienteRepository, new UsuarioMapper(), passwordEncoder,
                new PoliticaContrasena(), sesionService, controlIntentosLogin, bandejaCorreo, dispositivos);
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
        verify(sesionService).cerrarTodas(20, "CLIENTE_INACTIVO");
    }

    @Test
    void inactivarAlClienteOlvidaLosDispositivos() {
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, "hash");
        cliente.darDeBaja(OffsetDateTime.now());
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.sincronizarConCliente(cliente);

        verify(dispositivos).olvidarTodos(20);
    }

    @Test
    void reactivarAlClienteNoLlamaAOlvidar() {
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, "hash");
        usuario.setActivo(false);
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.sincronizarConCliente(cliente);

        assertThat(usuario.isActivo()).isTrue();
        verifyNoInteractions(dispositivos);
    }

    @Test
    void cambiarElCorreoDeUnClienteActivoNoCierraSuSesion() {
        Cliente cliente = DatosPrueba.cliente(1);
        Usuario usuario = DatosPrueba.usuario(cliente, "hash");
        cliente.setCorreo("nuevo@correo.com");
        when(usuarioRepository.findByCliente_Id(1)).thenReturn(Optional.of(usuario));

        service.sincronizarConCliente(cliente);

        assertThat(usuario.getCorreo()).isEqualTo("nuevo@correo.com");
        verify(sesionService, never()).cerrarTodas(any(), any());
    }

    // ------------------------------------------------------------------ cambio de contraseña

    private static final UsuarioAutenticado AUTENTICADO =
            new UsuarioAutenticado(20, 1, DatosPrueba.CORREO, Rol.CLIENTE, "sid");
    private static final String NUEVA = "Nueva#Clave2026";

    @Test
    void contrasenaActualIncorrectaLanza422YCuentaElFallo() {
        Usuario usuario = usuarioConContrasena();

        assertThatThrownBy(() -> service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest("Otra#Clave99", NUEVA)))
                .isInstanceOf(ContrasenaActualIncorrectaException.class)
                .hasFieldOrPropertyWithValue("tipo", "CONTRASENA_ACTUAL_INCORRECTA");
        verify(controlIntentosLogin).verificarPermitido(DatosPrueba.CORREO);
        verify(controlIntentosLogin).registrarFallo(DatosPrueba.CORREO);
        assertThat(passwordEncoder.matches(DatosPrueba.PASSWORD, usuario.getPassword())).isTrue();
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void conDemasiadosIntentosNoSeComparaLaContrasena() {
        usuarioConContrasena();
        doThrow(new DemasiadosIntentosException(60)).when(controlIntentosLogin).verificarPermitido(DatosPrueba.CORREO);

        assertThatThrownBy(() -> service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest(DatosPrueba.PASSWORD, NUEVA)))
                .isInstanceOf(DemasiadosIntentosException.class);
        verify(controlIntentosLogin, never()).registrarFallo(any());
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void nuevaQueNoCumpleLaPoliticaLanzaContrasenaInvalida() {
        usuarioConContrasena();

        assertThatThrownBy(() -> service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest(DatosPrueba.PASSWORD, "corta")))
                .isInstanceOfSatisfying(ContrasenaInvalidaException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("nueva"));
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void nuevaIgualALaActualLanzaValidacion() {
        usuarioConContrasena();

        assertThatThrownBy(() -> service.cambiarContrasena(AUTENTICADO,
                new CambioContrasenaRequest(DatosPrueba.PASSWORD, DatosPrueba.PASSWORD)))
                .isInstanceOf(ValidacionException.class)
                .hasMessage("La nueva contraseña debe ser distinta de la actual");
        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void cambiarLaContrasenaOlvidaLosDispositivos() {
        usuarioConContrasena();

        service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest(DatosPrueba.PASSWORD, NUEVA));

        verify(dispositivos).olvidarTodos(20);
    }

    @Test
    void unaContrasenaActualIncorrectaNoOlvidaLosDispositivos() {
        usuarioConContrasena();

        assertThatThrownBy(() -> service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest("Otra#Clave2026", NUEVA)))
                .isInstanceOf(ContrasenaActualIncorrectaException.class);
        verifyNoInteractions(dispositivos);
    }

    @Test
    void cambioCorrectoGuardaElNuevoHashYEncolaAviso() {
        Usuario usuario = usuarioConContrasena();

        service.cambiarContrasena(AUTENTICADO, new CambioContrasenaRequest(DatosPrueba.PASSWORD, NUEVA));

        assertThat(passwordEncoder.matches(NUEVA, usuario.getPassword())).isTrue();
        verify(bandejaCorreo).encolarAvisoSeguridad(usuario, EventoSeguridad.CONTRASENA_CAMBIADA);
        verify(controlIntentosLogin).reiniciar(DatosPrueba.CORREO);
    }

    @Test
    void cambioContrasenaRequestNoMuestraLasContrasenas() {
        assertThat(new CambioContrasenaRequest(DatosPrueba.PASSWORD, NUEVA).toString())
                .doesNotContain(DatosPrueba.PASSWORD).doesNotContain(NUEVA);
    }

    private Usuario usuarioConContrasena() {
        Usuario usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), passwordEncoder.encode(DatosPrueba.PASSWORD));
        when(usuarioRepository.findById(20)).thenReturn(Optional.of(usuario));
        return usuario;
    }
}
