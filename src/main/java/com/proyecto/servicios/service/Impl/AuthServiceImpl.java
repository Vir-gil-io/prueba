package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DesafioAutenticacion;
import com.proyecto.servicios.enums.EstatusDesafio;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.DesafioResponse;
import com.proyecto.servicios.model.seguridad.DispositivoRecordadoResponse;
import com.proyecto.servicios.model.seguridad.EnvioCodigoResponse;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.DesafioAutenticacionRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.SegundoFactorService;
import com.proyecto.servicios.service.SesionIniciada;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.CodigoInvalidoException;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.DesafioBloqueadoException;
import com.proyecto.servicios.service.exception.DesafioInvalidoException;
import com.proyecto.servicios.service.exception.DispositivoNoRecordadoException;
import com.proyecto.servicios.service.exception.MetodoNoDisponibleException;
import com.proyecto.servicios.service.exception.SesionActivaException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.seguridad.CodigoCorreoService.EnvioPreparado;
import com.proyecto.servicios.service.seguridad.CodigoCorreoService;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService.LlaveEmitida;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    /**
     * Límite de códigos incorrectos por usuario sumando todos sus desafíos: sin él, quien conoce la
     * contraseña podría abrir desafíos sin fin y probar códigos TOTP por fuerza bruta.
     */
    static final int MAX_FALLOS_SEGUNDO_FACTOR = 10;
    static final Duration VENTANA_FALLOS_SEGUNDO_FACTOR = Duration.ofMinutes(15);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final SesionService sesionService;
    private final ControlIntentosLogin controlIntentosLogin;
    private final DesafioAutenticacionRepository desafios;
    private final CodigoCorreoService codigoCorreoService;
    private final SegundoFactorService segundoFactorService;
    private final DispositivoRecordadoService dispositivoRecordadoService;
    private final BandejaCorreo bandejaCorreo;
    private final SegundoFactorProperties propiedades;
    private final TransactionTemplate transacciones;
    private final Clock clock;
    /**
     * Hash contra el que se compara cuando el correo no existe, para que la respuesta tarde lo mismo
     * que con un correo registrado y no se pueda averiguar qué correos existen midiendo el tiempo.
     */
    private final String hashFicticio;

    public AuthServiceImpl(UsuarioRepository usuarioRepository,
                           PasswordEncoder passwordEncoder,
                           SesionService sesionService,
                           ControlIntentosLogin controlIntentosLogin,
                           DesafioAutenticacionRepository desafios,
                           CodigoCorreoService codigoCorreoService,
                           SegundoFactorService segundoFactorService,
                           DispositivoRecordadoService dispositivoRecordadoService,
                           BandejaCorreo bandejaCorreo,
                           SegundoFactorProperties propiedades,
                           PlatformTransactionManager transactionManager,
                           Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.sesionService = sesionService;
        this.controlIntentosLogin = controlIntentosLogin;
        this.desafios = desafios;
        this.codigoCorreoService = codigoCorreoService;
        this.segundoFactorService = segundoFactorService;
        this.dispositivoRecordadoService = dispositivoRecordadoService;
        this.bandejaCorreo = bandejaCorreo;
        this.propiedades = propiedades;
        this.transacciones = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.hashFicticio = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public DesafioResponse login(LoginRequest request) {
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
        verificarActivo(usuario);
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        verificarLimiteDeFallos(usuario.getId(), ahora);
        controlIntentosLogin.reiniciar(correo);
        DesafioAutenticacion desafio = desafios.save(DesafioAutenticacion.crear(usuario, request.plataforma(),
                request.dispositivo(), ahora, propiedades.vigenciaDesafio()));
        log.info("Contraseña correcta del usuario id={}; falta el segundo factor", usuario.getId());
        return new DesafioResponse(desafio.getId(), metodosDe(usuario.getId()),
                propiedades.vigenciaDesafio().toSeconds(), NormalizadorTexto.enmascararCorreo(usuario.getCorreo()));
    }

    /**
     * Sin transacción alrededor del proveedor: el código se prepara y se reserva en una transacción corta,
     * se entrega sin retener conexión ni bloqueo, y si el proveedor falla otra transacción corta lo anula.
     */
    @Override
    public EnvioCodigoResponse enviarCodigoCorreo(DesafioRequest request) {
        EnvioPreparado envio = transacciones.execute(estado ->
                codigoCorreoService.preparar(desafioPendiente(request.desafio())));
        try {
            return codigoCorreoService.entregar(envio);
        } catch (RuntimeException e) {
            transacciones.executeWithoutResult(estado ->
                    codigoCorreoService.anular(envio, desafios.bloquear(envio.desafioId()).orElse(null)));
            throw e;
        }
    }

    /** Los fallos y el desafío verificado se guardan aunque la respuesta sea un error. */
    @Override
    @Transactional(noRollbackFor = {CodigoInvalidoException.class, DesafioBloqueadoException.class,
            SesionActivaException.class})
    public LoginResponse verificarSegundoFactor(SegundoFactorRequest request) {
        DesafioAutenticacion desafio = desafioPendiente(request.desafio());
        Usuario usuario = desafio.getUsuario();
        // El límite es del usuario, no del desafío: con el usuario bloqueado, los intentos en desafíos
        // distintos se atienden de uno en uno y cada uno ve los fallos de los anteriores.
        usuarioRepository.bloquearPorId(usuario.getId()).orElseThrow(DesafioInvalidoException::new);
        verificarLimiteDeFallos(usuario.getId(), OffsetDateTime.now(clock));
        boolean correcto = switch (request.metodo()) {
            case CORREO -> codigoCorreoService.verificar(desafio, request.codigo());
            case TOTP -> segundoFactorService.totpActivo(usuario.getId())
                    ? segundoFactorService.verificarTotp(usuario.getId(), request.codigo())
                    : noDisponible(request.metodo());
            case RECUPERACION -> segundoFactorService.tieneCodigosRecuperacion(usuario.getId())
                    ? segundoFactorService.usarCodigoRecuperacion(usuario.getId(), request.codigo())
                    : noDisponible(request.metodo());
            case DISPOSITIVO -> dispositivoRecordado(desafio, request.codigo());
        };
        if (!correcto) {
            int restantes = desafio.registrarFallo(propiedades.maxIntentos());
            log.warn("Código de verificación incorrecto del usuario id={}; quedan {} intentos", usuario.getId(), restantes);
            if (restantes == 0) {
                throw new DesafioBloqueadoException();
            }
            throw new CodigoInvalidoException(restantes);
        }

        desafio.marcarVerificado(request.metodo(), clock.instant());
        if (request.pideRecordarDispositivo() && request.metodo() != MetodoSegundoFactor.DISPOSITIVO) {
            desafio.recordarDispositivo();
        }
        Optional<SesionResponse> activa = sesionService.activaDe(usuario.getId());
        if (activa.isPresent()) {
            log.info("Usuario id={} verificado con una sesión activa en {}; falta confirmar el reemplazo",
                    usuario.getId(), activa.get().plataforma());
            throw new SesionActivaException(activa.get());
        }
        return abrirSesion(desafio);
    }

    @Override
    @Transactional
    public LoginResponse reemplazarSesion(DesafioRequest request) {
        DesafioAutenticacion desafio = desafios.bloquear(request.desafio()).orElseThrow(DesafioInvalidoException::new);
        if (!desafio.confirmacionVigente(clock.instant(), propiedades.vigenciaConfirmacionReemplazo())) {
            throw new DesafioInvalidoException();
        }
        verificarActivo(desafio.getUsuario());
        return abrirSesion(desafio);
    }

    /** El correo siempre está disponible; TOTP y recuperación solo si el usuario los activó. */
    private List<MetodoSegundoFactor> metodosDe(Integer usuarioId) {
        List<MetodoSegundoFactor> metodos = new ArrayList<>(List.of(MetodoSegundoFactor.CORREO));
        if (segundoFactorService.totpActivo(usuarioId)) {
            metodos.add(MetodoSegundoFactor.TOTP);
        }
        if (segundoFactorService.tieneCodigosRecuperacion(usuarioId)) {
            metodos.add(MetodoSegundoFactor.RECUPERACION);
        }
        return metodos;
    }

    /**
     * Solo un cliente con una llave vigente de este dispositivo pasa. Una llave que no sirve no cuenta como
     * intento fallido: el dispositivo la borra y sigue con un código.
     */
    private boolean dispositivoRecordado(DesafioAutenticacion desafio, String llave) {
        Usuario usuario = desafio.getUsuario();
        if (usuario.getRol() != Rol.CLIENTE
                || !dispositivoRecordadoService.reconoce(usuario, desafio.getPlataforma(), llave)) {
            log.info("Dispositivo no recordado para el usuario id={} en {}", usuario.getId(), desafio.getPlataforma());
            throw new DispositivoNoRecordadoException();
        }
        return true;
    }

    private static boolean noDisponible(MetodoSegundoFactor metodo) {
        throw new MetodoNoDisponibleException(metodo);
    }

    private LoginResponse abrirSesion(DesafioAutenticacion desafio) {
        desafio.consumir();
        SesionIniciada iniciada = sesionService.iniciar(desafio.getUsuario(), desafio.getPlataforma(),
                desafio.getDescripcionDispositivo());
        MetodoSegundoFactor metodo = desafio.getMetodoVerificado();
        // Entrar con la llave no avisa por correo: el aviso ya salió con el primer ingreso del día.
        if (metodo != MetodoSegundoFactor.DISPOSITIVO) {
            bandejaCorreo.encolarAvisoAcceso(iniciada.sesion(), metodo);
        }
        log.info("Inicio de sesión correcto del usuario id={} con {}", desafio.getUsuario().getId(), metodo);
        LoginResponse respuesta = sesionService.emitirToken(iniciada.sesion());
        if (desafio.isRecordarDispositivo() && metodo != MetodoSegundoFactor.DISPOSITIVO
                && desafio.getUsuario().getRol() == Rol.CLIENTE) {
            LlaveEmitida llave = dispositivoRecordadoService.emitir(desafio.getUsuario(), desafio.getPlataforma(),
                    desafio.getDescripcionDispositivo());
            long venceEn = Math.max(0, Duration.between(clock.instant(), llave.vence().toInstant()).toSeconds());
            respuesta = respuesta.conDispositivo(new DispositivoRecordadoResponse(llave.llave(), venceEn));
        }
        return respuesta;
    }

    /** Desafío bloqueado para esta transacción, pendiente del segundo factor y vigente. */
    private DesafioAutenticacion desafioPendiente(String id) {
        DesafioAutenticacion desafio = desafios.bloquear(id).orElseThrow(DesafioInvalidoException::new);
        if (desafio.getEstatus() == EstatusDesafio.BLOQUEADO) {
            throw new DesafioBloqueadoException();
        }
        if (desafio.getEstatus() != EstatusDesafio.PENDIENTE || !desafio.vigente(clock.instant())) {
            throw new DesafioInvalidoException();
        }
        verificarActivo(desafio.getUsuario());
        return desafio;
    }

    /** @throws DemasiadosIntentosException si el usuario acumula demasiados códigos incorrectos en la ventana */
    private void verificarLimiteDeFallos(Integer usuarioId, OffsetDateTime ahora) {
        if (desafios.sumarIntentosFallidos(usuarioId, ahora.minus(VENTANA_FALLOS_SEGUNDO_FACTOR))
                >= MAX_FALLOS_SEGUNDO_FACTOR) {
            log.warn("Segundo factor rechazado para el usuario id={}: demasiados códigos incorrectos", usuarioId);
            throw new DemasiadosIntentosException(VENTANA_FALLOS_SEGUNDO_FACTOR.toSeconds());
        }
    }

    private static void verificarActivo(Usuario usuario) {
        if (!usuario.isActivo()) {
            log.warn("Inicio de sesión rechazado para el usuario id={}: usuario inactivo", usuario.getId());
            throw new UsuarioInactivoException();
        }
    }
}
