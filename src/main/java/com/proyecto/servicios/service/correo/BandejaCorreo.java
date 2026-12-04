package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.TipoNotificacion;
import com.proyecto.servicios.repositorys.notificaciones.NotificacionCorreoRepository;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Deja correos en la bandeja de salida dentro de la transacción del evento que los origina: si el
 * evento se revierte, el correo tampoco sale. El envío lo hace {@link EnvioBandejaCorreo}.
 */
@Slf4j
@Component
public class BandejaCorreo {

    private final NotificacionCorreoRepository repositorio;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public BandejaCorreo(NotificacionCorreoRepository repositorio, UsuarioRepository usuarioRepository, Clock clock) {
        this.repositorio = repositorio;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void encolarAvisoAcceso(Sesion sesion, MetodoSegundoFactor metodo) {
        repositorio.save(NotificacionCorreo.avisoAcceso(sesion, metodo, OffsetDateTime.now(clock)));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void encolarAvisoSeguridad(Usuario usuario, EventoSeguridad evento) {
        repositorio.save(NotificacionCorreo.avisoSeguridad(usuario, evento, OffsetDateTime.now(clock)));
    }

    /**
     * Comprobante de un pago APLICADO, para el usuario del cliente que pagó. Si el pago ya tiene
     * comprobante no hace nada: quien llama tiene bloqueada la fila del pago, así que no hay carrera.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void encolarComprobante(PagoServicio pago) {
        if (repositorio.existsByPagoIdAndTipo(pago.getId(), TipoNotificacion.COMPROBANTE_PAGO)) {
            return;
        }
        usuarioRepository.findByCliente_Id(pago.getClienteId()).ifPresentOrElse(
                usuario -> repositorio.save(NotificacionCorreo.comprobante(pago, usuario, OffsetDateTime.now(clock))),
                () -> log.warn("Pago {}: el cliente no tiene usuario de acceso; no se envía comprobante", pago.getId()));
    }
}
