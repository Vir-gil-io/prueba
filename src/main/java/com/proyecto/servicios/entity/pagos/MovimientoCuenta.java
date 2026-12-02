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

/** Cargo o reintegro del saldo de una cuenta por un pago de servicio. Inmutable una vez creado. */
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pago_id", nullable = false, updatable = false)
    private PagoServicio pago;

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
}
