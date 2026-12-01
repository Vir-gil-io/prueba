package com.proyecto.servicios.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

/**
 * Respuesta exitosa de la API: {@code codigo} 0, un mensaje que describe la operación y los
 * {@code datos} resultantes. Junto con {@link ErrorResponse} forma la estructura uniforme de
 * respuestas: ambas comparten {@code codigo} y {@code mensaje} de {@link GenericResponse}.
 *
 * @param <T> tipo de los datos devueltos (un DTO de respuesta, nunca una entidad JPA)
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RespuestaApi<T> extends GenericResponse {

    private final T datos;

    private RespuestaApi(String mensaje, T datos) {
        super(CODIGO_EXITO, mensaje);
        this.datos = datos;
    }

    public static <T> RespuestaApi<T> exito(String mensaje, T datos) {
        return new RespuestaApi<>(mensaje, datos);
    }

    /** Resultado de una consulta paginada, con un mensaje que indica cuántos registros coinciden. */
    public static <T> RespuestaApi<PaginaResponse<T>> consulta(PaginaResponse<T> pagina) {
        long total = pagina.totalElementos();
        String mensaje = total == 0 ? "No se encontraron registros con los criterios indicados"
                : total == 1 ? "Se encontró 1 registro" : "Se encontraron " + total + " registros";
        return new RespuestaApi<>(mensaje, pagina);
    }
}
