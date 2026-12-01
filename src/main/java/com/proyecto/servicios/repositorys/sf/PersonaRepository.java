package com.proyecto.servicios.repositorys.sf;

import com.proyecto.servicios.entity.sf.Persona;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

/** Acceso a personas. La consulta con criterios combinables usa {@code findAll(Specification, Pageable)}. */
@Repository
public interface PersonaRepository extends JpaRepository<Persona, Integer>, JpaSpecificationExecutor<Persona> {
}
