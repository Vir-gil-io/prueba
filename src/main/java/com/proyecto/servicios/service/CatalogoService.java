package com.proyecto.servicios.service;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.gestopago.ConsultaCatalogoRequest;
import com.proyecto.servicios.model.gestopago.DetalleServicioRequest;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;

/**
 * Catálogo de servicios para la web y la app, leído de la caché MongoDB. Nunca llama a GestoPago: la
 * API de productos permite 3 llamadas al día y solo se usa al sincronizar.
 */
public interface CatalogoService {

    /** Servicios que cumplen los criterios; {@code texto} busca en el servicio y en sus productos. */
    PaginaResponse<ServicioCatalogoResponse> consultar(ConsultaCatalogoRequest consulta);

    ServicioCatalogoResponse detalle(DetalleServicioRequest request);

    /** Descarta el catálogo en memoria; la siguiente consulta lo vuelve a leer de MongoDB. */
    void invalidarCache();
}
