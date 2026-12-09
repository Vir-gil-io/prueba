package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.CodigoRecuperacion;
import com.proyecto.servicios.entity.seguridad.SegundoFactorTotp;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.model.seguridad.CodigoTotpRequest;
import com.proyecto.servicios.model.seguridad.CodigosRecuperacionResponse;
import com.proyecto.servicios.model.seguridad.EnrolamientoTotpResponse;
import com.proyecto.servicios.model.seguridad.ReinicioSegundoFactorRequest;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.CodigoRecuperacionRepository;
import com.proyecto.servicios.repositorys.seguridad.SegundoFactorTotpRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.SegundoFactorService;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CodigoIncorrectoException;
import com.proyecto.servicios.service.exception.TotpNoActivoException;
import com.proyecto.servicios.service.exception.TotpYaActivoException;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.service.seguridad.GeneradorCodigos;
import com.proyecto.servicios.service.seguridad.SecretosSegundoFactor;
import com.proyecto.servicios.service.seguridad.Totp;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base32;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Pattern;

@Slf4j
@Service
public class SegundoFactorServiceImpl implements SegundoFactorService {

    static final String MOTIVO_REINICIO = "SEGUNDO_FACTOR_REINICIADO";
    private static final Pattern RECUPERACION_NORMALIZADA = Pattern.compile("^[A-Z0-9]{10}$");
    private static final int TAMANO_GRUPO = 4;
    /** Prefijo de los fallos de TOTP en {@link ControlIntentosLogin}; no choca con un correo (no lleva ':'). */
    private static final String CLAVE_INTENTOS = "totp:";

    private final SegundoFactorTotpRepository totps;
    private final CodigoRecuperacionRepository codigos;
    private final UsuarioRepository usuarios;
    private final SesionService sesionService;
    private final BandejaCorreo bandejaCorreo;
    private final DispositivoRecordadoService dispositivoRecordadoService;
    private final SecretosSegundoFactor secretos;
    private final GeneradorCodigos generador;
    private final ControlIntentosLogin controlIntentos;
    private final SegundoFactorProperties propiedades;
    private final Clock clock;

