package com.proyecto.servicios.service;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.tools.NormalizadorTexto;
import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.PoliticaContrasena;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Crea al arrancar el primer usuario EJECUTIVO a partir de {@code EJECUTIVO_INICIAL_CORREO} y
 * {@code EJECUTIVO_INICIAL_PASSWORD}. Es la única forma de crear un ejecutivo: el registro público
 * solo crea clientes. No hace nada si ya existe un ejecutivo o si faltan las variables, y un dato
 * inválido se registra en el log sin detener la aplicación (la API de clientes sigue funcionando).
 */
@Slf4j
@Component
public class InicializadorEjecutivo implements ApplicationRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final PoliticaContrasena politicaContrasena;
    private final Validator validator;
    private final SeguridadProperties.EjecutivoInicial ejecutivoInicial;

    public InicializadorEjecutivo(UsuarioRepository usuarioRepository,
                                  PasswordEncoder passwordEncoder,
                                  PoliticaContrasena politicaContrasena,
                                  Validator validator,
                                  SeguridadProperties seguridadProperties) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.politicaContrasena = politicaContrasena;
        this.validator = validator;
        this.ejecutivoInicial = seguridadProperties.ejecutivoInicial();
    }

    @Override
    public void run(ApplicationArguments args) {
        crearSiFalta();
    }

    /** @return {@code true} si se creó el ejecutivo en esta llamada */
    public boolean crearSiFalta() {
        String correo = NormalizadorTexto.correo(ejecutivoInicial.correo());
        String password = ejecutivoInicial.password();
        if (!StringUtils.hasText(correo) || !StringUtils.hasText(password)) {
            log.info("Sin EJECUTIVO_INICIAL_CORREO/EJECUTIVO_INICIAL_PASSWORD: no se crea un ejecutivo inicial");
            return false;
        }
        if (usuarioRepository.existsByRol(Rol.EJECUTIVO)) {
            return false;
        }
        if (!validator.validate(new CorreoEjecutivo(correo)).isEmpty()) {
            log.error("EJECUTIVO_INICIAL_CORREO no es un correo válido: no se crea el ejecutivo inicial");
            return false;
        }
        if (usuarioRepository.existsByCorreo(correo)) {
            log.error("El correo del ejecutivo inicial ya pertenece a otro usuario: no se crea");
            return false;
        }
        List<String> incumplimientos = politicaContrasena.incumplimientos(password);
        if (!incumplimientos.isEmpty()) {
            log.error("EJECUTIVO_INICIAL_PASSWORD no cumple la política de contraseñas ({}): no se crea el ejecutivo",
                    String.join("; ", incumplimientos));
            return false;
        }

        Usuario ejecutivo = new Usuario();
        ejecutivo.setRol(Rol.EJECUTIVO);
        ejecutivo.setCorreo(correo);
        ejecutivo.setPassword(passwordEncoder.encode(password));
        ejecutivo.setActivo(true);
        usuarioRepository.save(ejecutivo);
        log.info("Ejecutivo inicial creado: {}", NormalizadorTexto.enmascararCorreo(correo));
        return true;
    }

    /** El correo del ejecutivo cumple la misma regla que el de los clientes (formato y longitud). */
    private record CorreoEjecutivo(@CorreoElectronico String correo) {
    }
}
