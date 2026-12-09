package com.proyecto.servicios.entity.seguridad;

import com.proyecto.servicios.entity.onboarding.Usuario;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;

/**
 * Navegador o teléfono donde el cliente verificó su segundo factor y pidió no volver a escribir un
 * código hasta la medianoche. Solo se guarda la huella de la llave; la llave la tiene el dispositivo.
 */
@Entity
@Table(name = "dispositivos_recordados")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DispositivoRecordado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    /** SHA-256 de la llave en hexadecimal. */
    @Column(name = "hash_llave", nullable = false, length = 64, updatable = false)
    private String hashLlave;

    @Enumerated(EnumType.STRING)
    @Column(name = "plataforma", nullable = false, length = 5, updatable = false)
    private Plataforma plataforma;

    @Column(name = "descripcion_dispositivo", length = 60, updatable = false)
    private String descripcionDispositivo;

    @Column(name = "creado", nullable = false, updatable = false)
    private OffsetDateTime creado;

    @Column(name = "vence", nullable = false, updatable = false)
    private OffsetDateTime vence;

    public static DispositivoRecordado crear(Usuario usuario, Plataforma plataforma, String descripcion,
                                             String hashLlave, OffsetDateTime creado, OffsetDateTime vence) {
        DispositivoRecordado dispositivo = new DispositivoRecordado();
        dispositivo.usuario = usuario;
        dispositivo.plataforma = plataforma;
        dispositivo.descripcionDispositivo = StringUtils.hasText(descripcion) ? descripcion.trim() : null;
        dispositivo.hashLlave = hashLlave;
        dispositivo.creado = creado;
        dispositivo.vence = vence;
        return dispositivo;
    }

    /** Sin la huella: no debe acabar en un registro. */
    @Override
    public String toString() {
        return "DispositivoRecordado[id=" + id + ", plataforma=" + plataforma + ", vence=" + vence + "]";
    }
}
