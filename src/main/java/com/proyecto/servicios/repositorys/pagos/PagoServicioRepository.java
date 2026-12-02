package com.proyecto.servicios.repositorys.pagos;

import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Acceso a los pagos de servicios. Todas las consultas usan parámetros enlazados. */
@Repository
public interface PagoServicioRepository extends JpaRepository<PagoServicio, Long>, JpaSpecificationExecutor<PagoServicio> {

    /** Las consultas que terminan en una respuesta cargan la cuenta en la misma sentencia (sin N+1). */
    @EntityGraph(attributePaths = "cuenta")
    Optional<PagoServicio> findByClienteIdAndClaveIdempotencia(Integer clienteId, String claveIdempotencia);

    @EntityGraph(attributePaths = "cuenta")
    Optional<PagoServicio> findByIdAndClienteId(Long id, Integer clienteId);

    @Override
    @EntityGraph(attributePaths = "cuenta")
    Page<PagoServicio> findAll(Specification<PagoServicio> especificacion, Pageable paginacion);

    /**
     * Bloquea la fila del pago ({@code SELECT ... FOR UPDATE}) para que la respuesta de sendTx y la
     * conciliación no resuelvan el mismo pago al mismo tiempo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PagoServicio p where p.id = :id")
    Optional<PagoServicio> bloquearPorId(@Param("id") Long id);

    /**
     * ¿Existe un pago con el mismo destino y monto cuyo cargo sigue vigente desde {@code desde}?
     * La referencia nula se compara como cadena vacía para no enlazar parámetros nulos sin tipo.
     */
    @Query("""
            select count(p) > 0 from PagoServicio p
            where p.cuenta.id = :cuentaId and p.idServicio = :idServicio and p.idProducto = :idProducto
              and p.telefono = :telefono and coalesce(p.referencia, '') = :referencia and p.monto = :monto
              and p.estatus in :estatus and p.fechaCreacion >= :desde""")
    boolean existeSimilar(@Param("cuentaId") Long cuentaId,
                          @Param("idServicio") Integer idServicio,
                          @Param("idProducto") Integer idProducto,
                          @Param("telefono") String telefono,
                          @Param("referencia") String referencia,
                          @Param("monto") BigDecimal monto,
                          @Param("estatus") Collection<EstatusPago> estatus,
                          @Param("desde") OffsetDateTime desde);

    /** Total cargado a la cuenta desde {@code desde} por pagos que no se han reintegrado (límite diario). */
    @Query("""
            select coalesce(sum(p.total), 0) from PagoServicio p
            where p.cuenta.id = :cuentaId and p.estatus in :estatus and p.fechaCreacion >= :desde""")
    BigDecimal totalCargadoDesde(@Param("cuentaId") Long cuentaId,
                                 @Param("estatus") Collection<EstatusPago> estatus,
                                 @Param("desde") OffsetDateTime desde);

    /** ¿La autorización que reporta el proveedor ya pertenece a otro pago aplicado? */
    boolean existsByNumeroAutorizacionAndEstatusAndIdNot(String numeroAutorizacion, EstatusPago estatus, Long id);

    /** Pagos sin resultado definitivo cuya siguiente verificación ya venció, los más antiguos primero. */
    @Query("""
            select p.id from PagoServicio p
            where p.estatus in :estatus and p.fechaProximaVerificacion <= :ahora
            order by p.fechaProximaVerificacion""")
    List<Long> idsPorVerificar(@Param("estatus") Collection<EstatusPago> estatus,
                               @Param("ahora") OffsetDateTime ahora,
                               Pageable lote);
}
