package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.RecuperacionContrasena;
import com.proyecto.servicios.repositorys.seguridad.RecuperacionContrasenaRepository;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.correo.PlantillasCorreo;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoIncorrectoException;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoNoVigenteException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Código de 6 dígitos para restablecer la contraseña olvidada: vence en 10 minutos, sirve una vez y
 * admite tantos intentos como el segundo factor. Solo se guarda su HMAC ligado al renglón.
 *
 * <p>Igual que el código del inicio de sesión, el envío tiene tres pasos para no retener una conexión
 * mientras el proveedor responde: {@link #preparar} (transacción corta con el usuario bloqueado),
 * {@link #entregar} (sin transacción) y, si el proveedor falla, {@link #anular}.</p>
 */
@Slf4j
@Service
public class CodigoRestablecimientoService {

    static final Duration VIGENCIA = Duration.ofMinutes(10);
    private static final Duration VENTANA_LIMITE = Duration.ofHours(1);
    private static final int DIGITOS = 6;

    private final RecuperacionContrasenaRepository recuperaciones;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final SecretosSegundoFactor secretos;
    private final GeneradorCodigos generador;
    private final SegundoFactorProperties propiedades;
    private final Clock clock;

    public CodigoRestablecimientoService(RecuperacionContrasenaRepository recuperaciones,
                                         NotificadorCorreo notificador,
                                         PlantillasCorreo plantillas,
                                         SecretosSegundoFactor secretos,
                                         GeneradorCodigos generador,
                                         SegundoFactorProperties propiedades,
                                         Clock clock) {
        this.recuperaciones = recuperaciones;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.secretos = secretos;
        this.generador = generador;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    /** Código listo para enviarse; el código en claro solo vive en memoria hasta que se entrega. */
    public record CodigoPreparado(String recuperacionId, Integer usuarioId, String correo, String codigo) {
        @Override
        public String toString() {
            return "CodigoPreparado[recuperacionId=" + recuperacionId + ", usuarioId=" + usuarioId + "]";
        }
    }

    public Duration vigencia() {
        return VIGENCIA;
    }

    /**
     * Paso 1, en la transacción de quien llama y con el usuario bloqueado: genera un código nuevo (el
     * anterior deja de servir) y lo registra. Si el último envío fue hace menos de la espera o ya se
     * enviaron los códigos permitidos por hora, no hace nada: la respuesta al cliente es la misma para
     * no revelar si el correo existe.
     */
    public Optional<CodigoPreparado> preparar(Usuario usuario) {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        boolean enEspera = recuperaciones.findFirstByUsuarioIdOrderByFechaEnvioDesc(usuario.getId())
                .map(ultima -> ahora.isBefore(ultima.getFechaEnvio().plus(propiedades.esperaReenvio())))
                .orElse(false);
        if (enEspera || recuperaciones.countByUsuarioIdAndFechaEnvioAfter(usuario.getId(), ahora.minus(VENTANA_LIMITE))
                >= propiedades.maxEnviosPorHora()) {
            log.warn("Código para restablecer la contraseña no enviado al usuario id={}: límite de envíos",
                    usuario.getId());
            return Optional.empty();
        }
        String id = UUID.randomUUID().toString();
        String codigo = generador.numerico(DIGITOS);
        recuperaciones.save(new RecuperacionContrasena(id, usuario.getId(), secretos.hmac(huella(id, codigo)), ahora,
                ahora.plus(VIGENCIA)));
        return Optional.of(new CodigoPreparado(id, usuario.getId(), usuario.getCorreo(), codigo));
    }

    /**
     * Paso 2, sin transacción: entrega el código al proveedor.
     *
     * @throws com.proyecto.servicios.service.exception.CorreoNoDisponibleException si el proveedor falla
     */
    public void entregar(CodigoPreparado codigo) {
        notificador.enviar(plantillas.codigoRestablecimiento(codigo.correo(), codigo.codigo(), VIGENCIA));
        log.info("Código para restablecer la contraseña enviado al usuario id={}", codigo.usuarioId());
    }

    /** Paso 3, solo si el proveedor falló: el código no existe ni cuenta para los límites. */
    public void anular(CodigoPreparado codigo) {
        recuperaciones.deleteById(codigo.recuperacionId());
        log.warn("El proveedor no aceptó el código para restablecer la contraseña del usuario id={}",
                codigo.usuarioId());
    }

    /**
     * Con el usuario bloqueado: si el código es el último enviado y sigue vigente lo marca como usado;
     * si no coincide, descuenta un intento.
     *
     * @throws CodigoRestablecimientoIncorrectoException si no coincide y aún quedan intentos
     * @throws CodigoRestablecimientoNoVigenteException  si no hay código vigente o se agotaron sus intentos
     */
    public void verificar(Integer usuarioId, String codigo) {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        RecuperacionContrasena ultima = recuperaciones.findFirstByUsuarioIdOrderByFechaEnvioDesc(usuarioId)
                .filter(recuperacion -> recuperacion.vigente(ahora, propiedades.maxIntentos()))
                .orElseThrow(CodigoRestablecimientoNoVigenteException::new);
        byte[] recibido = secretos.hmac(huella(ultima.getId(), codigo.trim())).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(ultima.getCodigoHmac().getBytes(StandardCharsets.US_ASCII), recibido)) {
            int restantes = ultima.registrarFallo(propiedades.maxIntentos());
            log.warn("Código para restablecer la contraseña incorrecto del usuario id={}; quedan {} intentos",
                    usuarioId, restantes);
            if (restantes == 0) {
                throw new CodigoRestablecimientoNoVigenteException();
            }
            throw new CodigoRestablecimientoIncorrectoException(restantes);
        }
        ultima.marcarUsada(ahora);
    }

    private static String huella(String recuperacionId, String codigo) {
        return "restablecimiento:" + recuperacionId + ":" + codigo;
    }
}
