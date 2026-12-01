package com.proyecto.servicios.repositorys.catalogo;

import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio de la caché MongoDB del catálogo de productos.
 *
 * <p>Se ubica en un paquete distinto de los repositorios JPA para que
 * {@code @EnableJpaRepositories} no intente tratarlo como una entidad relacional.</p>
 */
@Repository
public interface CatalogoProductoRepository extends MongoRepository<CatalogoProducto, String> {
}
