package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SesionProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusSesion;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.SesionRepository;
import com.proyecto.servicios.security.JwtAuthenticationFilter;
import com.proyecto.servicios.security.JwtService;
import com.proyecto.servicios.security.SesionInvalidaException;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.exception.UsuarioNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

@Slf4j
@Service
public class SesionServiceImpl implements SesionService {

    private static final Duration VIGENCIA_MINIMA_TOKEN = Duration.ofSeconds(1);

    private final SesionRepository sesionRepository;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final UsuarioMapper usuarioMapper;
    private final SesionProperties propiedades;
    private final Clock clock;

    public SesionServiceImpl(SesionRepository sesionRepository,
                             UsuarioRepository usuarioRepository,
                             JwtService jwtService,
                             UsuarioMapper usuarioMapper,
                             SesionProperties propiedades,
                             Clock clock) {
        this.sesionRepository = sesionRepository;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.usuarioMapper = usuarioMapper;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    @Override
    @Transactional
    public SesionIniciada iniciar(Usuario usuario, Plataforma plataforma, String dispositivo) {
        // Serializa dos inicios simultáneos del mismo usuario (web y móvil al mismo tiempo).
        Usuario bloqueado = usuarioRepository.bloquearPorId(usuario.getId())
                .orElseThrow(() -> new UsuarioNoEncontradoException("id " + usuario.getId()));
        // La entidad pudo cargarse antes del bloqueo: una baja que terminó mientras tanto se lee de la base.
        if (!usuarioRepository.activoPorId(bloqueado.getId()).orElse(false)) {
            throw new UsuarioInactivoException();
        }
        OffsetDateTime ahora = ahora();

        Sesion reemplazada = null;
        Optional<Sesion> anterior = sesionRepository.findByUsuarioActivoId(bloqueado.getId());
        if (anterior.isPresent()) {
            Sesion sesionAnterior = anterior.get();
            String vencimiento = sesionAnterior.motivoVencimiento(ahora, propiedades.inactividad());
            if (vencimiento == null) {
                sesionAnterior.cerrar(EstatusSesion.REEMPLAZADA, "NUEVO_ACCESO", ahora);
                reemplazada = sesionAnterior;
            } else {
                sesionAnterior.cerrar(EstatusSesion.EXPIRADA, vencimiento, ahora);
            }
            // Hibernate inserta antes de actualizar: se libera usuario_activo_id antes de abrir la nueva.
            sesionRepository.saveAndFlush(sesionAnterior);
        }

        Sesion nueva = Sesion.abrir(bloqueado, plataforma == null ? Plataforma.WEB : plataforma, dispositivo, ahora,
                propiedades.duracionMaxima());
        nueva.setSesionReemplazada(reemplazada);
        bloqueado.setUltimoAcceso(ahora);
        Sesion guardada = sesionRepository.save(nueva);
        log.info("Sesión iniciada para el usuario id={} desde {}{}", bloqueado.getId(), nueva.getPlataforma(),
                reemplazada == null ? "" : " (reemplazó la sesión de " + reemplazada.getPlataforma() + ")");
        return new SesionIniciada(guardada, reemplazada);
    }

    @Override
    @Transactional
    public Optional<SesionResponse> activaDe(Integer usuarioId) {
        Optional<Sesion> activa = sesionRepository.findByUsuarioActivoId(usuarioId);
        if (activa.isEmpty()) {
            return Optional.empty();
        }
        Sesion sesion = activa.get();
        OffsetDateTime ahora = ahora();
        String vencimiento = sesion.motivoVencimiento(ahora, propiedades.inactividad());
        if (vencimiento != null) {
            sesion.cerrar(EstatusSesion.EXPIRADA, vencimiento, ahora);
            return Optional.empty();
        }
        return Optional.of(toResponse(sesion));
    }

    @Override
    @Transactional(noRollbackFor = SesionInvalidaException.class)
    public UsuarioAutenticado validarAcceso(Integer usuarioId, String sid, boolean registrarActividad) {
        Sesion sesion = sesionRepository.findBySid(sid)
                .orElseThrow(() -> new SesionInvalidaException(JwtAuthenticationFilter.TOKEN_INVALIDO));
        Usuario usuario = sesion.getUsuario();
        if (!usuario.getId().equals(usuarioId)) {
            throw new SesionInvalidaException(JwtAuthenticationFilter.TOKEN_INVALIDO);
        }
        if (!usuario.isActivo()) {
            throw new UsuarioInactivoException();
        }
        switch (sesion.getEstatus()) {
            case REEMPLAZADA -> throw new SesionInvalidaException(JwtAuthenticationFilter.SESION_REEMPLAZADA);
            case CERRADA -> throw new SesionInvalidaException(JwtAuthenticationFilter.SESION_CERRADA);
            case EXPIRADA -> throw new SesionInvalidaException(JwtAuthenticationFilter.SESION_EXPIRADA);
            case ACTIVA -> verificarVigencia(sesion, registrarActividad);
        }
        return new UsuarioAutenticado(usuario.getId(), usuario.getClienteId(), usuario.getCorreo(), usuario.getRol(),
                sesion.getSid());
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse emitirToken(Sesion sesion) {
        Duration restante = Duration.between(ahora(), sesion.getExpiraMaximo());
        Duration vigencia = restante.compareTo(jwtService.vigencia()) < 0 ? restante : jwtService.vigencia();
        if (vigencia.compareTo(VIGENCIA_MINIMA_TOKEN) < 0) {
            vigencia = VIGENCIA_MINIMA_TOKEN;
        }
        JwtService.TokenGenerado token = jwtService.generar(sesion.getUsuario(), sesion.getSid(), vigencia);
        return new LoginResponse(token.token(), "Bearer", token.expiraEnSegundos(),
                usuarioMapper.toResponse(sesion.getUsuario()), toResponse(sesion));
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse renovar(UsuarioAutenticado usuario) {
        return emitirToken(sesionActivaDe(usuario));
    }

    @Override
    @Transactional(readOnly = true)
    public SesionResponse consultar(UsuarioAutenticado usuario) {
        return toResponse(sesionActivaDe(usuario));
    }

    @Override
    @Transactional
    public void cerrar(UsuarioAutenticado usuario) {
        Sesion sesion = sesionActivaDe(usuario);
        sesion.cerrar(EstatusSesion.CERRADA, "CIERRE_USUARIO", ahora());
        log.info("Sesión cerrada por el usuario id={}", usuario.usuarioId());
    }

    @Override
    @Transactional
    public void cerrarTodas(Integer usuarioId, String motivo) {
        sesionRepository.findByUsuarioActivoId(usuarioId).ifPresent(sesion -> {
            sesion.cerrar(EstatusSesion.CERRADA, motivo, ahora());
            log.info("Sesión del usuario id={} cerrada: {}", usuarioId, motivo);
        });
    }

    private void verificarVigencia(Sesion sesion, boolean registrarActividad) {
        OffsetDateTime ahora = ahora();
        String vencimiento = sesion.motivoVencimiento(ahora, propiedades.inactividad());
        if (vencimiento != null) {
            sesion.cerrar(EstatusSesion.EXPIRADA, vencimiento, ahora);
            throw new SesionInvalidaException(JwtAuthenticationFilter.SESION_EXPIRADA);
        }
        if (registrarActividad && !ahora.isBefore(sesion.getUltimoUso().plus(propiedades.intervaloUltimoUso()))) {
            sesion.setUltimoUso(ahora);
        }
    }

    /** Sesión del token de la petición; el filtro ya la validó, pero pudo cerrarse desde entonces. */
    private Sesion sesionActivaDe(UsuarioAutenticado usuario) {
        return sesionRepository.findBySid(usuario.sesionId())
                .filter(sesion -> sesion.getUsuario().getId().equals(usuario.usuarioId()))
                .filter(Sesion::activa)
                .orElseThrow(() -> new SesionInvalidaException(JwtAuthenticationFilter.SESION_CERRADA));
    }

    private SesionResponse toResponse(Sesion sesion) {
        return new SesionResponse(sesion.getPlataforma(), sesion.getDescripcionDispositivo(), sesion.getFechaInicio(),
                sesion.getUltimoUso(), sesion.getExpiraMaximo());
    }

    private OffsetDateTime ahora() {
        return OffsetDateTime.now(clock);
    }
}
