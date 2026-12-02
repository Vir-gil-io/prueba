package com.proyecto.servicios.repositorys.catalogo;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio de la caché MongoDB del catálogo de productos.
 *
 * <p>Se ubica en un paquete distinto de los repositorios JPA para que
 * {@code @EnableJpaRepositories} no intente tratarlo como una entidad relacional.</p>
 */
@Repository
public interface CatalogoProductoRepository extends MongoRepository<CatalogoProducto, String> {

    /** Producto del catálogo por la pareja servicio/producto que exige sendTx. */
    Optional<CatalogoProducto> findFirstByIdServicioAndIdProducto(Integer idServicio, Integer idProducto);
}
