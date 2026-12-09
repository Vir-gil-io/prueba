package com.proyecto.servicios.entity.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Código para restablecer la contraseña olvidada. Solo se guarda su HMAC; sirve una vez, mientras no
 * venza y le queden intentos.
 */
@Entity
@Table(name = "recuperaciones_contrasena")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecuperacionContrasena {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Integer usuarioId;

    @Column(name = "codigo_hmac", nullable = false, updatable = false, length = 44)
    private String codigoHmac;

    @Column(name = "fecha_envio", nullable = false, updatable = false)
    private OffsetDateTime fechaEnvio;

    @Column(name = "expira", nullable = false, updatable = false)
    private OffsetDateTime expira;

    @Column(name = "intentos", nullable = false)
    private int intentos;

    @Column(name = "fecha_uso")
    private OffsetDateTime fechaUso;

    public RecuperacionContrasena(String id, Integer usuarioId, String codigoHmac, OffsetDateTime fechaEnvio,
                                  OffsetDateTime expira) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.codigoHmac = codigoHmac;
        this.fechaEnvio = fechaEnvio;
        this.expira = expira;
    }

    /** Sin usar, sin vencer y con intentos disponibles. */
    public boolean vigente(OffsetDateTime ahora, int maxIntentos) {
        return fechaUso == null && intentos < maxIntentos && ahora.isBefore(expira);
    }

    /** Suma un intento fallido y devuelve cuántos quedan (0 si ya no sirve). */
    public int registrarFallo(int maxIntentos) {
        intentos++;
        return Math.max(0, maxIntentos - intentos);
    }

    public void marcarUsada(OffsetDateTime fecha) {
        this.fechaUso = fecha;
    }
}
