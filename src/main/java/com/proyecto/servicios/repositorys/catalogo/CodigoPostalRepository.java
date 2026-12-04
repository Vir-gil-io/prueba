package com.proyecto.servicios.repositorys.catalogo;

import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/** Catálogo de códigos postales de SEPOMEX; el {@code _id} es el código postal. */
@Repository
public interface CodigoPostalRepository extends MongoRepository<CodigoPostalSepomex, String> {
}
