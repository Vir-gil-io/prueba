package com.proyecto.servicios.entity.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/** Código de verificación enviado con éxito; sirve para limitar los reenvíos por usuario. */
@Entity
@Table(name = "envios_codigo_correo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EnvioCodigoCorreo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Integer usuarioId;

    @Column(name = "fecha_envio", nullable = false, updatable = false)
    private OffsetDateTime fechaEnvio;

    public EnvioCodigoCorreo(Integer usuarioId, OffsetDateTime fechaEnvio) {
        this.usuarioId = usuarioId;
        this.fechaEnvio = fechaEnvio;
    }
}
