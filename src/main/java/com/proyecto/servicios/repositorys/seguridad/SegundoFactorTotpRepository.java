package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.SegundoFactorTotp;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SegundoFactorTotpRepository extends JpaRepository<SegundoFactorTotp, Integer> {

    /** Bloquea el renglón (FOR UPDATE): dos verificaciones simultáneas no aceptan el mismo código. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SegundoFactorTotp t where t.usuarioId = :usuarioId")
    Optional<SegundoFactorTotp> bloquear(@Param("usuarioId") Integer usuarioId);

    boolean existsByUsuarioIdAndActivoTrue(Integer usuarioId);
}
