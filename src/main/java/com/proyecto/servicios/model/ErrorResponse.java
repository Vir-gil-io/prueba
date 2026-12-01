package com.proyecto.servicios.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de error de la API. Extiende {@link GenericResponse} ({@code codigo} 1 y un mensaje
 * específico) y agrega un tipo de error estable para los clientes de la API, el detalle por campo
 * en los errores de validación, la ruta y la fecha. Nunca incluye trazas, SQL ni nombres de clases.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ErrorResponse extends GenericResponse {

    /** Identificador estable del error, p. ej. {@code CURP_DUPLICADA}. */
    private String tipo;

    private List<ErrorCampo> errores;

    private String ruta;

    private OffsetDateTime fecha;

    public record ErrorCampo(String campo, String mensaje) {
    }

    /** Llena los datos comunes de cualquier error; las subclases agregan los suyos después. */
    public void completar(String tipo, String mensaje, List<ErrorCampo> errores, String ruta, OffsetDateTime fecha) {
        setCodigo(CODIGO_ERROR);
        setMensaje(mensaje);
        this.tipo = tipo;
        this.errores = errores;
        this.ruta = ruta;
        this.fecha = fecha;
    }

    public static ErrorResponse de(String tipo, String mensaje, List<ErrorCampo> errores, String ruta,
                                   OffsetDateTime fecha) {
        ErrorResponse error = new ErrorResponse();
        error.completar(tipo, mensaje, errores, ruta, fecha);
        return error;
    }
}
