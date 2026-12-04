package com.proyecto.servicios.repositorys.onboarding;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.Rol;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Integer>, JpaSpecificationExecutor<Usuario> {

    Optional<Usuario> findByCorreo(String correo);

    Optional<Usuario> findByCliente_Id(Integer clienteId);

    boolean existsByCliente_Id(Integer clienteId);

    boolean existsByCorreo(String correo);

    /** ¿Otro usuario (de otro cliente o un ejecutivo, que no tiene cliente) ya usa el correo? */
    @Query("select count(u) > 0 from Usuario u where u.correo = :correo and (u.cliente is null or u.cliente.id <> :clienteId)")
    boolean correoUsadoPorOtro(@Param("correo") String correo, @Param("clienteId") Integer clienteId);

    boolean existsByRol(Rol rol);

    /** Bloquea la fila del usuario (FOR UPDATE) para serializar operaciones sobre sus sesiones. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquearPorId(@Param("id") Integer id);

    /** Estado actual en la base, aunque la entidad ya esté cargada (y desactualizada) en la transacción. */
    @Query("select u.activo from Usuario u where u.id = :id")
    Optional<Boolean> activoPorId(@Param("id") Integer id);
}
