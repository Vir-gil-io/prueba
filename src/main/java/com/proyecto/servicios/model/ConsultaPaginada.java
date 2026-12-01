package com.proyecto.servicios.model;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Contrato común de los DTOs de consulta: página (desde 0) y tamaño (1 a 100), ambos opcionales.
 * Los valores se validan con {@code @NumeroPagina} y {@code @TamanioPagina} en cada DTO.
 */
public interface ConsultaPaginada {

    int PAGINA_POR_OMISION = 0;
    int TAMANIO_POR_OMISION = 20;

    Integer pagina();

    Integer tamanio();

    default Pageable paginacion(Sort orden) {
        return PageRequest.of(
                pagina() == null ? PAGINA_POR_OMISION : pagina(),
                tamanio() == null ? TAMANIO_POR_OMISION : tamanio(),
                orden);
    }
}
