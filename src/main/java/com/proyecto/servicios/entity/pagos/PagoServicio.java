package com.proyecto.servicios.entity.pagos;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.EstatusPago;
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
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Pago de un servicio o recarga con GestoPago. Conserva los parámetros exactos que se enviaron a
 * {@code sendTx.do} porque {@code confirmTx.do} exige repetirlos para conciliar la operación.
 *
 * <p>Las transiciones de estatus se hacen solo con los métodos de esta clase, que impiden resolver
 * dos veces un pago que ya tiene resultado definitivo.</p>
 */
@Entity
@Table(name = "pagos_servicio")
@Getter
@Setter
public class PagoServicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false, updatable = false)
    private Cuenta cuenta;

    /** Dueño del pago (desnormalizado): autorización de consultas e idempotencia por cliente. */
    @Column(name = "cliente_id", nullable = false, updatable = false)
    private Integer clienteId;

    @Column(name = "id_transaccion_proveedor")
    private Long idTransaccionProveedor;

    @CreationTimestamp
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    @UpdateTimestamp
    @Column(name = "fecha_actualizacion", nullable = false)
    private OffsetDateTime fechaActualizacion;

    @Column(name = "fecha_envio", nullable = false, updatable = false)
    private OffsetDateTime fechaEnvio;

    @Column(name = "fecha_resolucion")
    private OffsetDateTime fechaResolucion;

    @Column(name = "fecha_proxima_verificacion")
    private OffsetDateTime fechaProximaVerificacion;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "id_servicio", nullable = false, updatable = false)
    private Integer idServicio;

    @Column(name = "id_producto", nullable = false, updatable = false)
    private Integer idProducto;

    @Column(name = "intentos_verificacion", nullable = false)
    private int intentosVerificacion;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal monto;

    @Column(name = "comision", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal comision;

    @Column(name = "total", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal total;

    @Column(name = "hora_local", nullable = false, length = 14, updatable = false)
    private String horaLocal;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 20)
    private EstatusPago estatus;

    @Column(name = "upc", nullable = false, length = 15, updatable = false)
    private String upc;

    @Column(name = "clave_idempotencia", nullable = false, length = 64, updatable = false)
    private String claveIdempotencia;

    @Column(name = "unidad", nullable = false, length = 25, updatable = false)
    private String unidad;

    /** Valor enviado en {@code telefono}: el número del cliente o el fijo que exige el tipo de producto. */
    @Column(name = "telefono", nullable = false, length = 20, updatable = false)
    private String telefono;

    @Column(name = "referencia", length = 100, updatable = false)
    private String referencia;

    @Column(name = "servicio", nullable = false, length = 150, updatable = false)
    private String servicio;

    @Column(name = "producto", nullable = false, length = 150, updatable = false)
    private String producto;

    @Column(name = "numero_autorizacion", length = 60)
    private String numeroAutorizacion;

    @Column(name = "codigo_respuesta", length = 4)
    private String codigoRespuesta;

    /** Texto del proveedor: uso interno (soporte y aclaraciones), no se devuelve al cliente. */
    @Column(name = "mensaje_respuesta", length = 255)
    private String mensajeRespuesta;

    @Column(name = "pin", length = 250)
    private String pin;

    @Column(name = "instrucciones")
    private String instrucciones;

    public boolean sinResultado() {
        return estatus != null && estatus.sinResultado();
    }

    public void aplicar(String autorizacion, Long idTransaccion, String pinProducto, String instruccionesProducto,
                        RespuestaProveedor respuesta, OffsetDateTime ahora) {
        exigirSinResultado();
        this.estatus = EstatusPago.APLICADO;
        this.numeroAutorizacion = autorizacion;
        this.idTransaccionProveedor = idTransaccion;
        this.pin = pinProducto;
        this.instrucciones = instruccionesProducto;
        this.fechaResolucion = ahora;
        this.fechaProximaVerificacion = null;
        registrarRespuesta(respuesta);
    }

    public void rechazar(RespuestaProveedor respuesta, OffsetDateTime ahora) {
        exigirSinResultado();
        this.estatus = EstatusPago.RECHAZADO;
        this.fechaResolucion = ahora;
        this.fechaProximaVerificacion = null;
        registrarRespuesta(respuesta);
    }

    public void programarVerificacion(OffsetDateTime proximaVerificacion, RespuestaProveedor respuesta) {
        exigirSinResultado();
        this.estatus = EstatusPago.EN_VERIFICACION;
        this.fechaProximaVerificacion = proximaVerificacion;
        registrarRespuesta(respuesta);
    }

    /** Un intento de confirmTx sin resultado concluyente. */
    public void reprogramarVerificacion(OffsetDateTime proximaVerificacion, RespuestaProveedor respuesta) {
        this.intentosVerificacion++;
        programarVerificacion(proximaVerificacion, respuesta);
    }

    public void enviarAConciliacionManual(OffsetDateTime ahora) {
        exigirSinResultado();
        this.estatus = EstatusPago.CONCILIACION_MANUAL;
        this.fechaResolucion = ahora;
        this.fechaProximaVerificacion = null;
    }

    private void registrarRespuesta(RespuestaProveedor respuesta) {
        if (respuesta == null) {
            return;
        }
        if (respuesta.codigo() != null) {
            this.codigoRespuesta = respuesta.codigo();
        }
        if (respuesta.mensaje() != null) {
            this.mensajeRespuesta = respuesta.mensaje();
        }
    }

    private void exigirSinResultado() {
        if (!sinResultado()) {
            throw new IllegalStateException("El pago " + id + " ya tiene resultado definitivo: " + estatus);
        }
    }

    /** Código y texto reportados por el proveedor, recortados al tamaño de las columnas. */
    public record RespuestaProveedor(String codigo, String mensaje) {

        public RespuestaProveedor {
            codigo = recortar(codigo, 4);
            mensaje = recortar(mensaje, 255);
        }

        private static String recortar(String valor, int maximo) {
            if (valor == null) {
                return null;
            }
            String limpio = valor.strip().replaceAll("\\s+", " ");
            return limpio.length() > maximo ? limpio.substring(0, maximo) : limpio;
        }
    }
}
