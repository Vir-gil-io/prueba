package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DesafioAutenticacion;
import com.proyecto.servicios.entity.seguridad.EnvioCodigoCorreo;
import com.proyecto.servicios.model.seguridad.EnvioCodigoResponse;
import com.proyecto.servicios.repositorys.seguridad.EnvioCodigoCorreoRepository;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.correo.PlantillasCorreo;
import com.proyecto.servicios.service.exception.EsperaReenvioException;
import com.proyecto.servicios.service.exception.LimiteEnviosException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Código de verificación por correo: 6 dígitos, válido 5 minutos y de un solo uso. Solo se guarda su
 * HMAC ligado al desafío, así que un código no sirve en otro desafío ni se puede leer de la base.
 * Corre dentro de la transacción de quien lo llama, con el desafío ya bloqueado.
 */
@Slf4j
@Service
public class CodigoCorreoService {

    private static final int DIGITOS = 6;
    private static final Duration VENTANA_LIMITE = Duration.ofHours(1);

    private final EnvioCodigoCorreoRepository envios;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final SecretosSegundoFactor secretos;
    private final GeneradorCodigos generador;
    private final SegundoFactorProperties propiedades;
    private final Clock clock;

    public CodigoCorreoService(EnvioCodigoCorreoRepository envios,
                               NotificadorCorreo notificador,
                               PlantillasCorreo plantillas,
                               SecretosSegundoFactor secretos,
                               GeneradorCodigos generador,
                               SegundoFactorProperties propiedades,
                               Clock clock) {
        this.envios = envios;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.secretos = secretos;
        this.generador = generador;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    /**
     * Genera un código nuevo (el anterior deja de servir) y lo envía. El envío cuenta para los límites
     * solo si el proveedor lo aceptó.
     *
     * @throws EsperaReenvioException si el último envío fue hace menos de la espera configurada
     * @throws LimiteEnviosException  si el usuario ya recibió el máximo de códigos en la última hora
     * @throws com.proyecto.servicios.service.exception.CorreoNoDisponibleException si el proveedor falla
     */
    public EnvioCodigoResponse enviar(DesafioAutenticacion desafio) {
        Usuario usuario = desafio.getUsuario();
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        verificarEspera(usuario.getId(), ahora);
        verificarLimitePorHora(usuario.getId(), ahora);

        String codigo = generador.numerico(DIGITOS);
        desafio.setCodigoCorreoHmac(secretos.hmac(huella(desafio, codigo)));
        desafio.setCodigoCorreoExpira(ahora.plus(propiedades.vigenciaCodigoCorreo()));
        notificador.enviar(plantillas.codigoVerificacion(usuario.getCorreo(), codigo,
                propiedades.vigenciaCodigoCorreo()));
        envios.save(new EnvioCodigoCorreo(usuario.getId(), ahora));
        log.info("Código de verificación enviado al usuario id={}", usuario.getId());
        return new EnvioCodigoResponse(propiedades.esperaReenvio().toSeconds(),
                propiedades.vigenciaCodigoCorreo().toSeconds(), NormalizadorTexto.enmascararCorreo(usuario.getCorreo()));
    }

    /** {@code true} si el código es el último enviado y sigue vigente; al coincidir deja de servir. */
    public boolean verificar(DesafioAutenticacion desafio, String codigo) {
        String guardado = desafio.getCodigoCorreoHmac();
        OffsetDateTime expira = desafio.getCodigoCorreoExpira();
        if (guardado == null || expira == null || codigo == null || !OffsetDateTime.now(clock).isBefore(expira)) {
            return false;
        }
        byte[] recibido = secretos.hmac(huella(desafio, codigo.trim())).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(guardado.getBytes(StandardCharsets.US_ASCII), recibido)) {
            return false;
        }
        desafio.setCodigoCorreoHmac(null);
        return true;
    }

    private void verificarEspera(Integer usuarioId, OffsetDateTime ahora) {
        envios.findFirstByUsuarioIdOrderByFechaEnvioDesc(usuarioId).ifPresent(ultimo -> {
            Duration restante = Duration.between(ahora, ultimo.getFechaEnvio().plus(propiedades.esperaReenvio()));
            if (restante.compareTo(Duration.ZERO) > 0) {
                throw new EsperaReenvioException(segundosHacia(restante));
            }
        });
    }

    private void verificarLimitePorHora(Integer usuarioId, OffsetDateTime ahora) {
        OffsetDateTime desde = ahora.minus(VENTANA_LIMITE);
        if (envios.countByUsuarioIdAndFechaEnvioAfter(usuarioId, desde) >= propiedades.maxEnviosPorHora()) {
            long espera = envios.findFirstByUsuarioIdAndFechaEnvioAfterOrderByFechaEnvioAsc(usuarioId, desde)
                    .map(masAntiguo -> segundosHacia(Duration.between(ahora, masAntiguo.getFechaEnvio().plus(VENTANA_LIMITE))))
                    .orElse(VENTANA_LIMITE.toSeconds());
            log.warn("Usuario id={} alcanzó el límite de códigos por hora", usuarioId);
            throw new LimiteEnviosException(espera);
        }
    }

    private static String huella(DesafioAutenticacion desafio, String codigo) {
        return desafio.getId() + ":" + codigo;
    }

    /** Segundos redondeados hacia arriba, al menos 1. */
    private static long segundosHacia(Duration restante) {
        return Math.max(1, (restante.toMillis() + 999) / 1000);
    }
}
