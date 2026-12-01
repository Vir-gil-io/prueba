package com.proyecto.servicios.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Base de todas las respuestas de la API (convención del proyecto): {@code codigo} indica el resultado
 * ({@link #CODIGO_EXITO} o {@link #CODIGO_ERROR}) y {@code mensaje} lo describe para el cliente.
 * Las respuestas exitosas agregan {@code datos} ({@link RespuestaApi}) y las de error, el detalle
 * ({@link ErrorResponse}).
 */
@Getter
@Setter
@NoArgsConstructor
public class GenericResponse {

    public static final int CODIGO_EXITO = 0;
    public static final int CODIGO_ERROR = 1;

    private Integer codigo;
    private String mensaje;

    protected GenericResponse(int codigo, String mensaje) {
        this.codigo = codigo;
        this.mensaje = mensaje;
    }
}
