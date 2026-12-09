package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.SegundoFactorProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.model.seguridad.RecuperacionSolicitadaResponse;
import com.proyecto.servicios.model.seguridad.RestablecimientoContrasenaRequest;
import com.proyecto.servicios.model.seguridad.SolicitudRecuperacionRequest;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.security.ControlIntentosLogin;
import com.proyecto.servicios.service.RecuperacionContrasenaService;
import com.proyecto.servicios.service.SesionService;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoIncorrectoException;
import com.proyecto.servicios.service.exception.CodigoRestablecimientoNoVigenteException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.seguridad.CodigoRestablecimientoService;
import com.proyecto.servicios.service.seguridad.CodigoRestablecimientoService.CodigoPreparado;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.tools.NormalizadorTexto;
import com.proyecto.servicios.validacion.PoliticaContrasena;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class RecuperacionContrasenaServiceImpl implements RecuperacionContrasenaService {

    static final String MOTIVO_CIERRE = "CONTRASENA_RESTABLECIDA";

    private final UsuarioRepository usuarioRepository;
    private final CodigoRestablecimientoService codigos;
    private final PoliticaContrasena politicaContrasena;
    private final PasswordEncoder passwordEncoder;
    private final ControlIntentosLogin controlIntentosLogin;
    private final SesionService sesionService;
    private final BandejaCorreo bandejaCorreo;
    private final DispositivoRecordadoService dispositivoRecordadoService;
    private final SegundoFactorProperties propiedades;
    private final TransactionTemplate transacciones;

    public RecuperacionContrasenaServiceImpl(UsuarioRepository usuarioRepository,
                                             CodigoRestablecimientoService codigos,
                                             PoliticaContrasena politicaContrasena,
                                             PasswordEncoder passwordEncoder,
                                             ControlIntentosLogin controlIntentosLogin,
                                             SesionService sesionService,
                                             BandejaCorreo bandejaCorreo,
                                             DispositivoRecordadoService dispositivoRecordadoService,
                                             SegundoFactorProperties propiedades,
                                             PlatformTransactionManager transactionManager) {
        this.usuarioRepository = usuarioRepository;
        this.codigos = codigos;
        this.politicaContrasena = politicaContrasena;
        this.passwordEncoder = passwordEncoder;
        this.controlIntentosLogin = controlIntentosLogin;
        this.sesionService = sesionService;
        this.bandejaCorreo = bandejaCorreo;
        this.dispositivoRecordadoService = dispositivoRecordadoService;
        this.propiedades = propiedades;
        this.transacciones = new TransactionTemplate(transactionManager);
    }

    /** El correo se envía fuera de la transacción; si el proveedor falla, el código se borra. */
    @Override
    public RecuperacionSolicitadaResponse solicitar(SolicitudRecuperacionRequest request) {
        String correo = NormalizadorTexto.correo(request.correo());
        Optional<CodigoPreparado> preparado = transacciones.execute(estado -> usuarioActivo(correo)
                .flatMap(codigos::preparar));
        if (preparado != null && preparado.isPresent()) {
            entregar(preparado.get());
        }
        return new RecuperacionSolicitadaResponse(propiedades.esperaReenvio().toSeconds(),
                codigos.vigencia().toSeconds());
    }

    /** Los intentos fallidos se guardan aunque la respuesta sea un error. */
    @Override
    @Transactional(noRollbackFor = {CodigoRestablecimientoIncorrectoException.class,
            CodigoRestablecimientoNoVigenteException.class})
    public void restablecer(RestablecimientoContrasenaRequest request) {
        List<String> incumplimientos = politicaContrasena.incumplimientos(request.nueva());
        if (!incumplimientos.isEmpty()) {
            throw new ContrasenaInvalidaException("nueva", incumplimientos);
        }
        String correo = NormalizadorTexto.correo(request.correo());
        Usuario usuario = usuarioActivo(correo).orElseThrow(CodigoRestablecimientoNoVigenteException::new);
        codigos.verificar(usuario.getId(), request.codigo());

        usuario.setPassword(passwordEncoder.encode(request.nueva()));
        controlIntentosLogin.reiniciar(correo);
        sesionService.cerrarTodas(usuario.getId(), MOTIVO_CIERRE);
        dispositivoRecordadoService.olvidarTodos(usuario.getId());
        bandejaCorreo.encolarAvisoSeguridad(usuario, EventoSeguridad.CONTRASENA_RESTABLECIDA);
        log.info("Usuario id={} restableció su contraseña", usuario.getId());
    }

    /** Usuario activo con ese correo, con su renglón bloqueado para atender una solicitud a la vez. */
    private Optional<Usuario> usuarioActivo(String correo) {
        return usuarioRepository.findByCorreo(correo)
                .flatMap(usuario -> usuarioRepository.bloquearPorId(usuario.getId()))
                .filter(Usuario::isActivo);
    }

    private void entregar(CodigoPreparado codigo) {
        try {
            codigos.entregar(codigo);
        } catch (RuntimeException e) {
            transacciones.executeWithoutResult(estado -> codigos.anular(codigo));
            throw e;
        }
    }
}
