package com.proyecto.servicios.repositorys.pagos;

import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.enums.TipoMovimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MovimientoCuentaRepository extends JpaRepository<MovimientoCuenta, Long>,
        JpaSpecificationExecutor<MovimientoCuenta> {

    boolean existsByPago_IdAndTipo(Long pagoId, TipoMovimiento tipo);

    List<MovimientoCuenta> findByPago_IdOrderByIdAsc(Long pagoId);

    Optional<MovimientoCuenta> findByCuenta_IdAndClaveIdempotencia(Long cuentaId, String claveIdempotencia);
}
