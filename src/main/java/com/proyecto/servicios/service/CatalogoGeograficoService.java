package com.proyecto.servicios.service;

import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;

import java.util.List;

/** Catálogos fijos para los formularios: países y entidades federativas. */
public interface CatalogoGeograficoService {

    /** México primero y el resto en orden alfabético en español. */
    List<PaisResponse> paises();

    /** Las 32 entidades en el orden de su clave INEGI. */
    List<EstadoResponse> estados();
}
