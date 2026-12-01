package com.proyecto.servicios.repositorys.onboarding;

import com.proyecto.servicios.entity.onboarding.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Acceso a clientes. Las consultas que devuelven clientes cargan el domicilio en el mismo
 * SELECT ({@code @EntityGraph}) para evitar el problema N+1.
 *
 * <p>Clientes activos, rango de fechas de registro y búsquedas por nombre/apellidos se resuelven
 * con {@link #findAll(Specification, Pageable)} y los filtros de {@link OnboardingSpecifications},
 * porque pueden combinarse entre sí.</p>
 */
@Repository
public interface ClienteRepository extends JpaRepository<Cliente, Integer>, JpaSpecificationExecutor<Cliente> {

    @Override
    @EntityGraph(attributePaths = "domicilio")
    Optional<Cliente> findById(Integer id);

    @Override
    @EntityGraph(attributePaths = "domicilio")
    Page<Cliente> findAll(Specification<Cliente> especificacion, Pageable pageable);

    /** Buscar cliente por CURP. */
    @EntityGraph(attributePaths = "domicilio")
    Optional<Cliente> findByCurp(String curp);

    /** Buscar cliente por RFC. */
    @EntityGraph(attributePaths = "domicilio")
    Optional<Cliente> findByRfc(String rfc);

    /** Buscar cliente por correo. */
    @EntityGraph(attributePaths = "domicilio")
    Optional<Cliente> findByCorreo(String correo);

    /** Cliente dueño de un número de cuenta. */
    @Query("""
            select c from Cliente c join fetch c.domicilio
            where c.id = (select cu.cliente.id from Cuenta cu where cu.numeroCuenta = :numeroCuenta)
            """)
    Optional<Cliente> buscarPorNumeroCuenta(String numeroCuenta);

    @Query("select c.id from Cliente c where c.curp = :curp")
    Optional<Integer> buscarIdPorCurp(String curp);

    @Query("select c.id from Cliente c where c.rfc = :rfc")
    Optional<Integer> buscarIdPorRfc(String rfc);

    boolean existsByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, Integer id);
}
