package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.DesafioAutenticacion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DesafioAutenticacionRepository extends JpaRepository<DesafioAutenticacion, String> {

    /** Bloquea el desafío (FOR UPDATE): dos verificaciones simultáneas del mismo desafío se turnan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DesafioAutenticacion d where d.id = :id")
    Optional<DesafioAutenticacion> bloquear(@Param("id") String id);
}
