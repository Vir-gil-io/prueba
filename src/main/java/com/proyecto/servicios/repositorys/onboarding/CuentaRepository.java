package com.proyecto.servicios.repositorys.onboarding;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    /**
     * Bloquea la fila de la cuenta ({@code SELECT ... FOR UPDATE}) hasta el fin de la transacción:
     * dos operaciones simultáneas sobre la misma cuenta se serializan y el saldo nunca se lee viejo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.numeroCuenta = :numeroCuenta")
    Optional<Cuenta> bloquearPorNumeroCuenta(@Param("numeroCuenta") String numeroCuenta);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.id = :id")
    Optional<Cuenta> bloquearPorId(@Param("id") Long id);

}
