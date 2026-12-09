package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.ConsultaUsuariosRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.UsuarioService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.ContrasenaActualIncorrectaException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CorreoDuplicadoException;
import com.proyecto.servicios.service.exception.UsuarioNoEncontradoException;
import com.proyecto.servicios.service.exception.UsuarioYaRegistradoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.tools.NormalizadorTexto;
import com.proyecto.servicios.validacion.PoliticaContrasena;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.igual;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.usuarioDeCliente;

@Slf4j
@Service
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final PoliticaContrasena politicaContrasena;
    private final SesionService sesionService;
    private final ControlIntentosLogin controlIntentosLogin;
    private final BandejaCorreo bandejaCorreo;
    private final DispositivoRecordadoService dispositivoRecordadoService;

    public UsuarioServiceImpl(UsuarioRepository usuarioRepository,
                              ClienteRepository clienteRepository,
                              UsuarioMapper usuarioMapper,
                              PasswordEncoder passwordEncoder,
                              PoliticaContrasena politicaContrasena,
                              SesionService sesionService,
                              ControlIntentosLogin controlIntentosLogin,
                              BandejaCorreo bandejaCorreo,
                              DispositivoRecordadoService dispositivoRecordadoService) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
        this.politicaContrasena = politicaContrasena;
        this.sesionService = sesionService;
        this.controlIntentosLogin = controlIntentosLogin;
        this.bandejaCorreo = bandejaCorreo;
        this.dispositivoRecordadoService = dispositivoRecordadoService;
    }

    @Override
    @Transactional
    public void cambiarContrasena(UsuarioAutenticado autenticado, CambioContrasenaRequest request) {
        Usuario usuario = usuarioRepository.findById(autenticado.usuarioId())
                .orElseThrow(() -> new UsuarioNoEncontradoException("id " + autenticado.usuarioId()));
        String correo = usuario.getCorreo();
        controlIntentosLogin.verificarPermitido(correo);
        if (!passwordEncoder.matches(request.actual(), usuario.getPassword())) {
            controlIntentosLogin.registrarFallo(correo);
            log.warn("Cambio de contraseña rechazado para el usuario id={}: la actual no coincide", usuario.getId());
            throw new ContrasenaActualIncorrectaException();
        }
        if (request.nueva().equals(request.actual())) {
            throw new ValidacionException("La nueva contraseña debe ser distinta de la actual");
        }
        List<String> incumplimientos = politicaContrasena.incumplimientos(request.nueva());
        if (!incumplimientos.isEmpty()) {
            throw new ContrasenaInvalidaException("nueva", incumplimientos);
        }
        usuario.setPassword(passwordEncoder.encode(request.nueva()));
        controlIntentosLogin.reiniciar(correo);
        dispositivoRecordadoService.olvidarTodos(usuario.getId());
        bandejaCorreo.encolarAvisoSeguridad(usuario, EventoSeguridad.CONTRASENA_CAMBIADA);
        log.info("Usuario id={} cambió su contraseña", usuario.getId());
    }

    @Override
    public void validarContrasena(String password) {
        List<String> incumplimientos = politicaContrasena.incumplimientos(password);
        if (!incumplimientos.isEmpty()) {
            throw new ContrasenaInvalidaException(incumplimientos);
        }
    }

    @Override
    @Transactional
    public UsuarioResponse crearParaCliente(Cliente cliente, String password) {
        validarContrasena(password);
        if (usuarioRepository.existsByCliente_Id(cliente.getId())) {
            throw new UsuarioYaRegistradoException();
        }
        if (usuarioRepository.existsByCorreo(cliente.getCorreo())) {
            throw new CorreoDuplicadoException();
        }

        Usuario usuario = new Usuario();
        usuario.setCliente(cliente);
        usuario.setCorreo(cliente.getCorreo());
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setActivo(cliente.isActivo());
        usuarioRepository.save(usuario);

        log.info("Usuario de acceso creado id={} clienteId={}", usuario.getId(), cliente.getId());
        return usuarioMapper.toResponse(usuario);
    }

    @Override
    @Transactional
    public UsuarioResponse agregar(AgregarUsuarioRequest request) {
        Cliente cliente = clienteRepository.findById(request.clienteId())
                .orElseThrow(() -> new ClienteNoEncontradoException("id " + request.clienteId()));
        if (!cliente.isActivo()) {
            throw new ClienteInactivoException("No se puede crear un usuario para un cliente dado de baja");
        }
        return crearParaCliente(cliente, request.password());
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<UsuarioResponse> consultar(ConsultaUsuariosRequest consulta, UsuarioAutenticado solicitante) {
        Specification<Usuario> criterios = Specification
                .<Usuario>where(igual("correo", NormalizadorTexto.correo(consulta.correo())))
                .and(igual("activo", consulta.activo()))
                .and(usuarioDeCliente(consulta.clienteId()))
                .and(usuarioDeCliente(solicitante.clienteVisible()));
        return PaginaResponse.de(
                usuarioRepository.findAll(criterios, consulta.paginacion(Sort.by("id"))),
                usuarioMapper::toResponse);
    }

    @Override
    @Transactional
    public void sincronizarConCliente(Cliente cliente) {
        usuarioRepository.findByCliente_Id(cliente.getId()).ifPresent(usuario -> {
            if (usuario.isActivo() != cliente.isActivo()) {
                log.info("Usuario id={} {} por cambio de estado del cliente id={}",
                        usuario.getId(), cliente.isActivo() ? "reactivado" : "inactivado", cliente.getId());
            }
            usuario.setCorreo(cliente.getCorreo());
            usuario.setActivo(cliente.isActivo());
            if (!cliente.isActivo()) {
                sesionService.cerrarTodas(usuario.getId(), "CLIENTE_INACTIVO");
                dispositivoRecordadoService.olvidarTodos(usuario.getId());
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean correoEnUso(String correo, Integer clienteIdExcluido) {
        return clienteIdExcluido == null
                ? usuarioRepository.existsByCorreo(correo)
                : usuarioRepository.correoUsadoPorOtro(correo, clienteIdExcluido);
    }
}
