package com.proyecto.servicios.entity.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

import java.time.OffsetDateTime;

/** App autenticadora del usuario. El secreto solo existe cifrado. */
@Entity
@Table(name = "segundo_factor_totp")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SegundoFactorTotp implements Persistable<Integer> {

    @Id
    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "secreto_cifrado", nullable = false, length = 120)
    private String secretoCifrado;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    /** Último paso de 30 s aceptado; un código de ese paso o anterior ya no sirve. */
    @Column(name = "ultimo_paso_usado")
    private Long ultimoPasoUsado;

    @Column(name = "fecha_activacion")
    private OffsetDateTime fechaActivacion;

    @Transient
    private boolean nuevo;

    /** Enrolamiento sin confirmar: el usuario aún no prueba que escaneó el código QR. */
    public static SegundoFactorTotp pendiente(Integer usuarioId, String secretoCifrado) {
        SegundoFactorTotp totp = new SegundoFactorTotp();
        totp.usuarioId = usuarioId;
        totp.nuevo = true;
        totp.reiniciar(secretoCifrado);
        return totp;
    }

    /** Cambia el secreto de un enrolamiento que no se confirmó. */
    public void reiniciar(String secretoCifrado) {
        this.secretoCifrado = secretoCifrado;
        this.activo = false;
        this.ultimoPasoUsado = null;
        this.fechaActivacion = null;
    }

    public void activar(long paso, OffsetDateTime ahora) {
        this.activo = true;
        this.ultimoPasoUsado = paso;
        this.fechaActivacion = ahora;
    }

    /** Último paso usado, o -1 si ninguno. */
    public long pasoUsado() {
        return ultimoPasoUsado == null ? -1 : ultimoPasoUsado;
    }

    @Override
    public Integer getId() {
        return usuarioId;
    }

    @Override
    public boolean isNew() {
        return nuevo;
    }

    @PostLoad
    @PostPersist
    void marcarGuardado() {
        nuevo = false;
    }
}
