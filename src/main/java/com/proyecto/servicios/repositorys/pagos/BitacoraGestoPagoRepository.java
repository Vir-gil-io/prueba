package com.proyecto.servicios.repositorys.pagos;

import com.proyecto.servicios.entity.pagos.BitacoraGestoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BitacoraGestoPagoRepository extends JpaRepository<BitacoraGestoPago, Long> {

    List<BitacoraGestoPago> findByPago_IdOrderByIdAsc(Long pagoId);
}
