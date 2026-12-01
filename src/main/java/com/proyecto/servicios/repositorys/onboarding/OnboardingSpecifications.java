package com.proyecto.servicios.repositorys.onboarding;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EstatusCuenta;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;

/**
 * Filtros combinables para las consultas con varios parámetros opcionales. Un valor {@code null}
 * no agrega condición. Todas las condiciones se traducen a parámetros enlazados (sin concatenar SQL).
 */
public final class OnboardingSpecifications {

    private OnboardingSpecifications() {
    }

    public static <T> Specification<T> igual(String atributo, Object valor) {
        return (raiz, consulta, cb) -> valor == null ? null : cb.equal(raiz.get(atributo), valor);
    }

    /** Consultar clientes activos ({@code true}) o dados de baja ({@code false}). */
    public static Specification<Cliente> clienteConEstado(Boolean activo) {
        return igual("activo", activo);
    }

    /** Clientes registrados en un rango de fechas: límite inferior inclusivo. */
    public static Specification<Cliente> registradoDesde(OffsetDateTime desde) {
        return (raiz, consulta, cb) -> desde == null ? null : cb.greaterThanOrEqualTo(raiz.get("fechaRegistro"), desde);
    }

    /** Clientes registrados en un rango de fechas: límite superior exclusivo. */
    public static Specification<Cliente> registradoAntesDe(OffsetDateTime hasta) {
        return (raiz, consulta, cb) -> hasta == null ? null : cb.lessThan(raiz.get("fechaRegistro"), hasta);
    }

    /**
     * Cliente dueño de un número de cuenta: {@code EXISTS (select 1 from cuentas where cliente_id = c.id
     * and numero_cuenta = ?)}. La subconsulta usa el índice único del número de cuenta.
     */
    public static Specification<Cliente> clienteConCuenta(String numeroCuenta) {
        return (raiz, consulta, cb) -> {
            if (numeroCuenta == null) {
                return null;
            }
            Subquery<Integer> cuentas = consulta.subquery(Integer.class);
            Root<Cuenta> cuenta = cuentas.from(Cuenta.class);
            cuentas.select(cb.literal(1)).where(
                    cb.equal(cuenta.get("cliente"), raiz),
                    cb.equal(cuenta.get("numeroCuenta"), numeroCuenta));
            return cb.exists(cuentas);
        };
    }

    public static Specification<Cuenta> cuentaDeCliente(Integer clienteId) {
        return (raiz, consulta, cb) -> clienteId == null ? null : cb.equal(raiz.get("cliente").get("id"), clienteId);
    }

    /** Consultar cuentas activas (estatus ACTIVA) o de cualquier otro estatus. */
    public static Specification<Cuenta> cuentaConEstatus(EstatusCuenta estatus) {
        return igual("estatus", estatus);
    }

    public static Specification<Usuario> usuarioDeCliente(Integer clienteId) {
        return (raiz, consulta, cb) -> clienteId == null ? null : cb.equal(raiz.get("cliente").get("id"), clienteId);
    }
}
