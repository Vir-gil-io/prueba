package com.proyecto.servicios.repositorys.onboarding;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.model.onboarding.SaldoResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a cuentas. Cuentas por cliente y por estatus (p. ej. cuentas activas) se consultan con
 * {@code findAll(Specification, Pageable)} y los filtros de {@link OnboardingSpecifications}.
 */
@Repository
public interface CuentaRepository extends JpaRepository<Cuenta, Long>, JpaSpecificationExecutor<Cuenta> {

    Optional<Cuenta> findByNumeroCuenta(String numeroCuenta);

    boolean existsByNumeroCuenta(String numeroCuenta);

    List<Cuenta> findByCliente_IdAndEstatusIn(Integer clienteId, Collection<EstatusCuenta> estatus);

    /** Consultar saldo de una cuenta: proyección que solo lee las columnas necesarias. */
    @Query("""
            select new com.proyecto.servicios.model.onboarding.SaldoResponse(c.numeroCuenta, c.saldo, c.estatus)
            from Cuenta c where c.numeroCuenta = :numeroCuenta
            """)
    Optional<SaldoResponse> consultarSaldo(String numeroCuenta);
}
