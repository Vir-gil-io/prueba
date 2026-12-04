package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.EnvioCodigoCorreo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public interface EnvioCodigoCorreoRepository extends JpaRepository<EnvioCodigoCorreo, Long> {

    long countByUsuarioIdAndFechaEnvioAfter(Integer usuarioId, OffsetDateTime desde);

    Optional<EnvioCodigoCorreo> findFirstByUsuarioIdOrderByFechaEnvioDesc(Integer usuarioId);

    /** El envío más antiguo de la ventana: al salir de ella se libera un envío. */
    Optional<EnvioCodigoCorreo> findFirstByUsuarioIdAndFechaEnvioAfterOrderByFechaEnvioAsc(Integer usuarioId,
                                                                                         OffsetDateTime desde);
}
