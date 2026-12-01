package com.proyecto.servicios.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Respuesta de error enriquecida con el código y texto devueltos por el proveedor. */
@Getter
@Setter
@NoArgsConstructor
public class GestoPagoErrorResponse extends GenericResponse {

    private String codigoProveedor;

    private String mensajeProveedor;
}
