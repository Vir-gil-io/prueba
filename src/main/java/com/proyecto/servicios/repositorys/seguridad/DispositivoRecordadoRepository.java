package com.proyecto.servicios.repositorys.seguridad;

import com.proyecto.servicios.entity.seguridad.DispositivoRecordado;
import com.proyecto.servicios.enums.Plataforma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DispositivoRecordadoRepository extends JpaRepository<DispositivoRecordado, Long> {

    Optional<DispositivoRecordado> findByHashLlave(String hashLlave);

    @Modifying
    @Query("delete from DispositivoRecordado d where d.usuario.id = :usuarioId")
    int borrarDeUsuario(@Param("usuarioId") Integer usuarioId);

    @Modifying
    @Query("delete from DispositivoRecordado d where d.usuario.id = :usuarioId and d.plataforma = :plataforma")
    int borrarDeUsuarioEnPlataforma(@Param("usuarioId") Integer usuarioId, @Param("plataforma") Plataforma plataforma);

    long countByUsuario_Id(Integer usuarioId);
}
