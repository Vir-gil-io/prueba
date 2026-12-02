package com.proyecto.servicios.entity.pagos;

import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.enums.ResultadoInvocacion;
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
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

/**
 * Evidencia de cada solicitud enviada a GestoPago y de su respuesta, que el proveedor exige
 * conservar para revisiones y aclaraciones. No guarda el token, las llaves de cifrado ni el PIN.
 */
@Entity
@Table(name = "bitacora_gestopago")
@Getter
@NoArgsConstructor
public class BitacoraGestoPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pago_id", nullable = false, updatable = false)
    private PagoServicio pago;

    @CreationTimestamp
    @Column(name = "fecha", nullable = false, updatable = false)
    private OffsetDateTime fecha;

    @Column(name = "duracion_ms", nullable = false, updatable = false)
    private int duracionMs;

    @Column(name = "http_status", updatable = false)
    private Integer httpStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "operacion", nullable = false, length = 10, updatable = false)
    private OperacionGestoPago operacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultado", nullable = false, length = 15, updatable = false)
    private ResultadoInvocacion resultado;

    @Column(name = "codigo_respuesta", length = 4, updatable = false)
    private String codigoRespuesta;

    @Column(name = "detalle_error", length = 255, updatable = false)
    private String detalleError;

    @Column(name = "solicitud", nullable = false, updatable = false)
    private String solicitud;

    @Column(name = "respuesta", updatable = false)
    private String respuesta;

    public BitacoraGestoPago(PagoServicio pago, OperacionGestoPago operacion, ResultadoInvocacion resultado,
                             String solicitud, String respuesta, String codigoRespuesta, Integer httpStatus,
                             String detalleError, long duracionMs) {
        this.pago = pago;
        this.operacion = operacion;
        this.resultado = resultado;
        this.solicitud = solicitud;
        this.respuesta = respuesta;
        this.codigoRespuesta = codigoRespuesta == null || codigoRespuesta.length() <= 4 ? codigoRespuesta : codigoRespuesta.substring(0, 4);
        this.httpStatus = httpStatus;
        this.detalleError = detalleError == null || detalleError.length() <= 255 ? detalleError : detalleError.substring(0, 255);
        this.duracionMs = (int) Math.min(Math.max(duracionMs, 0), Integer.MAX_VALUE);
    }
}
