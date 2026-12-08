package com.proyecto.servicios.model.catalogos;

import java.util.List;

/**
 * Estado, municipio y asentamientos de un código postal, para llenar el domicilio. Los asentamientos
 * van ordenados por nombre.
 */
public record CodigoPostalResponse(
        String codigoPostal,
        String estado,
        String municipio,
        String ciudad,
        List<AsentamientoResponse> asentamientos) {

    public record AsentamientoResponse(String nombre, String tipo) {
    }
}
