package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.repositorys.notificaciones.NotificacionCorreoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Envía los correos PENDIENTE de la bandeja de salida. Cada correo se arma en una transacción de
 * lectura y se envía fuera de toda transacción, para no tener una conexión a la base abierta mientras
 * responde el proveedor. Un correo que falla se reintenta más tarde y no detiene a los demás.
 *
 * <p>Si el proveedor aceptó el correo pero no se pudo marcar ENVIADA, se reenviará: un aviso
 * duplicado es preferible a uno perdido.</p>
 */
@Slf4j
@Component
public class EnvioBandejaCorreo {

    static final int LOTE = 20;

    private final NotificacionCorreoRepository repositorio;
    private final NotificadorCorreo notificador;
    private final PlantillasCorreo plantillas;
    private final CorreoProperties propiedades;
    private final TransactionTemplate lectura;
    private final TransactionTemplate escritura;
    private final Clock clock;

    public EnvioBandejaCorreo(NotificacionCorreoRepository repositorio,
                              NotificadorCorreo notificador,
                              PlantillasCorreo plantillas,
                              CorreoProperties propiedades,
                              PlatformTransactionManager transacciones,
                              Clock clock) {
        this.repositorio = repositorio;
        this.notificador = notificador;
        this.plantillas = plantillas;
        this.propiedades = propiedades;
        this.lectura = new TransactionTemplate(transacciones);
        this.lectura.setReadOnly(true);
        this.escritura = new TransactionTemplate(transacciones);
        this.clock = clock;
    }

    /** Envía hasta {@value #LOTE} correos vencidos y devuelve cuántos aceptó el proveedor. */
    public int procesar() {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        List<Long> ids = lectura.execute(estado -> repositorio.idsPorEnviar(ahora, PageRequest.of(0, LOTE)));
        int enviados = 0;
        for (Long id : ids == null ? List.<Long>of() : ids) {
            try {
                if (enviar(id, ahora)) {
                    enviados++;
                }
            } catch (RuntimeException e) {
                log.error("No se pudo procesar el correo id={} de la bandeja: {}", id, e.getClass().getSimpleName());
            }
        }
        return enviados;
    }

    private boolean enviar(Long id, OffsetDateTime ahora) {
        MensajeCorreo mensaje;
        try {
            mensaje = lectura.execute(estado -> repositorio.findById(id)
                    .filter(notificacion -> notificacion.porEnviar(ahora))
                    .map(this::armar)
                    .orElse(null));
        } catch (RuntimeException e) {
            registrarFallo(id, e);
            return false;
        }
        if (mensaje == null) {
            return false;
        }
        String idMensaje;
        try {
            idMensaje = notificador.enviar(mensaje);
        } catch (RuntimeException e) {
            registrarFallo(id, e);
            return false;
        }
        escritura.executeWithoutResult(estado -> repositorio.findById(id)
                .ifPresent(notificacion -> notificacion.marcarEnviada(idMensaje, OffsetDateTime.now(clock))));
        log.info("Correo id={} de la bandeja enviado", id);
        return true;
    }

    private MensajeCorreo armar(NotificacionCorreo notificacion) {
        String destinatario = notificacion.getUsuario().getCorreo();
        return switch (notificacion.getTipo()) {
            case AVISO_ACCESO -> plantillas.avisoAcceso(destinatario, notificacion.getSesion(),
                    MetodoSegundoFactor.valueOf(notificacion.getDetalle()));
            case AVISO_SEGURIDAD -> plantillas.avisoSeguridad(destinatario,
                    EventoSeguridad.valueOf(notificacion.getDetalle()), notificacion.getFechaCreacion());
            case COMPROBANTE_PAGO -> throw new IllegalStateException("El comprobante de pago aún no se envía");
        };
    }

    /** Solo el tipo de error: el mensaje de una excepción puede traer datos del destinatario. */
    private void registrarFallo(Long id, RuntimeException error) {
        String tipo = error.getClass().getSimpleName();
        escritura.executeWithoutResult(estado -> repositorio.findById(id).ifPresent(notificacion -> {
            notificacion.registrarFallo(tipo, OffsetDateTime.now(clock), propiedades.bandeja().maxIntentos());
            log.warn("No se pudo enviar el correo id={} (intento {}): {}", id, notificacion.getIntentos(), tipo);
        }));
    }
}
