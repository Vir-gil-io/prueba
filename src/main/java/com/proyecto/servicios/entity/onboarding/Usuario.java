package com.proyecto.servicios.entity.onboarding;

import com.proyecto.servicios.enums.Rol;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

/** Usuario de acceso del cliente. El correo es el nombre de usuario. */
/*
 * DynamicUpdate: un inicio de sesión que solo cambia ultimo_acceso no debe reescribir activo, password ni
 * correo con los valores que leyó antes de bloquear la fila (una baja o un cambio de contraseña simultáneos).
 */
@Entity
@DynamicUpdate
@Table(name = "usuarios")
@Getter
@Setter
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @CreationTimestamp
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    @UpdateTimestamp
    @Column(name = "fecha_actualizacion", nullable = false)
    private OffsetDateTime fechaActualizacion;

    @Column(name = "ultimo_acceso")
    private OffsetDateTime ultimoAcceso;

    /** Cliente titular; {@code null} solo en usuarios {@link Rol#EJECUTIVO}. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", updatable = false, unique = true)
    private Cliente cliente;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 10, updatable = false)
    private Rol rol = Rol.CLIENTE;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "correo", nullable = false, length = 100)
    private String correo;

    /** Hash BCrypt; nunca la contraseña en texto plano. */
    @Column(name = "password", nullable = false, length = 60)
    private String password;

    /** Id del cliente titular sin cargar el proxy LAZY; {@code null} para un ejecutivo. */
    public Integer getClienteId() {
        return cliente == null ? null : cliente.getId();
    }
}
