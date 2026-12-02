package com.proyecto.servicios.repositorys.pagos;

import com.proyecto.servicios.entity.pagos.PagoServicio;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;

/** Filtros combinables de la consulta de pagos. Un valor {@code null} no agrega condición. */
public final class PagoSpecifications {

    private PagoSpecifications() {
    }

    /** Siempre se aplica: un cliente solo ve sus propios pagos. */
    public static Specification<PagoServicio> delCliente(Integer clienteId) {
        return (raiz, consulta, cb) -> cb.equal(raiz.get("clienteId"), clienteId);
    }

    public static Specification<PagoServicio> igual(String atributo, Object valor) {
        return (raiz, consulta, cb) -> valor == null ? null : cb.equal(raiz.get(atributo), valor);
    }

    public static Specification<PagoServicio> deCuenta(String numeroCuenta) {
        return (raiz, consulta, cb) -> numeroCuenta == null ? null
                : cb.equal(raiz.get("cuenta").get("numeroCuenta"), numeroCuenta);
    }

    /** Límite inferior inclusivo. */
    public static Specification<PagoServicio> creadoDesde(OffsetDateTime desde) {
        return (raiz, consulta, cb) -> desde == null ? null : cb.greaterThanOrEqualTo(raiz.get("fechaCreacion"), desde);
    }

    /** Límite superior exclusivo. */
    public static Specification<PagoServicio> creadoAntesDe(OffsetDateTime hasta) {
        return (raiz, consulta, cb) -> hasta == null ? null : cb.lessThan(raiz.get("fechaCreacion"), hasta);
    }
}
