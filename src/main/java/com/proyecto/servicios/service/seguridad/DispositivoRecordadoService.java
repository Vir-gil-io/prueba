package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DispositivoRecordado;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.repositorys.seguridad.DispositivoRecordadoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Llaves de dispositivo recordado. Tras verificar el segundo factor con un código real, el cliente puede
 * pedir que ese navegador o teléfono entre sin código hasta la medianoche (zona horaria del onboarding).
 * La llave son 32 bytes aleatorios; aquí solo se guarda su huella SHA-256, que basta para buscarla
 * porque una llave así no se adivina.
 */
@Slf4j
@Service
public class DispositivoRecordadoService {

    private static final int BYTES_LLAVE = 32;

    private final DispositivoRecordadoRepository repositorio;
    private final ZoneId zona;
    private final Clock clock;
    private final SecureRandom aleatorio = new SecureRandom();

    public DispositivoRecordadoService(DispositivoRecordadoRepository repositorio, OnboardingProperties onboarding,
                                       Clock clock) {
        this.repositorio = repositorio;
        this.zona = onboarding.zona();
        this.clock = clock;
    }

    /** Llave recién emitida: la única vez que existe fuera del dispositivo. */
    public record LlaveEmitida(String llave, OffsetDateTime vence) {
        @Override
        public String toString() {
            return "LlaveEmitida[llave=***, vence=" + vence + "]";
        }
    }

    /** Emite una llave que vence a la medianoche siguiente y borra la anterior de la misma plataforma. */
    @Transactional
    public LlaveEmitida emitir(Usuario usuario, Plataforma plataforma, String descripcion) {
        repositorio.borrarDeUsuarioEnPlataforma(usuario.getId(), plataforma);
        byte[] bytes = new byte[BYTES_LLAVE];
        aleatorio.nextBytes(bytes);
        String llave = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        OffsetDateTime vence = LocalDate.ofInstant(clock.instant(), zona).plusDays(1).atStartOfDay(zona).toOffsetDateTime();
        repositorio.save(DispositivoRecordado.crear(usuario, plataforma, descripcion, huella(llave), ahora, vence));
        log.info("Dispositivo recordado para el usuario id={} en {} hasta {}", usuario.getId(), plataforma, vence);
        return new LlaveEmitida(llave, vence);
    }

    /** {@code true} si la llave es de este usuario y plataforma y no ha vencido. */
    @Transactional(readOnly = true)
    public boolean reconoce(Usuario usuario, Plataforma plataforma, String llave) {
        if (!StringUtils.hasText(llave)) {
            return false;
        }
        return repositorio.findByHashLlave(huella(llave))
                .filter(d -> d.getUsuario().getId().equals(usuario.getId()))
                .filter(d -> d.getPlataforma() == plataforma)
                .filter(d -> d.getVence().toInstant().isAfter(clock.instant()))
                .isPresent();
    }

    /** Borra todas las llaves del usuario: ningún dispositivo entra sin código. */
    @Transactional
    public void olvidarTodos(Integer usuarioId) {
        int borrados = repositorio.borrarDeUsuario(usuarioId);
        if (borrados > 0) {
            log.info("Se olvidaron {} dispositivos recordados del usuario id={}", borrados, usuarioId);
        }
    }

    /** SHA-256 de la llave en hexadecimal en minúsculas. */
    public static String huella(String llave) {
        try {
            byte[] digesto = MessageDigest.getInstance("SHA-256").digest(llave.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digesto);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible", e);
        }
    }
}
