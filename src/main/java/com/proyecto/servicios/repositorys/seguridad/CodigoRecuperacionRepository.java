package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.CodigoRecuperacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;

@Repository
public interface CodigoRecuperacionRepository extends JpaRepository<CodigoRecuperacion, Long> {

    boolean existsByUsuarioIdAndUsadoEnIsNull(Integer usuarioId);

    /**
     * Gasta el código en una sola sentencia: de dos usos simultáneos, solo uno actualiza el renglón.
     *
     * @return 1 si el código existía sin usar; 0 si no
     */
    @Modifying(flushAutomatically = true)
    @Query("update CodigoRecuperacion c set c.usadoEn = :ahora "
            + "where c.usuarioId = :usuarioId and c.codigoHmac = :codigoHmac and c.usadoEn is null")
    int marcarUsado(@Param("usuarioId") Integer usuarioId, @Param("codigoHmac") String codigoHmac,
                    @Param("ahora") OffsetDateTime ahora);

    @Modifying(flushAutomatically = true)
    @Query("delete from CodigoRecuperacion c where c.usuarioId = :usuarioId")
    void borrarDe(@Param("usuarioId") Integer usuarioId);
}
