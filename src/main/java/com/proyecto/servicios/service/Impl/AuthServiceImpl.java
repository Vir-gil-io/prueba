package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.mapper.UsuarioMapper;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.JwtService;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ControlIntentosLogin controlIntentosLogin;
    private final Clock clock;
    /**
     * Hash contra el que se compara cuando el correo no existe, para que la respuesta tarde lo mismo
     * que con un correo registrado y no se pueda averiguar qué correos existen midiendo el tiempo.
     */
    private final String hashFicticio;

    public AuthServiceImpl(UsuarioRepository usuarioRepository,
                           UsuarioMapper usuarioMapper,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService,
                           ControlIntentosLogin controlIntentosLogin,
                           Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.controlIntentosLogin = controlIntentosLogin;
        this.clock = clock;
        this.hashFicticio = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        String correo = NormalizadorTexto.correo(request.correo());
        controlIntentosLogin.verificarPermitido(correo);

        Optional<Usuario> encontrado = usuarioRepository.findByCorreo(correo);
        String hash = encontrado.map(Usuario::getPassword).orElse(hashFicticio);
        boolean contrasenaCorrecta = passwordEncoder.matches(request.password(), hash);
        if (encontrado.isEmpty() || !contrasenaCorrecta) {
            controlIntentosLogin.registrarFallo(correo);
            log.warn("Inicio de sesión rechazado para {}: credenciales inválidas", NormalizadorTexto.enmascararCorreo(correo));
            throw new CredencialesInvalidasException();
        }

        Usuario usuario = encontrado.get();
        if (!usuario.isActivo()) {
            log.warn("Inicio de sesión rechazado para el usuario id={}: usuario inactivo", usuario.getId());
            throw new UsuarioInactivoException();
        }

        controlIntentosLogin.reiniciar(correo);
        usuario.setUltimoAcceso(OffsetDateTime.now(clock));
        JwtService.TokenGenerado token = jwtService.generar(usuario);
        log.info("Inicio de sesión correcto del usuario id={}", usuario.getId());
        return new LoginResponse(token.token(), "Bearer", token.expiraEnSegundos(), usuarioMapper.toResponse(usuario));
    }
}
