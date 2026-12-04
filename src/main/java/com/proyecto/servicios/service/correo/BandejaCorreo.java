package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.repositorys.notificaciones.NotificacionCorreoRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Deja correos en la bandeja de salida dentro de la transacción del evento que los origina: si el
 * evento se revierte, el correo tampoco sale. El envío lo hace {@link EnvioBandejaCorreo}.
 */
@Component
public class BandejaCorreo {

    private final NotificacionCorreoRepository repositorio;
    private final Clock clock;

    public BandejaCorreo(NotificacionCorreoRepository repositorio, Clock clock) {
        this.repositorio = repositorio;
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
}
