package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final SesionService sesionService;
    private final ControlIntentosLogin controlIntentosLogin;
    /**
     * Hash contra el que se compara cuando el correo no existe, para que la respuesta tarde lo mismo
     * que con un correo registrado y no se pueda averiguar qué correos existen midiendo el tiempo.
     */
    private final String hashFicticio;

    public AuthServiceImpl(UsuarioRepository usuarioRepository,
                           PasswordEncoder passwordEncoder,
                           SesionService sesionService,
                           ControlIntentosLogin controlIntentosLogin) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.sesionService = sesionService;
        this.controlIntentosLogin = controlIntentosLogin;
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
        SesionIniciada iniciada = sesionService.iniciar(usuario, request.plataforma(), request.dispositivo());
        log.info("Inicio de sesión correcto del usuario id={}", usuario.getId());
        return sesionService.emitirToken(iniciada.sesion());
    }
}
