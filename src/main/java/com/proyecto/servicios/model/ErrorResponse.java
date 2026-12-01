package com.proyecto.servicios.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de error de la API. Extiende {@link GenericResponse} (convención del proyecto:
 * {@code codigo} y {@code mensaje}) y agrega un tipo de error estable para los clientes de la API
 * y, en errores de validación, el detalle por campo.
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
}
