package com.proyecto.servicios.repositorys.pagos;

import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.enums.TipoMovimiento;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;

/** Filtros combinables de la consulta de movimientos. Un valor {@code null} no agrega condición. */
public final class MovimientoSpecifications {

    private MovimientoSpecifications() {
    }

    /** Movimientos de las cuentas de un cliente; {@code null} (ejecutivo) no filtra. */
    public static Specification<MovimientoCuenta> deCliente(Integer clienteId) {
        return (raiz, consulta, cb) -> clienteId == null ? null
                : cb.equal(raiz.get("cuenta").get("cliente").get("id"), clienteId);
    }

    public static Specification<MovimientoCuenta> deCuenta(String numeroCuenta) {
        return (raiz, consulta, cb) -> numeroCuenta == null ? null
                : cb.equal(raiz.get("cuenta").get("numeroCuenta"), numeroCuenta);
    }

    public static Specification<MovimientoCuenta> deTipo(TipoMovimiento tipo) {
        return (raiz, consulta, cb) -> tipo == null ? null : cb.equal(raiz.get("tipo"), tipo);
    }

    /** Límite inferior inclusivo. */
    public static Specification<MovimientoCuenta> desde(OffsetDateTime desde) {
        return (raiz, consulta, cb) -> desde == null ? null : cb.greaterThanOrEqualTo(raiz.get("fecha"), desde);
    }

    /** Límite superior exclusivo. */
    public static Specification<MovimientoCuenta> antesDe(OffsetDateTime hasta) {
        return (raiz, consulta, cb) -> hasta == null ? null : cb.lessThan(raiz.get("fecha"), hasta);
    }
}
