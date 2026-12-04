package com.proyecto.servicios.service;

import com.proyecto.servicios.model.catalogos.CodigoPostalResponse;
import com.proyecto.servicios.model.catalogos.ConsultaCodigoPostalRequest;
import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;

import java.util.List;

/** Catálogos para los formularios: países, entidades federativas y códigos postales de SEPOMEX. */
public interface CatalogoGeograficoService {

    /** México primero y el resto en orden alfabético en español. */
    List<PaisResponse> paises();

    /** Las 32 entidades en el orden de su clave INEGI. */
    List<EstadoResponse> estados();

    /** Estado, municipio y asentamientos del código postal, leídos del catálogo de SEPOMEX en MongoDB. */
    CodigoPostalResponse codigoPostal(ConsultaCodigoPostalRequest request);
}
