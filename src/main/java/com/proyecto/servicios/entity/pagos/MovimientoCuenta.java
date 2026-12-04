package com.proyecto.servicios.entity.pagos;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.TipoMovimiento;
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

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Movimiento del saldo de una cuenta: cargo o reintegro por un pago de servicio, o abono de un
 * ejecutivo. Inmutable una vez creado.
 */
@Entity
@Table(name = "movimientos_cuenta")
@Getter
@NoArgsConstructor
public class MovimientoCuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false, updatable = false)
    private Cuenta cuenta;

    /** Pago que originó el cargo o el reintegro; {@code null} en un abono. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id", updatable = false)
    private PagoServicio pago;

    /** Usuario EJECUTIVO que registró el abono; {@code null} en cargos y reintegros. */
    @Column(name = "ejecutivo_id", updatable = false)
    private Integer ejecutivoId;

    @Column(name = "concepto", length = 120, updatable = false)
    private String concepto;

    @Column(name = "clave_idempotencia", length = 64, updatable = false)
    private String claveIdempotencia;

    @CreationTimestamp
    @Column(name = "fecha", nullable = false, updatable = false)
    private OffsetDateTime fecha;

    @Column(name = "monto", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal monto;

    @Column(name = "saldo_resultante", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal saldoResultante;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 15, updatable = false)
    private TipoMovimiento tipo;

    public MovimientoCuenta(Cuenta cuenta, PagoServicio pago, TipoMovimiento tipo, BigDecimal monto) {
        this.cuenta = cuenta;
        this.pago = pago;
        this.tipo = tipo;
        this.monto = monto;
        this.saldoResultante = cuenta.getSaldo();
    }

    /** Abono de un ejecutivo; el saldo de la cuenta ya debe incluir el monto. */
    public static MovimientoCuenta abono(Cuenta cuenta, Integer ejecutivoId, BigDecimal monto, String concepto,
                                        String claveIdempotencia) {
        MovimientoCuenta abono = new MovimientoCuenta(cuenta, null, TipoMovimiento.ABONO, monto);
        abono.ejecutivoId = ejecutivoId;
        abono.concepto = concepto;
        abono.claveIdempotencia = claveIdempotencia;
        return abono;
    }
}
