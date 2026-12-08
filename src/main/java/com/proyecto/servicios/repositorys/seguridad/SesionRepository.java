package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.Sesion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SesionRepository extends JpaRepository<Sesion, Long> {

    /** Sesión y usuario en una sola consulta: el filtro de seguridad la usa en cada petición. */
    @EntityGraph(attributePaths = "usuario")
    Optional<Sesion> findBySid(String sid);

    /** La sesión ACTIVA del usuario, si tiene una. */
    Optional<Sesion> findByUsuarioActivoId(Integer usuarioId);
}
