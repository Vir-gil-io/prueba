package com.proyecto.servicios.entity.notificaciones;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EstatusNotificacion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.TipoNotificacion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Correo en la bandeja de salida. Se guarda junto con el evento que lo origina y
 * {@code EnvioBandejaCorreo} lo envía después; el contenido se arma al enviarlo.
 */
@Entity
@Table(name = "notificaciones_correo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificacionCorreo {

    /** Espera antes de cada reintento: 1, 5, 15 y 60 minutos; después, 60 minutos. */
    static final List<Duration> RETRASOS = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5),
            Duration.ofMinutes(15), Duration.ofMinutes(60), Duration.ofMinutes(60));
    private static final int MAX_ERROR = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20, updatable = false)
    private TipoNotificacion tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sesion_id", updatable = false)
    private Sesion sesion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id", updatable = false)
    private PagoServicio pago;

    @Column(name = "detalle", length = 30, updatable = false)
    private String detalle;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 10)
    private EstatusNotificacion estatus;

    @Column(name = "intentos", nullable = false)
    private int intentos;

    @Column(name = "proximo_intento", nullable = false)
    private OffsetDateTime proximoIntento;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    @Column(name = "fecha_envio")
    private OffsetDateTime fechaEnvio;

    @Column(name = "id_mensaje_proveedor", length = 120)
    private String idMensajeProveedor;

    @Column(name = "ultimo_error", length = MAX_ERROR)
    private String ultimoError;

    /** Aviso de un inicio de sesión, listo para enviarse de inmediato. */
    public static NotificacionCorreo avisoAcceso(Sesion sesion, MetodoSegundoFactor metodo, OffsetDateTime ahora) {
        NotificacionCorreo aviso = pendiente(TipoNotificacion.AVISO_ACCESO, sesion.getUsuario(), metodo.name(), ahora);
        aviso.sesion = sesion;
        return aviso;
    }

    /** Aviso de un cambio en la seguridad de la cuenta, listo para enviarse de inmediato. */
    public static NotificacionCorreo avisoSeguridad(Usuario usuario, EventoSeguridad evento, OffsetDateTime ahora) {
        return pendiente(TipoNotificacion.AVISO_SEGURIDAD, usuario, evento.name(), ahora);
    }

    /** Comprobante de un pago aplicado, listo para enviarse de inmediato. */
    public static NotificacionCorreo comprobante(PagoServicio pago, Usuario usuario, OffsetDateTime ahora) {
        NotificacionCorreo comprobante = pendiente(TipoNotificacion.COMPROBANTE_PAGO, usuario, null, ahora);
        comprobante.pago = pago;
        return comprobante;
    }

    private static NotificacionCorreo pendiente(TipoNotificacion tipo, Usuario usuario, String detalle,
                                                OffsetDateTime ahora) {
        NotificacionCorreo notificacion = new NotificacionCorreo();
        notificacion.tipo = tipo;
        notificacion.usuario = usuario;
        notificacion.detalle = detalle;
        notificacion.estatus = EstatusNotificacion.PENDIENTE;
        notificacion.intentos = 0;
        notificacion.proximoIntento = ahora;
        notificacion.fechaCreacion = ahora;
        return notificacion;
    }

    /** Sigue PENDIENTE y ya le toca otro intento. */
    public boolean porEnviar(OffsetDateTime ahora) {
        return estatus == EstatusNotificacion.PENDIENTE && !proximoIntento.isAfter(ahora);
    }

    public void marcarEnviada(String idMensaje, OffsetDateTime ahora) {
        estatus = EstatusNotificacion.ENVIADA;
        idMensajeProveedor = idMensaje;
        fechaEnvio = ahora;
        ultimoError = null;
    }

    /**
     * Cuenta un intento fallido: programa el siguiente con una espera creciente o, al llegar a
     * {@code maxIntentos}, deja el correo FALLIDA.
     */
    public void registrarFallo(String error, OffsetDateTime ahora, int maxIntentos) {
        intentos++;
        ultimoError = error == null || error.length() <= MAX_ERROR ? error : error.substring(0, MAX_ERROR);
        if (intentos >= maxIntentos) {
            estatus = EstatusNotificacion.FALLIDA;
            return;
        }
        proximoIntento = ahora.plus(RETRASOS.get(Math.min(intentos, RETRASOS.size()) - 1));
    }
}
