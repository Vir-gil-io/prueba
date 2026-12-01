package com.proyecto.servicios.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Error de la API enriquecido con el código y texto que devolvió el proveedor GestoPago. */
@Getter
@Setter
@NoArgsConstructor
public class GestoPagoErrorResponse extends ErrorResponse {

    private String codigoProveedor;

    private String mensajeProveedor;
}