    public SegundoFactorServiceImpl(SegundoFactorTotpRepository totps,
                                    CodigoRecuperacionRepository codigos,
                                    UsuarioRepository usuarios,
                                    SesionService sesionService,
                                    BandejaCorreo bandejaCorreo,
                                    DispositivoRecordadoService dispositivoRecordadoService,
                                    SecretosSegundoFactor secretos,
                                    GeneradorCodigos generador,
                                    ControlIntentosLogin controlIntentos,
                                    SegundoFactorProperties propiedades,
                                    Clock clock) {
        this.totps = totps;
        this.codigos = codigos;
        this.usuarios = usuarios;
        this.sesionService = sesionService;
        this.bandejaCorreo = bandejaCorreo;
        this.dispositivoRecordadoService = dispositivoRecordadoService;
        this.secretos = secretos;
        this.generador = generador;
        this.controlIntentos = controlIntentos;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EnrolamientoTotpResponse enrolar(UsuarioAutenticado usuario) {
        byte[] secreto = Totp.nuevoSecreto();
        String cifrado = secretos.cifrar(secreto);
        SegundoFactorTotp totp = totps.bloquear(usuario.usuarioId()).map(existente -> {
            if (existente.isActivo()) {
                throw new TotpYaActivoException();
            }
            existente.reiniciar(cifrado);
            return existente;
        }).orElseGet(() -> SegundoFactorTotp.pendiente(usuario.usuarioId(), cifrado));
        totps.save(totp);
        log.info("Usuario id={} inició la configuración de la app autenticadora", usuario.usuarioId());

        String base32 = new Base32().encodeAsString(secreto);
        String emisor = propiedades.emisorTotp();
        String uri = "otpauth://totp/" + url(emisor + ":" + usuario.correo()) + "?secret=" + base32
                + "&issuer=" + url(emisor) + "&algorithm=SHA1&digits=6&period=" + Totp.PERIODO_SEGUNDOS;
        return new EnrolamientoTotpResponse(uri, enGrupos(base32));
    }

    @Override
    @Transactional
    public CodigosRecuperacionResponse activar(UsuarioAutenticado usuario, CodigoTotpRequest request) {
        SegundoFactorTotp totp = totps.bloquear(usuario.usuarioId()).orElseThrow(() -> new TotpNoActivoException(
                "Primero inicia la configuración de la app autenticadora"));
        if (totp.isActivo()) {
            throw new TotpYaActivoException();
        }
        OptionalLong paso = Totp.verificar(secretos.descifrar(totp.getSecretoCifrado()), request.codigo(),
                clock.instant(), totp.pasoUsado());
        if (paso.isEmpty()) {
            throw new CodigoIncorrectoException();
        }
        totp.activar(paso.getAsLong(), OffsetDateTime.now(clock));
        totps.save(totp);
        log.info("Usuario id={} activó la app autenticadora", usuario.usuarioId());
        avisar(usuario.usuarioId(), EventoSeguridad.TOTP_ACTIVADO);
        return new CodigosRecuperacionResponse(nuevosCodigos(usuario.usuarioId()));
    }

    @Override
    @Transactional
    public void desactivar(UsuarioAutenticado usuario, CodigoTotpRequest request) {
        SegundoFactorTotp totp = totpActivoConfirmado(usuario.usuarioId(), request.codigo());
        totps.delete(totp);
        codigos.borrarDe(usuario.usuarioId());
        log.info("Usuario id={} desactivó la app autenticadora", usuario.usuarioId());
        avisar(usuario.usuarioId(), EventoSeguridad.TOTP_DESACTIVADO);
    }

    @Override
    @Transactional
    public CodigosRecuperacionResponse regenerarCodigos(UsuarioAutenticado usuario, CodigoTotpRequest request) {
        totpActivoConfirmado(usuario.usuarioId(), request.codigo());
        log.info("Usuario id={} generó códigos de recuperación nuevos", usuario.usuarioId());
        avisar(usuario.usuarioId(), EventoSeguridad.CODIGOS_REGENERADOS);
        return new CodigosRecuperacionResponse(nuevosCodigos(usuario.usuarioId()));
    }

    @Override
    @Transactional
    public void reiniciar(ReinicioSegundoFactorRequest request, UsuarioAutenticado ejecutivo) {
        Usuario usuario = usuarios.findByCliente_Id(request.clienteId())
                .orElseThrow(() -> new ClienteNoEncontradoException("id " + request.clienteId() + " y usuario de acceso"));
        totps.deleteById(usuario.getId());
        codigos.borrarDe(usuario.getId());
        sesionService.cerrarTodas(usuario.getId(), MOTIVO_REINICIO);
        dispositivoRecordadoService.olvidarTodos(usuario.getId());
        log.info("Ejecutivo id={} reinició el segundo factor del usuario id={}", ejecutivo.usuarioId(), usuario.getId());
        bandejaCorreo.encolarAvisoSeguridad(usuario, EventoSeguridad.SEGUNDO_FACTOR_REINICIADO);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean totpActivo(Integer usuarioId) {
        return totps.existsByUsuarioIdAndActivoTrue(usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean tieneCodigosRecuperacion(Integer usuarioId) {
        return codigos.existsByUsuarioIdAndUsadoEnIsNull(usuarioId);
    }

    @Override
    @Transactional
    public boolean verificarTotp(Integer usuarioId, String codigo) {
        return totps.bloquear(usuarioId)
                .filter(SegundoFactorTotp::isActivo)
                .map(totp -> aceptar(totp, codigo))
                .orElse(false);
    }

    @Override
    @Transactional
    public boolean usarCodigoRecuperacion(Integer usuarioId, String codigo) {
        String normalizado = GeneradorCodigos.normalizarRecuperacion(codigo);
        if (!RECUPERACION_NORMALIZADA.matcher(normalizado).matches()) {
            return false;
        }
        boolean usado = codigos.marcarUsado(usuarioId, hmacRecuperacion(usuarioId, normalizado),
                OffsetDateTime.now(clock)) == 1;
        if (usado) {
            log.info("Usuario id={} usó un código de recuperación", usuarioId);
            avisar(usuarioId, EventoSeguridad.CODIGO_RECUPERACION_USADO);
        }
        return usado;
    }

    private void avisar(Integer usuarioId, EventoSeguridad evento) {
        bandejaCorreo.encolarAvisoSeguridad(usuarios.getReferenceById(usuarioId), evento);
    }

    /**
     * TOTP activo y confirmado con un código. Los fallos se cuentan por usuario como en el login: con una
     * sesión robada no se puede probar código tras código hasta desactivar la app o sacar códigos nuevos.
     */
    private SegundoFactorTotp totpActivoConfirmado(Integer usuarioId, String codigo) {
        String clave = CLAVE_INTENTOS + usuarioId;
        controlIntentos.verificarPermitido(clave);
        SegundoFactorTotp totp = totps.bloquear(usuarioId).filter(SegundoFactorTotp::isActivo)
                .orElseThrow(TotpNoActivoException::new);
        if (!aceptar(totp, codigo)) {
            controlIntentos.registrarFallo(clave);
            throw new CodigoIncorrectoException();
        }
        controlIntentos.reiniciar(clave);
        return totp;
    }

    private boolean aceptar(SegundoFactorTotp totp, String codigo) {
        OptionalLong paso = Totp.verificar(secretos.descifrar(totp.getSecretoCifrado()), codigo, clock.instant(),
                totp.pasoUsado());
        paso.ifPresent(totp::setUltimoPasoUsado);
        return paso.isPresent();
    }

    /** Borra los códigos anteriores y guarda el HMAC de los nuevos; devuelve los nuevos en claro. */
    private List<String> nuevosCodigos(Integer usuarioId) {
        codigos.borrarDe(usuarioId);
        List<String> enClaro = new ArrayList<>();
        List<CodigoRecuperacion> guardar = new ArrayList<>();
        while (enClaro.size() < propiedades.codigosRecuperacion()) {
            String codigo = generador.recuperacion();
            if (!enClaro.contains(codigo)) {
                enClaro.add(codigo);
                guardar.add(new CodigoRecuperacion(usuarioId,
                        hmacRecuperacion(usuarioId, GeneradorCodigos.normalizarRecuperacion(codigo))));
            }
        }
        codigos.saveAll(guardar);
        return enClaro;
    }

    private String hmacRecuperacion(Integer usuarioId, String normalizado) {
        return secretos.hmac("recuperacion:" + usuarioId + ":" + normalizado);
    }

    private static String url(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String enGrupos(String base32) {
        StringBuilder agrupado = new StringBuilder();
        for (int i = 0; i < base32.length(); i += TAMANO_GRUPO) {
            if (i > 0) {
                agrupado.append(' ');
            }
            agrupado.append(base32, i, Math.min(i + TAMANO_GRUPO, base32.length()));
        }
        return agrupado.toString();
    }
}
