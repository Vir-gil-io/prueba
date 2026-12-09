package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.RecuperacionContrasena;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public interface RecuperacionContrasenaRepository extends JpaRepository<RecuperacionContrasena, String> {

    /** El último código enviado al usuario: es el único que puede servir. */
    Optional<RecuperacionContrasena> findFirstByUsuarioIdOrderByFechaEnvioDesc(Integer usuarioId);

    long countByUsuarioIdAndFechaEnvioAfter(Integer usuarioId, OffsetDateTime desde);
}
