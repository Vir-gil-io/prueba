package com.proyecto.servicios.entity.seguridad;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EstatusDesafio;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.Persistable;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Segundo paso de un inicio de sesión: lo crea una contraseña correcta y se completa con el segundo
 * factor. Su id (UUID) es lo único que el cliente conoce; el token se emite solo al completarlo.
 */
@Entity
@Table(name = "desafios_autenticacion")
@Getter
@Setter
public class DesafioAutenticacion implements Persistable<String> {

    @Id
    @Column(name = "id", length = 36, updatable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "plataforma", nullable = false, length = 5, updatable = false)
    private Plataforma plataforma;

    @Column(name = "descripcion_dispositivo", length = 60, updatable = false)
    private String descripcionDispositivo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 10)
    private EstatusDesafio estatus;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_verificado", length = 12)
    private MetodoSegundoFactor metodoVerificado;

    /** HMAC del código enviado por correo; {@code null} si no hay uno vigente. */
    @Column(name = "codigo_correo_hmac", length = 44)
    private String codigoCorreoHmac;

    @Column(name = "codigo_correo_expira")
    private OffsetDateTime codigoCorreoExpira;

    @Column(name = "expira_en", nullable = false, updatable = false)
    private OffsetDateTime expiraEn;

    @Column(name = "verificado_en")
    private OffsetDateTime verificadoEn;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    /** El cliente pidió que este dispositivo no vuelva a pedir código hasta la medianoche. */
    @Column(name = "recordar_dispositivo", nullable = false)
    private boolean recordarDispositivo;

    /** El id se asigna aquí, así que Spring Data no puede saber por el id si la fila ya existe. */
    @Transient
    private boolean nuevo;

    public static DesafioAutenticacion crear(Usuario usuario, Plataforma plataforma, String dispositivo,
                                             OffsetDateTime ahora, Duration vigencia) {
        DesafioAutenticacion desafio = new DesafioAutenticacion();
        desafio.id = UUID.randomUUID().toString();
        desafio.usuario = usuario;
        desafio.plataforma = plataforma == null ? Plataforma.WEB : plataforma;
        desafio.descripcionDispositivo = StringUtils.hasText(dispositivo) ? dispositivo.trim() : null;
        desafio.estatus = EstatusDesafio.PENDIENTE;
        desafio.fechaCreacion = ahora;
        desafio.expiraEn = ahora.plus(vigencia);
        desafio.nuevo = true;
        return desafio;
    }

    public boolean vigente(Instant ahora) {
        return ahora.isBefore(expiraEn.toInstant());
    }

    /**
     * Cuenta un código incorrecto.
     *
     * @return intentos que quedan; con 0 el desafío queda BLOQUEADO
     */
    public int registrarFallo(int maxIntentos) {
        intentosFallidos++;
        if (intentosFallidos >= maxIntentos) {
            estatus = EstatusDesafio.BLOQUEADO;
            codigoCorreoHmac = null;
        }
        return Math.max(0, maxIntentos - intentosFallidos);
    }

    public void marcarVerificado(MetodoSegundoFactor metodo, Instant ahora) {
        estatus = EstatusDesafio.VERIFICADO;
        metodoVerificado = metodo;
        verificadoEn = OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC);
        codigoCorreoHmac = null;
    }

    /** {@code true} si el segundo factor se verificó hace menos de {@code ventana} y no se ha usado. */
    public boolean confirmacionVigente(Instant ahora, Duration ventana) {
        return estatus == EstatusDesafio.VERIFICADO && verificadoEn != null
                && ahora.isBefore(verificadoEn.toInstant().plus(ventana));
    }

    /** Al abrir la sesión se emitirá una llave para el dispositivo. */
    public void recordarDispositivo() {
        recordarDispositivo = true;
    }

    public void consumir() {
        estatus = EstatusDesafio.CONSUMIDO;
        codigoCorreoHmac = null;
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
