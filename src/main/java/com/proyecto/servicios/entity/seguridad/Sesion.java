package com.proyecto.servicios.entity.seguridad;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EstatusSesion;
import com.proyecto.servicios.enums.Plataforma;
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
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Sesión de un usuario. El JWT lleva su {@code sid}; el filtro de seguridad la consulta en cada
 * petición, así que cerrarla o reemplazarla deja sin acceso al dispositivo de inmediato.
 *
 * <p>{@link DynamicUpdate}: cada UPDATE escribe solo las columnas que cambiaron. Así, una petición que
 * solo registra actividad ({@code ultimo_uso}) no devuelve a ACTIVA una sesión que otra transacción cerró
 * mientras tanto.</p>
 */
@Entity
@DynamicUpdate
@Table(name = "sesiones")
@Getter
@Setter
public class Sesion {

    public static final String MOTIVO_INACTIVIDAD = "INACTIVIDAD";
    public static final String MOTIVO_DURACION_MAXIMA = "DURACION_MAXIMA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "sid", nullable = false, length = 36, updatable = false)
    private String sid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    /** Id del usuario mientras la sesión está ACTIVA; {@code null} después (UNIQUE en la base). */
    @Column(name = "usuario_activo_id")
    private Integer usuarioActivoId;

    @Enumerated(EnumType.STRING)
    @Column(name = "plataforma", nullable = false, length = 5, updatable = false)
    private Plataforma plataforma;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 12)
    private EstatusSesion estatus;

    @Column(name = "motivo_cierre", length = 30)
    private String motivoCierre;

    @Column(name = "descripcion_dispositivo", length = 60, updatable = false)
    private String descripcionDispositivo;

    /** Sesión que esta cerró al iniciarse desde otro dispositivo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sesion_reemplazada_id", updatable = false)
    private Sesion sesionReemplazada;

    @Column(name = "fecha_inicio", nullable = false, updatable = false)
    private OffsetDateTime fechaInicio;

    @Column(name = "ultimo_uso", nullable = false)
    private OffsetDateTime ultimoUso;

    @Column(name = "expira_maximo", nullable = false)
    private OffsetDateTime expiraMaximo;

    @Column(name = "fecha_cierre")
    private OffsetDateTime fechaCierre;

    /** Crea una sesión ACTIVA con un {@code sid} aleatorio. */
    public static Sesion abrir(Usuario usuario, Plataforma plataforma, String dispositivo, OffsetDateTime ahora,
                               Duration duracionMaxima) {
        Sesion sesion = new Sesion();
        sesion.sid = UUID.randomUUID().toString();
        sesion.usuario = usuario;
        sesion.usuarioActivoId = usuario.getId();
        sesion.plataforma = plataforma;
        sesion.estatus = EstatusSesion.ACTIVA;
        sesion.descripcionDispositivo = dispositivo;
        sesion.fechaInicio = ahora;
        sesion.ultimoUso = ahora;
        sesion.expiraMaximo = ahora.plus(duracionMaxima);
        return sesion;
    }

    public boolean activa() {
        return estatus == EstatusSesion.ACTIVA;
    }

    /**
     * Motivo por el que una sesión activa ya venció, o {@code null} si sigue vigente.
     *
     * @param inactividad tiempo máximo sin uso
     */
    public String motivoVencimiento(OffsetDateTime ahora, Duration inactividad) {
        if (!ahora.isBefore(expiraMaximo)) {
            return MOTIVO_DURACION_MAXIMA;
        }
        if (ahora.isAfter(ultimoUso.plus(inactividad))) {
            return MOTIVO_INACTIVIDAD;
        }
        return null;
    }

    /** Cierra la sesión y libera el lugar de sesión activa del usuario. */
    public void cerrar(EstatusSesion nuevoEstatus, String motivo, OffsetDateTime ahora) {
        this.estatus = nuevoEstatus;
        this.motivoCierre = motivo;
        this.fechaCierre = ahora;
        this.usuarioActivoId = null;
    }
}
