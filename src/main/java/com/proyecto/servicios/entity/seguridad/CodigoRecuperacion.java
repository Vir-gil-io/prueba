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

/** Código de recuperación de un solo uso; solo se guarda su HMAC. */
@Entity
@Table(name = "codigos_recuperacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CodigoRecuperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Integer usuarioId;

    @Column(name = "codigo_hmac", nullable = false, length = 44, updatable = false)
    private String codigoHmac;

    @Column(name = "usado_en")
    private OffsetDateTime usadoEn;

    public CodigoRecuperacion(Integer usuarioId, String codigoHmac) {
        this.usuarioId = usuarioId;
        this.codigoHmac = codigoHmac;
    }
}
