package com.proyecto.servicios.repositorys.notificaciones;

import com.proyecto.servicios.entity.notificaciones.NotificacionCorreo;
import com.proyecto.servicios.enums.TipoNotificacion;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface NotificacionCorreoRepository extends JpaRepository<NotificacionCorreo, Long> {

    /** Ids de los correos PENDIENTE cuyo siguiente intento ya venció, del más atrasado al más reciente. */
    @Query("select n.id from NotificacionCorreo n "
            + "where n.estatus = com.proyecto.servicios.enums.EstatusNotificacion.PENDIENTE "
            + "and n.proximoIntento <= :ahora order by n.proximoIntento, n.id")
    List<Long> idsPorEnviar(@Param("ahora") OffsetDateTime ahora, Pageable pagina);

    boolean existsByPagoIdAndTipo(Long pagoId, TipoNotificacion tipo);
}
